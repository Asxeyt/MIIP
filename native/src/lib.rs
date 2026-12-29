//! MIIP yerel katmanı: arkadaşlar arası şifreli P2P mesaj + Minecraft TCP tüneli.
//!
//! Java tarafı bilerek çok küçük tutuldu; böylece aynı kütüphane Java 8 (1.12.2)
//! ile güncel sürümlerde değişmeden çalışır.

use std::collections::{HashMap, HashSet, VecDeque};
use std::panic::{AssertUnwindSafe, catch_unwind};
use std::str::FromStr;
use std::sync::atomic::{AtomicU16, Ordering};
use std::sync::{Arc, Condvar, Mutex};
use std::time::{Duration, Instant};

use anyhow::{Context, Result, anyhow, bail};
use iroh::endpoint::{Connection, QuicTransportConfig, RecvStream, SendStream, presets};
use iroh::{Endpoint, EndpointAddr, EndpointId, SecretKey};
use jni::JNIEnv;
use jni::objects::{JByteArray, JClass, JString};
use jni::sys::{jboolean, jint, jlong, jstring};
use tokio::io::AsyncWriteExt;
use tokio::net::{TcpListener, TcpStream};
use tokio::runtime::Runtime;

const ALPN_CTL: &[u8] = b"miip/ctl/1";
const ALPN_GAME: &[u8] = b"miip/game/1";
const MAX_MSG: usize = 64 * 1024;
const MAX_EVENTS: usize = 1024;
/// Arkadaş olmayan birinin aynı bağlantıdan gönderebileceği en fazla mesaj.
const STRANGER_MSG_LIMIT: u32 = 4;

struct Shared {
    endpoint: Endpoint,
    friends: Mutex<HashSet<EndpointId>>,
    events: Mutex<VecDeque<String>>,
    wake: Condvar,
    ctl: Mutex<HashMap<EndpointId, Connection>>,
    game_in: Mutex<Vec<Connection>>,
    game_out: tokio::sync::Mutex<HashMap<EndpointId, Connection>>,
    joins: Mutex<HashMap<EndpointId, u16>>,
    /// 0 = dünya kapalı
    lan_port: AtomicU16,
}

struct Node {
    rt: Runtime,
    shared: Arc<Shared>,
}

impl Shared {
    fn is_friend(&self, id: &EndpointId) -> bool {
        self.friends.lock().unwrap().contains(id)
    }

    fn push(&self, event: String) {
        let mut q = self.events.lock().unwrap();
        if q.len() >= MAX_EVENTS {
            q.pop_front();
        }
        q.push_back(event);
        self.wake.notify_one();
    }

    async fn accept_loop(self: Arc<Self>) {
        while let Some(incoming) = self.endpoint.accept().await {
            let this = self.clone();
            tokio::spawn(async move {
                let Ok(accepting) = incoming.accept() else { return };
                let Ok(Ok(conn)) = tokio::time::timeout(Duration::from_secs(15), accepting).await
                else {
                    return;
                };
                if conn.alpn() == ALPN_GAME {
                    this.serve_game(conn).await;
                } else {
                    let id = conn.remote_id();
                    if this.is_friend(&id) {
                        this.ctl.lock().unwrap().insert(id, conn.clone());
                    }
                    this.serve_ctl(conn).await;
                }
            });
        }
    }

    /// Karşıdan gelen mesajlar. Her mesaj ayrı bir akıştır ve "1" ile onaylanır.
    async fn serve_ctl(self: Arc<Self>, conn: Connection) {
        let id = conn.remote_id();
        let mut from_stranger = 0;
        while let Ok((mut send, mut recv)) = conn.accept_bi().await {
            if !self.is_friend(&id) {
                from_stranger += 1;
                if from_stranger > STRANGER_MSG_LIMIT {
                    conn.close(2u32.into(), b"not friends");
                    return;
                }
            }
            let read = tokio::time::timeout(Duration::from_secs(10), recv.read_to_end(MAX_MSG));
            let Ok(Ok(data)) = read.await else { continue };
            let Ok(text) = String::from_utf8(data) else { continue };
            self.push(format!("{id}\n{text}"));
            let _ = send.write_all(b"1").await;
            let _ = send.finish();
        }
    }

