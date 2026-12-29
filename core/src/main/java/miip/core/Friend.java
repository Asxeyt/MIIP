package miip.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class Friend {
    public final String id;
    volatile String name;
    /** Karşı taraf da bizi ekledi mi? */
    volatile boolean mutual;

    volatile long lastSeen;
    volatile String version = "";
    volatile String loader = "";
    volatile boolean hosting;
    volatile String world = "";
    volatile List<String> mods = Collections.emptyList();
    volatile boolean invited;
    volatile int unread;
    volatile String link = "";
    volatile long nextPing;
    final List<ChatLine> chat = new ArrayList<ChatLine>();

    Friend(String id, String name, boolean mutual) {
        this.id = id;
        this.name = name;
        this.mutual = mutual;
    }

    boolean online() {
        return System.currentTimeMillis() - lastSeen < Miip.ONLINE_WINDOW_MS;
    }

    static final class ChatLine {
        final boolean mine;
        final String text;
        volatile boolean failed;

        ChatLine(boolean mine, String text) {
            this.mine = mine;
            this.text = text;
        }
    }
}
