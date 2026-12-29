package miip.core;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Callable;

/** İki MIIP'i gerçek ağ üzerinden konuşturur. Minecraft yerine geri yankılayan bir TCP sunucusu kullanır. */
public final class EndToEndTest {
    static final class FakeGame implements Game {
        final String name;
        volatile boolean world;
        volatile int port;
        volatile boolean online = true;
        volatile int connectedPort;
        volatile String lastNote = "";
        volatile String version = "1.12.2";
        List<String> mods = Arrays.asList("miip@1", "jei@4");

        FakeGame(String name) { this.name = name; }
        public String playerName() { return name; }
        public String minecraftVersion() { return version; }
        public String loader() { return "forge"; }
        public List<String> mods() { return mods; }
        public String language() { return "tr_tr"; }
        public boolean ownsWorld() { return world; }
        public String worldName() { return "Dünya"; }
        public int lanPort() { return world ? port : 0; }
        public int openLan(boolean cheats) { return port; }
        public void setOnlineMode(boolean o) { online = o; }
        public void connect(String host, int p) { connectedPort = p; }
        public void closeScreen() { }
        public void notify(String text) { lastNote = text; }
        public void runOnGameThread(Runnable r) { r.run(); }
        public String getClipboard() { return ""; }
        public void setClipboard(String s) { }
    }

    static void until(String what, int seconds, Callable<Boolean> c) throws Exception {
        long start = System.currentTimeMillis();
        while (!c.call()) {
            if (System.currentTimeMillis() - start > seconds * 1000L) throw new AssertionError("OLMADI: " + what);
            Thread.sleep(50);
        }
        System.out.println("ok  " + what + " (" + (System.currentTimeMillis() - start) + " ms)");
    }

    static void check(String what, boolean ok) {
        if (!ok) throw new AssertionError("OLMADI: " + what);
        System.out.println("ok  " + what);
    }

    static Miip peer(FakeGame g) throws IOException {
        Miip m = new Miip(g, Files.createTempDirectory("miip-" + g.name));
        m.start();
        return m;
    }

    static Friend only(Miip m) { return m.friendList().get(0); }

    static ServerSocket echo() throws IOException {
        final ServerSocket ss = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"));
        Thread t = new Thread() {
            public void run() {
                while (true) {
                    try {
                        final Socket s = ss.accept();
                        Thread c = new Thread() {
                            public void run() {
                                try {
                                    InputStream in = s.getInputStream();
                                    byte[] b = new byte[8192];
                                    for (int n; (n = in.read(b)) > 0; ) s.getOutputStream().write(b, 0, n);
                                    s.close();
                                } catch (IOException e) { /* bağlantı koptu */ }
                            }
                        };
                        c.setDaemon(true);
                        c.start();
                    } catch (IOException e) { return; }
                }
            }
        };
        t.setDaemon(true);
        t.start();
        return ss;
    }

    static boolean tunnelWorks(int port) {
        try (Socket s = new Socket("127.0.0.1", port)) {
            s.setSoTimeout(3000);
            s.getOutputStream().write(7);
            return s.getInputStream().read() == 7;
        } catch (IOException e) {
            return false;
        }
    }