    async fn serve_game(self: Arc<Self>, conn: Connection) {
        let id = conn.remote_id();
        if !self.is_friend(&id) || self.lan_port.load(Ordering::SeqCst) == 0 {
            conn.close(1u32.into(), b"world closed");
            return;
        }
        {
            let mut list = self.game_in.lock().unwrap();
            list.retain(|c| c.close_reason().is_none());
            list.push(conn.clone());
        }
        while let Ok((send, recv)) = conn.accept_bi().await {
            let port = self.lan_port.load(Ordering::SeqCst);
            if port == 0 || !self.is_friend(&id) {
                conn.close(1u32.into(), b"world closed");
                return;
            }
            tokio::spawn(async move {
                if let Ok(tcp) = TcpStream::connect(("127.0.0.1", port)).await {
                    pipe(tcp, send, recv).await;
                }
            });
        }
    }

    async fn dial(&self, id: EndpointId, alpn: &[u8]) -> Result<Connection> {
        let fut = self.endpoint.connect(EndpointAddr::from(id), alpn);
        Ok(tokio::time::timeout(Duration::from_secs(12), fut)
            .await
            .context("zaman aşımı")??)
    }

    async fn send_on(conn: &Connection, text: &str) -> Result<()> {
        let work = async {
            let (mut send, mut recv) = conn.open_bi().await?;
            send.write_all(text.as_bytes()).await?;
            send.finish()?;
            let ack = recv.read_to_end(8).await?;
            if ack != b"1" {
                bail!("onay gelmedi");
            }
            Ok(())
        };
        tokio::time::timeout(Duration::from_secs(8), work)
            .await
            .context("zaman aşımı")?
    }

    async fn send(self: &Arc<Self>, id: EndpointId, text: &str) -> Result<()> {
        if text.len() > MAX_MSG {
            bail!("mesaj çok uzun");
        }
        let existing = self.ctl.lock().unwrap().get(&id).cloned();
        if let Some(conn) = existing {
            if conn.close_reason().is_none() && Self::send_on(&conn, text).await.is_ok() {
                return Ok(());
            }
            let mut ctl = self.ctl.lock().unwrap();
            if ctl.get(&id).map(|c| c.stable_id()) == Some(conn.stable_id()) {
                ctl.remove(&id);
            }
        }
        let conn = self.dial(id, ALPN_CTL).await?;
        self.ctl.lock().unwrap().insert(id, conn.clone());
        // Karşı taraf cevaplarını aynı bağlantıdan gönderebilsin.
        tokio::spawn(self.clone().serve_ctl(conn.clone()));
        Self::send_on(&conn, text).await
    }

    async fn game_conn(&self, id: EndpointId) -> Result<Connection> {
        let mut map = self.game_out.lock().await;
        if let Some(c) = map.get(&id) {
            if c.close_reason().is_none() {
                return Ok(c.clone());
            }
        }
        let conn = self.dial(id, ALPN_GAME).await?;
        map.insert(id, conn.clone());
        Ok(conn)
    }

    /// Yerel bir port açar; Minecraft oraya bağlanınca trafik arkadaşa akar.
    async fn join(self: &Arc<Self>, id: EndpointId) -> Result<u16> {
        self.game_conn(id).await?;
        if let Some(port) = self.joins.lock().unwrap().get(&id) {
            return Ok(*port);
        }
        let listener = TcpListener::bind(("127.0.0.1", 0)).await?;
        let port = listener.local_addr()?.port();
        self.joins.lock().unwrap().insert(id, port);
        let this = self.clone();
        tokio::spawn(async move {
            loop {
                let Ok((tcp, _)) = listener.accept().await else {
                    tokio::time::sleep(Duration::from_millis(100)).await;
                    continue;
                };
                let this = this.clone();
                tokio::spawn(async move {
                    let Ok(conn) = this.game_conn(id).await else { return };
                    if let Ok((send, recv)) = conn.open_bi().await {
                        pipe(tcp, send, recv).await;
                    }
                });
            }
        });
        Ok(port)
    }

    /// "direct <ms>" / "relay <ms>" / "" (bağlantı yok)
    fn status(&self, id: EndpointId) -> String {
        let conn = {
            let game = self.game_out.try_lock().ok().and_then(|m| m.get(&id).cloned());
            game.filter(|c| c.close_reason().is_none())
                .or_else(|| self.ctl.lock().unwrap().get(&id).cloned())
        };
        let Some(conn) = conn.filter(|c| c.close_reason().is_none()) else {
            return String::new();
        };
        for path in conn.paths().iter() {
            if path.is_selected() {
                let kind = if path.is_relay() { "relay" } else { "direct" };
                return format!("{kind} {}", path.rtt().as_millis());
            }
        }
        String::new()
    }
}

