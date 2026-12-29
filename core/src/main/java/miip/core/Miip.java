package miip.core;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Arkadaşlar, davetler, sohbet ve dünya paylaşımı. Sunucu yoktur; her şey kullanıcılar arasında gider. */
public final class Miip {
    static final long PING_MS = 15_000;
    static final long OFFLINE_PING_MS = 20_000;
    static final long ONLINE_WINDOW_MS = 50_000;
    static final int MAX_CHAT = 300;
    static final int MAX_REQUESTS = 20;
    public static final int MAX_CHAT_LENGTH = 500;
    private static final String SEP = "\u001f";

    private static final boolean DEBUG = Boolean.getBoolean("miip.debug");

    private static Miip instance;

    final Game game;
    private final Path dir;
    private final Map<String, Friend> friends = Collections.synchronizedMap(new LinkedHashMap<String, Friend>());
    /** Bizi eklemek isteyenler: kimlik -> ad */
    private final Map<String, String> requests = Collections.synchronizedMap(new LinkedHashMap<String, String>());
    /** Bu oturumda reddedilenler; yeniden sorulmaz. */
    private final Set<String> ignored = Collections.synchronizedSet(new HashSet<String>());
    /** Arkadaş başına tek iş parçacığı: mesaj sırası korunur, ulaşılamayan biri diğerlerini bekletmez. */
    private final ConcurrentHashMap<String, ExecutorService> senders = new ConcurrentHashMap<String, ExecutorService>();

    private volatile long net;
    private volatile String myId = "";
    volatile String error;
    volatile String status = "";
    volatile boolean sharing;
    volatile boolean joining;
    /** Lisanssız hesaplar da girebilsin mi? */
    volatile boolean allowOffline = true;
    volatile boolean allowCheats;
    private byte[] key;

    /** Mod yüklenirken bir kez çağrılır. */
    public static synchronized Miip init(Game game) {
        if (instance == null) {
            instance = new Miip(game, defaultDir());
            instance.startAsync();
        }
        return instance;
    }

    public static Miip get() {
        return instance;
    }

    Miip(Game game, Path dir) {
        this.game = game;
        this.dir = dir;
    }

    /** Bütün Minecraft kurulumları aynı kimliği ve arkadaş listesini paylaşır. */
    static Path defaultDir() {
        String custom = System.getProperty("miip.dir");
        if (custom != null) return Paths.get(custom);
        String appData = System.getenv("APPDATA");
        if (appData != null) return Paths.get(appData, "MIIP");
        return Paths.get(System.getProperty("user.home"), ".miip");
    }

    void startAsync() {
        daemon("MIIP start", new Runnable() {
            public void run() {
                try {
                    start();
                } catch (Throwable t) {
                    error = message(t);
                    System.err.println("[MIIP] " + error);
                    t.printStackTrace();
                }
            }
        });
    }

    void start() throws IOException {
        loadConfig();
        Native.load(dir);
        net = Native.start(key);
        myId = Native.id(net);
        pushFriends();
        daemon("MIIP receive", new Runnable() {
            public void run() {
                receiveLoop();
            }
        });
        daemon("MIIP presence", new Runnable() {
            public void run() {
                presenceLoop();
            }
        });
        System.out.println("[MIIP] ready: " + myId);
    }

    private static void daemon(String name, Runnable r) {
        Thread t = new Thread(r, name);
        t.setDaemon(true);
        t.start();
    }

    // ------------------------------------------------------------ kayıt

    private Path configFile() {
        return dir.resolve("miip.properties");
    }

    private void loadConfig() throws IOException {
        Properties p = new Properties();
        if (Files.isRegularFile(configFile())) {
            p.load(new ByteArrayInputStream(Files.readAllBytes(configFile())));
        }
        key = unhex(p.getProperty("key", ""));
        allowOffline = Boolean.parseBoolean(p.getProperty("allowOffline", "true"));
        for (String id : p.getProperty("friends", "").split(",")) {
            if (id.isEmpty()) continue;
            friends.put(id, new Friend(id, p.getProperty("name." + id, id.substring(0, Math.min(8, id.length()))),
                    Boolean.parseBoolean(p.getProperty("mutual." + id, "false"))));
        }
        if (key.length != 32) {
            key = new byte[32];
            new SecureRandom().nextBytes(key);
            save();
        }
    }

