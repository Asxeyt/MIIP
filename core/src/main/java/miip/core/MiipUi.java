package miip.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Bütün sürümlerde aynı görünen tek ekran. Solda arkadaşlar, sağda seçili arkadaşla
 * sohbet ve işlemler. Minecraft'ın kendi düğmelerini kullanmaz, bu yüzden sürüme bağlı değildir.
 */
public final class MiipUi {
    public enum Key { ENTER, BACKSPACE, PASTE }

    private static final int BG = 0xE0101418, PANEL = 0xFF1B2127, HOVER = 0xFF323C46, BUTTON = 0xFF28313A;
    private static final int ACCENT = 0xFF2E9E5B, ACCENT_HOVER = 0xFF38BA6C, DANGER = 0xFF8E3434;
    private static final int TEXT = 0xFFF2F5F7, DIM = 0xFF9AA7B2, GREEN = 0xFF55E38E, YELLOW = 0xFFFFD166, RED = 0xFFFF7B7B;
    private static final int ROW = 22, LINE = 10;

    private final Miip miip;
    private final List<Hit> hits = new ArrayList<Hit>();
    private String selected;
    private String input = "";
    private boolean adding;
    private Friend confirmJoin;
    private Friend confirmDelete;
    private int listScroll, chatScroll;
    private int split;
    private int mx, my;
    private Gfx g;

    private static final class Hit {
        final int x1, y1, x2, y2;
        final Runnable action;

        Hit(int x1, int y1, int x2, int y2, Runnable action) {
            this.x1 = x1;
            this.y1 = y1;
            this.x2 = x2;
            this.y2 = y2;
            this.action = action;
        }
    }

    public MiipUi(Miip miip) {
        this.miip = miip;
        miip.status = "";
        for (Friend f : miip.friendList()) {
            if (selected == null || f.invited || f.unread > 0) selected = f.id;
        }
    }

    // ------------------------------------------------------------ girdi

