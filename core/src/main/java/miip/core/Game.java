package miip.core;

import java.util.List;

/**
 * Minecraft'a dokunan her şey burada. Her Minecraft sürümü yalnızca bunu ve
 * {@link Gfx}'i uygular; geri kalan kod bütün sürümlerde aynıdır.
 */
public interface Game {
    String playerName();
    String minecraftVersion();
    /** "fabric", "forge", "neoforge" */
    String loader();
    /** Yüklü modlar, "kimlik@sürüm" biçiminde. */
    List<String> mods();
    /** Oyun dili, ör. "tr_tr". */
    String language();

    /** Oyuncu kendi tek oyunculu dünyasında mı? */
    boolean ownsWorld();
    String worldName();
    /** LAN'a açıksa port, değilse 0. */
    int lanPort();
    /**
     * Dünyayı LAN'a açar ve portu döndürür (açılamazsa 0). Oyun iş parçacığında çağrılır.
     */
    int openLan(boolean cheats);
    /** false: Mojang hesap doğrulaması kapalı. Oyun iş parçacığında çağrılır. */
    void setOnlineMode(boolean online);

    /** Varsa mevcut dünyadan çıkıp adrese bağlanır. Oyun iş parçacığında çağrılır. */
    void connect(String host, int port);
    void closeScreen();
    /** Oyun içindeyse sohbet satırı olarak gösterir. Oyun iş parçacığında çağrılır. */
    void notify(String text);
    void runOnGameThread(Runnable r);

    String getClipboard();
    void setClipboard(String s);
}