    synchronized void save() {
        Properties p = new Properties();
        p.setProperty("key", hex(key));
        p.setProperty("allowOffline", String.valueOf(allowOffline));
        StringBuilder ids = new StringBuilder();
        for (Friend f : friendList()) {
            if (ids.length() > 0) ids.append(',');
            ids.append(f.id);
            p.setProperty("name." + f.id, f.name);
            p.setProperty("mutual." + f.id, String.valueOf(f.mutual));
        }
        p.setProperty("friends", ids.toString());
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            p.store(out, "MIIP - 'key' gizlidir, kimseyle paylasma / keep 'key' secret");
            Io.writeAtomic(configFile(), out.toByteArray());
        } catch (IOException e) {
            status = T.t("Ayarlar kaydedilemedi: ", "Could not save settings: ") + message(e);
        }
    }

    // ------------------------------------------------------------ arkadaşlar

    boolean ready() {
        return net != 0 && !myId.isEmpty();
    }

    String myCode() {
        return myId;
    }

    List<Friend> friendList() {
        synchronized (friends) {
            return new ArrayList<Friend>(friends.values());
        }
    }

    Map<String, String> requestList() {
        synchronized (requests) {
            return new LinkedHashMap<String, String>(requests);
        }
    }

    /** Menü düğmesindeki bildirim sayısı. */
    public int badge() {
        int n = requests.size();
        for (Friend f : friendList()) n += f.unread + (f.invited ? 1 : 0);
        return n;
    }

    public String buttonLabel() {
        int n = badge();
        return n == 0 ? "MIIP" : "MIIP (" + n + ")";
    }

    private void pushFriends() {
        StringBuilder sb = new StringBuilder();
        for (Friend f : friendList()) sb.append(f.id).append(',');
        try {
            Native.setFriends(net, sb.toString());
        } catch (IOException e) {
            status = message(e);
        }
    }

    boolean addFriend(String code) {
        String id = code.trim().toLowerCase(Locale.ROOT);
        try {
            if (!ready()) return false;
            if (!id.matches("[0-9a-f]{64}") || !Native.checkId(id)) {
                status = T.t("Bu kod geçerli değil", "That code is not valid");
                return false;
            }
        } catch (IOException e) {
            status = message(e);
            return false;
        }
        if (id.equals(myId)) {
            status = T.t("Bu senin kendi kodun", "That is your own code");
            return false;
        }
        if (friends.containsKey(id)) {
            status = T.t("Zaten ekli", "Already added");
            return false;
        }
        boolean theyAsked = requests.containsKey(id);
        String name = theyAsked ? requests.remove(id) : id.substring(0, 8);
        Friend f = new Friend(id, name, theyAsked);
        friends.put(id, f);
        save();
        pushFriends();
        status = theyAsked ? T.t("Arkadaş eklendi: ", "Friend added: ") + name
                : T.t("İstek gönderiliyor...", "Sending request...");
        ping(f);
        return true;
    }

    void reject(String id) {
        requests.remove(id);
        ignored.add(id);
    }

    void removeFriend(Friend f) {
        send(f, "DEL", null);
        friends.remove(f.id);
        save();
        pushFriends();
    }

    // ------------------------------------------------------------ dünya

    /** Oyun iş parçacığında çağrılır. */
    void share() {
        if (!ready() || !game.ownsWorld()) return;
        try {
            int port = game.lanPort();
            if (port == 0) port = game.openLan(allowCheats);
            if (port == 0) {
                status = T.t("Dünya açılamadı", "Could not open the world");
                return;
            }
            game.setOnlineMode(!allowOffline);
            Native.host(net, port);
            sharing = true;
            status = T.t("Dünyan arkadaşlarına açık", "Your world is open to friends");
            pingAll();
        } catch (Throwable t) {
            status = message(t);
        }
    }

    void stopSharing() {
        if (!sharing) return;
        sharing = false;
        try {
            Native.host(net, 0);
        } catch (IOException e) {
            status = message(e);
        }
        status = T.t("Dünya paylaşımı kapatıldı", "Stopped sharing");
        pingAll();
    }

    void setAllowOffline(boolean allow) {
        allowOffline = allow;
        if (sharing) game.setOnlineMode(!allow);
        save();
    }

    void invite(final Friend f) {
        if (!sharing) share();
        if (!sharing) return;
        ping(f);
        send(f, join("INV", game.worldName()), new Result() {
            public void done(boolean ok) {
                status = ok ? f.name + T.t(" davet edildi", " was invited")
                        : f.name + T.t(" davete ulaşamadı", " could not be reached");
            }
        });
    }

    /** Katılmaya engel olan sorun; yoksa null. */
    String joinBlocker(Friend f) {
        if (!f.version.isEmpty() && !f.version.equals(game.minecraftVersion())) {
            return T.t("Sürümler farklı: sende ", "Version mismatch: you have ") + game.minecraftVersion()
                    + T.t(", onda ", ", they have ") + f.version;
        }
        if (f.name.equalsIgnoreCase(game.playerName())) {
            return T.t("İkinizin oyuncu adı aynı, birini değiştirin", "You both use the same player name");
        }
        return null;
    }

    /** Ev sahibinde olup bizde olmayan modlar (yalnızca kimlikler). */
    List<String> missingMods(Friend f) {
        return diff(f.mods, game.mods());
    }

    static List<String> diff(Collection<String> theirs, Collection<String> mine) {
        Set<String> have = new HashSet<String>();
        for (String m : mine) have.add(modId(m));
        Set<String> missing = new TreeSet<String>();
        for (String m : theirs) if (!m.isEmpty() && !have.contains(modId(m))) missing.add(modId(m));
        return new ArrayList<String>(missing);
    }

    private static String modId(String m) {
        int at = m.indexOf('@');
        return at < 0 ? m : m.substring(0, at);
    }

    void joinWorld(final Friend f) {
        if (joining) return;
        String blocker = joinBlocker(f);
        if (blocker != null) {
            status = blocker;
            return;
        }
        joining = true;
        status = f.name + T.t(" ile bağlantı kuruluyor...", ": connecting...");
        daemon("MIIP join", new Runnable() {
            public void run() {
                try {
                    final int port = Native.join(net, f.id);
                    f.invited = false;
                    game.runOnGameThread(new Runnable() {
                        public void run() {
                            stopSharing();
                            status = "";
                            game.connect("127.0.0.1", port);
                        }
                    });
                } catch (Throwable t) {
                    status = T.t("Bağlanılamadı: ", "Could not connect: ") + message(t);
                } finally {
                    joining = false;
                }
            }
        });
    }

    // ------------------------------------------------------------ sohbet

    void chat(Friend f, String text) {
        text = clean(text, MAX_CHAT_LENGTH);
        if (text.isEmpty()) return;
        final Friend.ChatLine line = new Friend.ChatLine(true, text);
        addLine(f, line);
        send(f, join("MSG", text), new Result() {
            public void done(boolean ok) {
                line.failed = !ok;
            }
        });
    }

    private static void addLine(Friend f, Friend.ChatLine line) {
        synchronized (f.chat) {
            f.chat.add(line);
            if (f.chat.size() > MAX_CHAT) f.chat.remove(0);
        }
    }

    // ------------------------------------------------------------ ağ

    interface Result {
        void done(boolean ok);
    }

    private void send(final Friend f, final String msg, final Result result) {
        ExecutorService ex = senders.get(f.id);
        if (ex == null) {
            ex = Executors.newSingleThreadExecutor(new java.util.concurrent.ThreadFactory() {
                public Thread newThread(Runnable r) {
                    Thread t = new Thread(r, "MIIP send");
                    t.setDaemon(true);
                    return t;
                }
            });
            ExecutorService old = senders.putIfAbsent(f.id, ex);
            if (old != null) {
                ex.shutdown();
                ex = old;
            }
        }
        ex.execute(new Runnable() {
            public void run() {
                boolean ok = false;
                try {
                    Native.send(net, f.id, msg);
                    ok = true;
                    f.link = Native.status(net, f.id);
                } catch (Throwable t) {
                    // Arkadaş çevrimdışı olabilir; bu normaldir.
                    if (DEBUG) System.err.println("[MIIP] " + f.name + ": " + message(t));
                }
                if (result != null) result.done(ok);
            }
        });
    }

    private String presence() {
        List<String> mods = sharing ? game.mods() : Collections.<String>emptyList();
        StringBuilder m = new StringBuilder();
        for (String s : mods) {
            if (m.length() > 40_000) break;
            if (m.length() > 0) m.append(',');
            m.append(s);
        }
        return join("HI", game.playerName(), game.minecraftVersion(), game.loader(), sharing ? "1" : "0",
                sharing ? game.worldName() : "", m.toString());
    }

    private void ping(final Friend f) {
        f.nextPing = System.currentTimeMillis() + (f.online() ? PING_MS : OFFLINE_PING_MS);
        send(f, presence(), null);
    }

    private void pingAll() {
        for (Friend f : friendList()) ping(f);
    }

    private void presenceLoop() {
        while (true) {
            try {
                T.turkish = game.language().toLowerCase(Locale.ROOT).startsWith("tr");
                if (sharing && (!game.ownsWorld() || game.lanPort() == 0)) stopSharing();
                long now = System.currentTimeMillis();
                for (Friend f : friendList()) if (now >= f.nextPing) ping(f);
            } catch (Throwable t) {
                // Oyun henüz tam açılmamış olabilir; sonraki turda yeniden denenir.
            }
            try {
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    private void receiveLoop() {
        while (true) {
            try {
                String ev = Native.poll(net, 5000);
                if (ev == null) continue;
                int nl = ev.indexOf('\n');
                receive(ev.substring(0, nl), ev.substring(nl + 1).split(SEP, -1));
            } catch (Throwable t) {
                System.err.println("[MIIP] " + message(t));
            }
        }
    }

    private void receive(String id, String[] m) {
        final Friend f = friends.get(id);
        String type = m[0];
        if (f == null) {
            // Tanımadığımız biri yalnızca arkadaşlık isteği bırakabilir.
            if (type.equals("HI") && m.length > 1 && !ignored.contains(id) && !requests.containsKey(id) && requests.size() < MAX_REQUESTS) {
                String name = clean(m[1], 16);
                requests.put(id, name);
                note(name + T.t(" seni arkadaş olarak eklemek istiyor", " wants to add you as a friend"));
            }
            return;
        }
        if (type.equals("DEL")) {
            friends.remove(id);
            save();
            pushFriends();
            return;
        }
        boolean wasOnline = f.online();
        f.lastSeen = System.currentTimeMillis();
        if (type.equals("HI") && m.length >= 7) {
            String name = clean(m[1], 16);
            boolean changed = !f.mutual || !name.equals(f.name);
            f.name = name;
            f.mutual = true;
            f.version = clean(m[2], 32);
            f.loader = clean(m[3], 16);
            f.hosting = m[4].equals("1");
            f.world = clean(m[5], 64);
            f.mods = m[6].isEmpty() ? Collections.<String>emptyList() : Arrays.asList(m[6].split(","));
            if (!f.hosting) f.invited = false;
            if (changed) save();
            if (!wasOnline) ping(f);
        } else if (type.equals("MSG") && m.length > 1) {
            String text = clean(m[1], MAX_CHAT_LENGTH);
            addLine(f, new Friend.ChatLine(false, text));
            f.unread++;
            note("<" + f.name + "> " + text);
        } else if (type.equals("INV")) {
            f.invited = true;
            note(f.name + T.t(" seni dünyasına davet etti! ESC > MIIP > Katıl", " invited you! ESC > MIIP > Join"));
        }
    }

    private void note(final String text) {
        game.runOnGameThread(new Runnable() {
            public void run() {
                game.notify("[MIIP] " + text);
            }
        });
    }

    // ------------------------------------------------------------ yardımcılar

    private static String join(String... parts) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) sb.append(SEP);
            sb.append(parts[i] == null ? "" : parts[i].replace(SEP, " "));
        }
        return sb.toString();
    }

    /** Karşıdan gelen metinden denetim ve renk kodlarını atar. */
    static String clean(String s, int max) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length() && sb.length() < max; i++) {
            char c = s.charAt(i);
            if (c >= ' ' && c != '\u00a7' && c != 127) sb.append(c);
        }
        return sb.toString().trim();
    }

    static String message(Throwable t) {
        return t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
    }

    static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder();
        for (byte x : b) sb.append(String.format("%02x", x));
        return sb.toString();
    }

    static byte[] unhex(String s) {
        if (!s.matches("([0-9a-fA-F]{2})*")) return new byte[0];
        byte[] b = new byte[s.length() / 2];
        for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(s.substring(i * 2, i * 2 + 2), 16);
        return b;
    }
}