    public static void main(String[] a) throws Exception {
        final FakeGame ga = new FakeGame("Ahmet"), gb = new FakeGame("Mehmet"), gc = new FakeGame("Yabanci");
        final Miip A = peer(ga), B = peer(gb), C = peer(gc);
        ga.port = echo().getLocalPort();

        check("bozuk kod reddedilir", !A.addFriend("merhaba"));
        check("kendi kodu reddedilir", !A.addFriend(A.myCode()));

        A.addFriend(B.myCode());
        until("istek B'ye ulaştı", 40, () -> B.requestList().containsKey(A.myCode()));
        check("istekte ad görünüyor", B.requestList().get(A.myCode()).equals("Ahmet"));
        check("B kabul etti", B.addFriend(A.myCode()));
        until("iki taraf çevrimiçi", 30, () -> only(A).online() && only(B).online() && only(A).mutual);
        check("ad güncellendi", only(A).name.equals("Mehmet"));

        A.chat(only(A), "Selam, ğüşiöç 😀 §4renk");
        until("sohbet ulaştı", 15, () -> !only(B).chat.isEmpty());
        check("Türkçe/emoji korunur, renk kodu atılır", only(B).chat.get(0).text.equals("Selam, ğüşiöç 😀 4renk"));
        for (int i = 0; i < 20; i++) B.chat(only(B), "m" + i);
        until("20 mesaj ulaştı", 15, () -> only(A).chat.size() == 21);
        for (int i = 0; i < 20; i++) check0(only(A).chat.get(i + 1).text.equals("m" + i));
        System.out.println("ok  mesaj sırası korunuyor");

        ga.world = true;
        A.invite(only(A));
        until("davet ulaştı", 15, () -> only(B).invited && only(B).hosting);
        check("lisanssız girişe izin verildi", !ga.online);

        gb.mods = Arrays.asList("miip@1");
        check("eksik mod bulundu", B.missingMods(only(B)).equals(Arrays.asList("jei")));
        gb.version = "1.20.1";
        B.joinWorld(only(B));
        check("sürüm farkı engellendi", gb.connectedPort == 0 && B.status.contains("Sürümler"));
        gb.version = "1.12.2";
        B.joinWorld(only(B));
        until("dünyaya bağlanıldı", 20, () -> gb.connectedPort != 0);

        try (Socket s = new Socket("127.0.0.1", gb.connectedPort)) {
            final byte[] data = new byte[Integer.getInteger("miip.test.bytes", 20_000_000)];
            new Random(1).nextBytes(data);
            byte[] back = new byte[data.length];
            long t = System.nanoTime();
            final Socket fs = s;
            Thread w = new Thread(() -> { try { fs.getOutputStream().write(data); } catch (IOException e) { throw new RuntimeException(e); } });
            w.start();
            new DataInputStream(s.getInputStream()).readFully(back);
            check(data.length / 1000 + " KB gidip geldi, bozulma yok (" + (System.nanoTime() - t) / 1000000 + " ms)", Arrays.equals(data, back));
            s.setTcpNoDelay(true);
            t = System.nanoTime();
            for (int i = 0; i < 100; i++) { s.getOutputStream().write(i); check0(s.getInputStream().read() == i); }
            System.out.println("ok  ortalama gidiş-dönüş " + (System.nanoTime() - t) / 100000 / 1000.0 + " ms, " + Native.status(net(B), A.myCode()));
        }

        // Yabancı, kodu bilse bile dünyaya giremez.
        int cport = 0;
        try { cport = Native.join(net(C), A.myCode()); } catch (IOException e) { /* reddedildi */ }
        check("yabancı dünyaya giremez", cport == 0 || !tunnelWorks(cport));

        check("tünel açık", tunnelWorks(gb.connectedPort));
        A.stopSharing();
        check("paylaşım kapanınca tünel kesilir", !tunnelWorks(gb.connectedPort));
        A.share();
        until("yeniden açınca aynı port çalışır", 20, () -> tunnelWorks(gb.connectedPort));
        A.removeFriend(only(A));
        until("silinince iki taraftan da kalkar", 15, () -> A.friendList().isEmpty() && B.friendList().isEmpty());
        check("silinen arkadaş giremez", !tunnelWorks(gb.connectedPort));
        System.out.println("HEPSİ GEÇTİ");
        System.exit(0);
    }

    static void check0(boolean ok) { if (!ok) throw new AssertionError("OLMADI"); }

    static long net(Miip m) throws Exception {
        java.lang.reflect.Field f = Miip.class.getDeclaredField("net");
        f.setAccessible(true);
        return f.getLong(m);
    }
}