async fn pipe(tcp: TcpStream, mut send: SendStream, mut recv: RecvStream) {
    let _ = tcp.set_nodelay(true);
    let (mut r, mut w) = tcp.into_split();
    let up = async {
        let _ = tokio::io::copy(&mut r, &mut send).await;
        let _ = send.finish();
    };
    let down = async {
        let _ = tokio::io::copy(&mut recv, &mut w).await;
        let _ = w.shutdown().await;
    };
    // Bir yön bittiğinde diğerine son verileri (ör. atılma sebebi) için süre tanı.
    tokio::pin!(up, down);
    tokio::select! {
        _ = &mut up => { let _ = tokio::time::timeout(Duration::from_secs(3), down).await; }
        _ = &mut down => { let _ = tokio::time::timeout(Duration::from_secs(3), up).await; }
    }
}

fn parse_id(s: &str) -> Result<EndpointId> {
    EndpointId::from_str(s.trim()).map_err(|e| anyhow!("geçersiz arkadaş kodu: {e}"))
}

fn start(key: [u8; 32]) -> Result<Node> {
    let rt = tokio::runtime::Builder::new_multi_thread()
        .worker_threads(2)
        .thread_name("miip-net")
        .enable_all()
        .build()?;
    let endpoint = rt.block_on(async {
        let transport = QuicTransportConfig::builder()
            .keep_alive_interval(Duration::from_secs(5))
            .max_idle_timeout(Some(Duration::from_secs(25).try_into()?))
            .build();
        let mut builder = Endpoint::builder(presets::N0);
        if std::env::var_os("MIIP_RELAY_ONLY").is_some() {
            // Test için: doğrudan bağlantının hiç kurulamadığı ağları taklit eder.
            builder = builder.clear_ip_transports();
        }
        let ep = builder
            .secret_key(SecretKey::from_bytes(&key))
            .alpns(vec![ALPN_CTL.to_vec(), ALPN_GAME.to_vec()])
            .transport_config(transport)
            .bind()
            .await?;
        // Arkadaşların bizi bulabilmesi için aktarma sunucusuna bağlanmayı bekle.
        // İnternet yoksa yine de devam et; bağlantı gelince kendiliğinden düzelir.
        let _ = tokio::time::timeout(Duration::from_secs(8), ep.online()).await;
        anyhow::Ok(ep)
    })?;
    let shared = Arc::new(Shared {
        endpoint,
        friends: Default::default(),
        events: Default::default(),
        wake: Condvar::new(),
        ctl: Default::default(),
        game_in: Default::default(),
        game_out: Default::default(),
        joins: Default::default(),
        lan_port: AtomicU16::new(0),
    });
    rt.spawn(shared.clone().accept_loop());
    Ok(Node { rt, shared })
}

// ---------------------------------------------------------------- JNI

/// Panik ve hataları Java istisnasına çevirir; oyunu asla çökertmez.
fn guard<'l, T>(env: &mut JNIEnv<'l>, fail: T, f: impl FnOnce(&mut JNIEnv<'l>) -> Result<T>) -> T {
    let err = match catch_unwind(AssertUnwindSafe(|| f(env))) {
        Ok(Ok(v)) => return v,
        Ok(Err(e)) => format!("{e:#}"),
        Err(_) => "yerel katmanda beklenmeyen hata".to_string(),
    };
    if !env.exception_check().unwrap_or(true) {
        let _ = env.throw_new("java/io/IOException", err);
    }
    fail
}

/// Düğüm süreç boyunca yaşar (bilerek serbest bırakılmaz), bu yüzden referans güvenlidir.
fn node(h: jlong) -> Result<&'static Node> {
    if h == 0 {
        bail!("MIIP ağı başlatılmadı");
    }
    Ok(unsafe { &*(h as *const Node) })
}

