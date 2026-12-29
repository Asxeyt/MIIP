package miip.core;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.Callable;

/** Yalnızca geliştirme: iki gerçek Minecraft'ı insan eli değmeden buluşturur. Yayınlanan jar'a girmez. */
public final class AutoTest {
    public interface Driver {
        boolean onTitleScreen();
        /** Açık ekranda MIIP düğmesi var mı? */
        boolean hasButton();
        void createWorld();
        boolean inRemoteWorld();
        /** Bulunulan dünyadaki oyuncu sayısı. */
        int players();
        void openMiip();
        void screenshot(String name);
        void quit();
    }

    private static Driver d;
    private static Miip m;

    public static void start(final Driver driver) {
        final String role = System.getProperty("miip.autotest");
        if (role == null) return;
        d = driver;
        m = Miip.get();
        Thread t = new Thread(new Runnable() {
            public void run() {
                try {
                    if (role.equals("host")) host();
                    else join();
                    log("PASS " + role);
                } catch (Throwable e) {
                    log("FAIL " + role + ": " + e + " status=" + m.status + " error=" + m.error);
                    shot("fail-" + role);
                }
                sleep(4000);
                game(new Runnable() { public void run() { d.quit(); } });
            }
        }, "MIIP autotest");
        t.setDaemon(true);
        t.start();
    }

    private static Friend meet(String me, String other) throws Exception {
        until("ready", 60, new Callable<Boolean>() { public Boolean call() { return m.ready(); } });
        until("title", 180, new Callable<Boolean>() { public Boolean call() { return d.onTitleScreen(); } });
        until("button on title", 15, new Callable<Boolean>() { public Boolean call() { return d.hasButton(); } });
        sleep(2500);
        shot("title-" + me);
        Path dir = Paths.get(System.getProperty("miip.autotest.dir"));
        Files.write(dir.resolve(me + ".code"), m.myCode().getBytes("UTF-8"));
        final Path theirs = dir.resolve(other + ".code");
        until("code of " + other, 300, new Callable<Boolean>() { public Boolean call() throws Exception { return Files.exists(theirs) && Files.size(theirs) == 64; } });
        m.addFriend(new String(Files.readAllBytes(theirs), "UTF-8"));
        final Friend f = m.friendList().get(0);
        until("friend online", 60, new Callable<Boolean>() { public Boolean call() { return f.online() && f.mutual; } });
        return f;
    }

    private static void host() throws Exception {
        final Friend f = meet("host", "join");
        game(new Runnable() { public void run() { d.createWorld(); } });
        until("own world", 180, new Callable<Boolean>() { public Boolean call() { return m.game.ownsWorld(); } });
        sleep(5000);
        game(new Runnable() { public void run() { m.invite(f); } });
        until("friend entered world", 120, new Callable<Boolean>() { public Boolean call() { return d.players() == 2; } });
        m.chat(f, "Hoş geldin!");
        until("chat reply", 60, new Callable<Boolean>() { public Boolean call() { return f.chat.size() >= 2; } });
        ui("host");
        until("friend left", 90, new Callable<Boolean>() { public Boolean call() { return d.players() == 1; } });
    }

    private static void join() throws Exception {
        final Friend f = meet("join", "host");
        until("invited", 240, new Callable<Boolean>() { public Boolean call() { return f.invited && f.hosting; } });
        ui("join");
        m.joinWorld(f);
        until("in remote world", 90, new Callable<Boolean>() { public Boolean call() { return d.inRemoteWorld() && d.players() == 2; } });
        until("chat", 60, new Callable<Boolean>() { public Boolean call() { return f.chat.size() >= 1; } });
        m.chat(f, "Geldim, dünya çalışıyor :)");
        sleep(8000);
        log("link " + f.link);
        shot("world-join");
    }

    private static void ui(String who) {
        game(new Runnable() { public void run() { d.openMiip(); } });
        sleep(1500);
        shot("ui-" + who);
        sleep(1000);
        game(new Runnable() { public void run() { m.game.closeScreen(); } });
    }

    private static void shot(final String name) {
        game(new Runnable() { public void run() { d.screenshot(name + ".png"); } });
        sleep(500);
    }

    private static void game(Runnable r) { m.game.runOnGameThread(r); }

    private static void until(String what, int seconds, Callable<Boolean> c) throws Exception {
        long end = System.currentTimeMillis() + seconds * 1000L;
        while (!c.call()) {
            if (System.currentTimeMillis() > end) throw new Exception("timeout: " + what);
            sleep(100);
        }
        log("ok " + what);
    }

    private static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException e) { throw new RuntimeException(e); }
    }

    private static void log(String s) { System.out.println("[AUTOTEST] " + s); }
}