    public boolean click(int x, int y) {
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (x >= h.x1 && x < h.x2 && y >= h.y1 && y < h.y2) {
                h.action.run();
                return true;
            }
        }
        return false;
    }

    public void scroll(int x, double amount) {
        int d = amount > 0 ? 1 : amount < 0 ? -1 : 0;
        if (x < split) listScroll = Math.max(0, listScroll - d);
        else chatScroll = Math.max(0, chatScroll + d * 2);
    }

    public void type(char c) {
        if (c >= ' ' && c != 127 && c != '\u00a7' && input.length() < Miip.MAX_CHAT_LENGTH) input += c;
    }

    public void key(Key k) {
        if (k == Key.BACKSPACE && !input.isEmpty()) {
            int cut = input.length() - 1;
            if (cut > 0 && Character.isSurrogatePair(input.charAt(cut - 1), input.charAt(cut))) cut--;
            input = input.substring(0, cut);
        } else if (k == Key.PASTE) {
            String clip = miip.game.getClipboard();
            if (clip != null) for (char c : clip.trim().toCharArray()) type(c);
        } else if (k == Key.ENTER) {
            submit();
        }
    }

    private void submit() {
        if (input.trim().isEmpty()) return;
        if (adding) {
            String id = input.trim().toLowerCase(java.util.Locale.ROOT);
            if (miip.addFriend(input)) {
                selected = id;
                adding = false;
                input = "";
            }
            return;
        }
        Friend f = current();
        if (f == null) return;
        miip.chat(f, input);
        input = "";
        chatScroll = 0;
    }

    private Friend current() {
        for (Friend f : miip.friendList()) if (f.id.equals(selected)) return f;
        return null;
    }

    // ------------------------------------------------------------ çizim

    public void render(Gfx gfx, int w, int h, int mouseX, int mouseY) {
        g = gfx;
        mx = mouseX;
        my = mouseY;
        hits.clear();
        split = Math.max(112, Math.min(170, w / 3));
        g.rect(0, 0, w, h, BG);

        if (miip.error != null) {
            g.text("MIIP", 8, 8, TEXT);
            int y = 26;
            for (String l : wrap(miip.error, w - 16)) {
                g.text(l, 8, y, RED);
                y += LINE + 2;
            }
            button(w - 58, 4, 54, T.t("Kapat", "Close"), BUTTON, close());
            return;
        }
        header(w);
        friends(h);
        if (confirmJoin != null) confirmJoinPanel(w);
        else if (confirmDelete != null) confirmDeletePanel(w);
        else if (adding) addPanel(w);
        else friendPanel(w, h);
        if (!miip.status.isEmpty()) g.text(fit(miip.status, w - split - 12), split + 6, h - 34, YELLOW);
    }

    private void header(int w) {
        g.rect(0, 0, w, 24, PANEL);
        g.text("MIIP", 8, 8, GREEN);
        int x = w - 58;
        button(x, 4, 54, T.t("Kapat", "Close"), BUTTON, close());
        if (!miip.ready()) {
            g.text(T.t("Ağ açılıyor...", "Starting network..."), 40, 8, DIM);
            return;
        }
        x -= 88;
        button(x, 4, 84, T.t("Kodumu kopyala", "Copy my code"), BUTTON, new Runnable() {
            public void run() {
                miip.game.setClipboard(miip.myCode());
                miip.status = T.t("Kodun kopyalandı, arkadaşına gönder", "Code copied, send it to your friend");
            }
        });
        if (miip.game.ownsWorld()) {
            x -= 88;
            final boolean on = miip.sharing;
            button(x, 4, 84, on ? T.t("Paylaşımı kapat", "Stop sharing") : T.t("Dünyayı aç", "Open world"),
                    on ? DANGER : ACCENT, new Runnable() {
                        public void run() {
                            if (on) miip.stopSharing();
                            else miip.share();
                        }
                    });
        }
    }

    private Runnable close() {
        return new Runnable() {
            public void run() {
                miip.game.closeScreen();
            }
        };
    }

    private void friends(int h) {
        g.rect(0, 25, split, h, PANEL);
        int y = 28;
        button(4, y, split - 8, T.t("+ Arkadaş ekle", "+ Add friend"), adding ? ACCENT : BUTTON, new Runnable() {
            public void run() {
                adding = true;
                confirmJoin = null;
                confirmDelete = null;
                input = "";
            }
        });
        y += 20;
        for (final Map.Entry<String, String> r : miip.requestList().entrySet()) {
            if (y + 30 > h) return;
            g.text(fit(r.getValue() + T.t(" eklemek istiyor", " wants to add you"), split - 10), 6, y, YELLOW);
            int half = (split - 12) / 2;
            button(4, y + 10, half, T.t("Kabul", "Accept"), ACCENT, new Runnable() {
                public void run() {
                    if (miip.addFriend(r.getKey())) selected = r.getKey();
                }
            });
            button(8 + half, y + 10, half, T.t("Reddet", "Decline"), DANGER, new Runnable() {
                public void run() {
                    miip.reject(r.getKey());
                }
            });
            y += 30;
        }
        List<Friend> list = miip.friendList();
        int bottom = h - (miip.game.ownsWorld() ? 34 : 4);
        int rows = Math.max(1, (bottom - y) / ROW);
        listScroll = Math.min(listScroll, Math.max(0, list.size() - rows));
        for (int i = listScroll; i < list.size() && i < listScroll + rows; i++) {
            final Friend f = list.get(i);
            boolean sel = f.id.equals(selected) && !adding;
            g.rect(4, y, split - 4, y + ROW - 2, sel || over(4, y, split - 4, y + ROW - 2) ? HOVER : BUTTON);
            g.rect(4, y, 6, y + ROW - 2, f.online() ? GREEN : DIM);
            String badge = f.invited ? "!" : f.unread > 0 ? String.valueOf(f.unread) : "";
            g.text(fit(f.name, split - 24 - g.textWidth(badge)), 10, y + 2, TEXT);
            g.text(badge, split - 8 - g.textWidth(badge), y + 2, YELLOW);
            g.text(fit(state(f), split - 18), 10, y + 11, f.hosting && f.online() ? GREEN : DIM);
            hits.add(new Hit(4, y, split - 4, y + ROW - 2, new Runnable() {
                public void run() {
                    selected = f.id;
                    adding = false;
                    confirmJoin = null;
                    confirmDelete = null;
                    input = "";
                    chatScroll = 0;
                }
            }));
            y += ROW;
        }
        if (miip.game.ownsWorld()) {
            toggle(h - 31, T.t("Lisanssız girebilir", "Allow offline accounts"), miip.allowOffline, new Runnable() {
                public void run() {
                    miip.setAllowOffline(!miip.allowOffline);
                }
            });
            if (!miip.sharing && miip.game.lanPort() == 0) {
                toggle(h - 16, T.t("Hilelere izin ver", "Allow cheats"), miip.allowCheats, new Runnable() {
                    public void run() {
                        miip.allowCheats = !miip.allowCheats;
                    }
                });
            }
        }
    }

    private void toggle(int y, String label, boolean on, Runnable action) {
        g.rect(6, y, 16, y + 10, on ? ACCENT : BUTTON);
        g.text(fit(label, split - 26), 20, y + 1, TEXT);
        hits.add(new Hit(4, y, split - 4, y + 12, action));
    }

    private static String state(Friend f) {
        if (!f.online()) return f.mutual ? T.t("çevrimdışı", "offline") : T.t("kabul bekleniyor", "pending");
        if (f.hosting) return T.t("dünyası açık", "hosting");
        return f.version.isEmpty() ? T.t("çevrimiçi", "online") : f.loader + " " + f.version;
    }

    private void friendPanel(int w, int h) {
        final Friend f = current();
        int x = split + 6;
        if (f == null) {
            paragraph(T.t("1) \"Kodumu kopyala\"ya bas ve kodu arkadaşına gönder.\n2) Onun kodunu \"Arkadaş ekle\" ile ekle.\n"
                            + "3) Dünyana gir, ESC > MIIP > Dünyayı aç, sonra davet et.",
                    "1) Click \"Copy my code\" and send it to your friend.\n2) Add their code with \"Add friend\".\n"
                            + "3) Enter your world, ESC > MIIP > Open world, then invite."), x, 34, w - x - 6, DIM);
            return;
        }
        f.unread = 0;
        g.text(fit(f.name, w - x - 156), x, 31, TEXT);
        if (f.online() && !f.link.isEmpty()) g.text(link(f.link), x, 41, DIM);
        int bx = w - 40;
        button(bx, 28, 36, T.t("Sil", "Delete"), DANGER, new Runnable() {
            public void run() {
                confirmDelete = f;
            }
        });
        if (f.online() && f.hosting) {
            bx -= 58;
            button(bx, 28, 54, miip.joining ? "..." : T.t("Katıl", "Join"), ACCENT, new Runnable() {
                public void run() {
                    if (miip.joinBlocker(f) == null && !miip.missingMods(f).isEmpty()) confirmJoin = f;
                    else miip.joinWorld(f);
                }
            });
        }
        if (f.online() && miip.game.ownsWorld()) {
            bx -= 58;
            button(bx, 28, 54, T.t("Davet et", "Invite"), ACCENT, new Runnable() {
                public void run() {
                    miip.invite(f);
                }
            });
        }

        List<String> lines = new ArrayList<String>();
        List<Integer> colors = new ArrayList<Integer>();
        synchronized (f.chat) {
            for (Friend.ChatLine c : f.chat) {
                String who = c.mine ? T.t("Sen", "You") : f.name;
                for (String l : wrap(who + ": " + c.text + (c.failed ? T.t(" (iletilemedi)", " (not delivered)") : ""), w - x - 8)) {
                    lines.add(l);
                    colors.add(c.failed ? RED : c.mine ? DIM : TEXT);
                }
            }
        }
        int top = 54, bottom = h - 38;
        int rows = Math.max(1, (bottom - top) / LINE);
        chatScroll = Math.min(chatScroll, Math.max(0, lines.size() - rows));
        int end = lines.size() - chatScroll;
        int start = Math.max(0, end - rows);
        for (int i = start; i < end; i++) g.text(lines.get(i), x, top + (i - start) * LINE, colors.get(i));
        inputBox(x, h - 22, w - x - 64, T.t("Mesaj yaz...", "Type a message..."));
        button(w - 56, h - 22, 52, T.t("Gönder", "Send"), ACCENT, new Runnable() {
            public void run() {
                submit();
            }
        });
    }

    private static String link(String s) {
        String ms = s.substring(s.indexOf(' ') + 1) + " ms";
        return (s.startsWith("direct") ? T.t("doğrudan bağlantı, ", "direct, ") : T.t("aktarmalı bağlantı, ", "relayed, ")) + ms;
    }

    private void addPanel(int w) {
        int x = split + 6;
        int y = paragraph(T.t("Arkadaşının kodunu yapıştır (Ctrl+V). O da seni kabul edince ikiniz de listede görünürsünüz.",
                "Paste your friend's code (Ctrl+V). Once they accept, you will see each other."), x, 32, w - x - 6, DIM);
        inputBox(x, y + 4, w - x - 6, T.t("Arkadaş kodu", "Friend code"));
        button(x, y + 26, 60, T.t("Yapıştır", "Paste"), BUTTON, new Runnable() {
            public void run() {
                input = "";
                key(Key.PASTE);
            }
        });
        button(x + 64, y + 26, 60, T.t("Ekle", "Add"), ACCENT, new Runnable() {
            public void run() {
                submit();
            }
        });
        button(x + 128, y + 26, 54, T.t("Vazgeç", "Cancel"), BUTTON, new Runnable() {
            public void run() {
                adding = false;
                input = "";
            }
        });
    }

    private void confirmJoinPanel(int w) {
        final Friend f = confirmJoin;
        List<String> missing = miip.missingMods(f);
        String names = missing.size() > 12 ? missing.subList(0, 12) + " +" + (missing.size() - 12) : missing.toString();
        int x = split + 6;
        int y = paragraph(T.t("Onda olup sende olmayan modlar:", "Mods they have and you don't:"), x, 32, w - x - 6, YELLOW);
        y = paragraph(names.substring(1).replace("]", ""), x, y + 2, w - x - 6, TEXT);
        y = paragraph(T.t("Blok veya eşya ekleyen bir mod eksikse giremezsin. Sadece görüntü modlarıysa sorun olmaz.",
                "You can't join if a content mod is missing. Client-only mods are fine."), x, y + 4, w - x - 6, DIM);
        button(x, y + 6, 80, T.t("Yine de katıl", "Join anyway"), ACCENT, new Runnable() {
            public void run() {
                confirmJoin = null;
                miip.joinWorld(f);
            }
        });
        button(x + 84, y + 6, 54, T.t("Vazgeç", "Cancel"), BUTTON, new Runnable() {
            public void run() {
                confirmJoin = null;
            }
        });
    }

    private void confirmDeletePanel(int w) {
        final Friend f = confirmDelete;
        int x = split + 6;
        int y = paragraph(f.name + T.t(" arkadaş listenden silinsin mi?", ": remove from your friends?"), x, 32, w - x - 6, TEXT);
        button(x, y + 6, 54, T.t("Sil", "Delete"), DANGER, new Runnable() {
            public void run() {
                confirmDelete = null;
                miip.removeFriend(f);
            }
        });
        button(x + 58, y + 6, 54, T.t("Vazgeç", "Cancel"), BUTTON, new Runnable() {
            public void run() {
                confirmDelete = null;
            }
        });
    }

    // ------------------------------------------------------------ parçalar

    private boolean over(int x1, int y1, int x2, int y2) {
        return mx >= x1 && mx < x2 && my >= y1 && my < y2;
    }

    private void button(int x, int y, int w, String label, int color, Runnable action) {
        boolean o = over(x, y, x + w, y + 16);
        g.rect(x, y, x + w, y + 16, !o ? color : color == ACCENT ? ACCENT_HOVER : HOVER);
        String s = fit(label, w - 4);
        g.text(s, x + (w - g.textWidth(s)) / 2, y + 4, TEXT);
        hits.add(new Hit(x, y, x + w, y + 16, action));
    }

    private void inputBox(int x, int y, int w, String hint) {
        g.rect(x, y, x + w, y + 16, 0xFF0B0E11);
        if (input.isEmpty()) {
            g.text(fit(hint, w - 8), x + 4, y + 4, DIM);
            return;
        }
        String s = input;
        while (s.length() > 1 && g.textWidth(s) > w - 14) s = s.substring(1);
        boolean blink = System.currentTimeMillis() / 500 % 2 == 0;
        g.text(blink ? s + "_" : s, x + 4, y + 4, TEXT);
    }

    private int paragraph(String s, int x, int y, int w, int color) {
        for (String part : s.split("\n")) {
            for (String l : wrap(part, w)) {
                g.text(l, x, y, color);
                y += LINE;
            }
        }
        return y;
    }

    private String fit(String s, int w) {
        if (g.textWidth(s) <= w) return s;
        while (!s.isEmpty() && g.textWidth(s + "...") > w) s = s.substring(0, s.length() - 1);
        return s + "...";
    }

    private List<String> wrap(String s, int w) {
        List<String> out = new ArrayList<String>();
        while (g.textWidth(s) > w && s.length() > 1) {
            int n = s.length();
            while (n > 1 && g.textWidth(s.substring(0, n)) > w) n--;
            int space = s.lastIndexOf(' ', n);
            if (space > 0) n = space;
            out.add(s.substring(0, n));
            s = s.substring(n).trim();
        }
        out.add(s);
        return out;
    }
}