fn text(env: &mut JNIEnv, s: &JString) -> Result<String> {
    Ok(env.get_string(s)?.into())
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_miip_core_Native_start<'l>(
    mut env: JNIEnv<'l>, _c: JClass<'l>, key: JByteArray<'l>,
) -> jlong {
    guard(&mut env, 0, |env| {
        let key: [u8; 32] = env
            .convert_byte_array(&key)?
            .try_into()
            .map_err(|_| anyhow!("anahtar 32 bayt olmalı"))?;
        Ok(Box::into_raw(Box::new(start(key)?)) as jlong)
    })
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_miip_core_Native_id<'l>(
    mut env: JNIEnv<'l>, _c: JClass<'l>, h: jlong,
) -> jstring {
    guard(&mut env, std::ptr::null_mut(), |env| {
        Ok(env.new_string(node(h)?.shared.endpoint.id().to_string())?.into_raw())
    })
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_miip_core_Native_checkId<'l>(
    mut env: JNIEnv<'l>, _c: JClass<'l>, id: JString<'l>,
) -> jboolean {
    guard(&mut env, 0, |env| Ok(parse_id(&text(env, &id)?).is_ok() as jboolean))
}

/// Yeni arkadaş listesi; listeden çıkanların açık bağlantıları kesilir.
#[unsafe(no_mangle)]
pub extern "system" fn Java_miip_core_Native_setFriends<'l>(
    mut env: JNIEnv<'l>, _c: JClass<'l>, h: jlong, ids: JString<'l>,
) {
    guard(&mut env, (), |env| {
        let s = &node(h)?.shared;
        let set: HashSet<_> = text(env, &ids)?.split(',').filter_map(|i| parse_id(i).ok()).collect();
        *s.friends.lock().unwrap() = set.clone();
        for c in s.game_in.lock().unwrap().iter().filter(|c| !set.contains(&c.remote_id())) {
            c.close(1u32.into(), b"not friends");
        }
        s.ctl.lock().unwrap().retain(|id, _| set.contains(id));
        Ok(())
    })
}

/// "<gönderen>\n<mesaj>" ya da zaman aşımında null.
#[unsafe(no_mangle)]
pub extern "system" fn Java_miip_core_Native_poll<'l>(
    mut env: JNIEnv<'l>, _c: JClass<'l>, h: jlong, timeout_ms: jint,
) -> jstring {
    guard(&mut env, std::ptr::null_mut(), |env| {
        let s = &node(h)?.shared;
        let end = Instant::now() + Duration::from_millis(timeout_ms.max(0) as u64);
        let mut q = s.events.lock().unwrap();
        loop {
            if let Some(e) = q.pop_front() {
                drop(q);
                return Ok(env.new_string(e)?.into_raw());
            }
            let now = Instant::now();
            if now >= end {
                return Ok(std::ptr::null_mut());
            }
            q = s.wake.wait_timeout(q, end - now).unwrap().0;
        }
    })
}

/// Mesajı iletir ve karşı tarafın aldığını onaylamasını bekler (bloklar).
#[unsafe(no_mangle)]
pub extern "system" fn Java_miip_core_Native_send<'l>(
    mut env: JNIEnv<'l>, _c: JClass<'l>, h: jlong, id: JString<'l>, msg: JString<'l>,
) {
    guard(&mut env, (), |env| {
        let n = node(h)?;
        let (id, msg) = (parse_id(&text(env, &id)?)?, text(env, &msg)?);
        n.rt.block_on(n.shared.send(id, &msg))
    })
}

/// 0 verilirse dünya kapanır ve bağlı herkesin tüneli kesilir.
#[unsafe(no_mangle)]
pub extern "system" fn Java_miip_core_Native_host<'l>(
    mut env: JNIEnv<'l>, _c: JClass<'l>, h: jlong, port: jint,
) {
    guard(&mut env, (), |_| {
        let s = &node(h)?.shared;
        s.lan_port.store(u16::try_from(port)?, Ordering::SeqCst);
        if port == 0 {
            for c in s.game_in.lock().unwrap().drain(..) {
                c.close(1u32.into(), b"world closed");
            }
        }
        Ok(())
    })
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_miip_core_Native_join<'l>(
    mut env: JNIEnv<'l>, _c: JClass<'l>, h: jlong, id: JString<'l>,
) -> jint {
    guard(&mut env, 0, |env| {
        let n = node(h)?;
        let id = parse_id(&text(env, &id)?)?;
        Ok(n.rt.block_on(n.shared.join(id))? as jint)
    })
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_miip_core_Native_status<'l>(
    mut env: JNIEnv<'l>, _c: JClass<'l>, h: jlong, id: JString<'l>,
) -> jstring {
    guard(&mut env, std::ptr::null_mut(), |env| {
        let n = node(h)?;
        let id = parse_id(&text(env, &id)?)?;
        let _in = n.rt.enter();
        Ok(env.new_string(n.shared.status(id))?.into_raw())
    })
}
