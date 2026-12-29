package miip.mc;

import java.util.ArrayList;
import java.util.List;
import miip.core.Game;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.util.HttpUtil;
//#if FABRIC
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
//#elif FORGE
import net.minecraftforge.fml.ModList;
//#else
import net.neoforged.fml.ModList;
//#endif

class GameImpl implements Game {
    private static Minecraft mc() {
        return Minecraft.getInstance();
    }

    public String playerName() {
        return mc().getUser().getName();
    }

    public String minecraftVersion() {
        return "@MC@";
    }

    public String loader() {
        //#if FABRIC
        return "fabric";
        //#elif FORGE
        return "forge";
        //#else
        return "neoforge";
        //#endif
    }

    public List<String> mods() {
        List<String> out = new ArrayList<>();
        //#if FABRIC
        for (ModContainer m : FabricLoader.getInstance().getAllMods()) {
            // Başka bir modun içine gömülü kütüphaneleri listeleme.
            if (m.getContainingMod().isPresent()) continue;
            out.add(m.getMetadata().getId() + "@" + m.getMetadata().getVersion().getFriendlyString());
        }
        //#elif FORGE && MC >= 260100
        ModList.getMods().forEach(m -> out.add(m.getModId() + "@" + m.getVersion()));
        //#else
        ModList.get().getMods().forEach(m -> out.add(m.getModId() + "@" + m.getVersion()));
        //#endif
        return out;
    }

    public String language() {
        return mc().options.languageCode;
    }

    public boolean ownsWorld() {
        return mc().getSingleplayerServer() != null && mc().level != null;
    }

    public String worldName() {
        IntegratedServer s = mc().getSingleplayerServer();
        if (s == null) return "";
        //#if MC >= 11600
        return s.getWorldData().getLevelName();
        //#else
        return s.getLevelName();
        //#endif
    }

    public int lanPort() {
        IntegratedServer s = mc().getSingleplayerServer();
        return s == null || !s.isPublished() ? 0 : s.getPort();
    }

    public int openLan(boolean cheats) {
        IntegratedServer s = mc().getSingleplayerServer();
        if (s == null) return 0;
        int port = HttpUtil.getAvailablePort();
        return Compat.publish(s, cheats, port) ? port : 0;
    }

    public void setOnlineMode(boolean online) {
        IntegratedServer s = mc().getSingleplayerServer();
        if (s != null) s.setUsesAuthentication(online);
    }

    public void connect(String host, int port) {
        Compat.connect(mc(), host, port);
    }

    public void closeScreen() {
        Screen s = Compat.screen(mc());
        if (s instanceof MiipScreen) Compat.setScreen(mc(), ((MiipScreen) s).parent);
    }

    public void notify(String text) {
        if (mc().player != null) Compat.chatLine(mc(), text);
    }

    public void runOnGameThread(Runnable r) {
        mc().execute(r);
    }

    public String getClipboard() {
        return mc().keyboardHandler.getClipboard();
    }

    public void setClipboard(String s) {
        mc().keyboardHandler.setClipboard(s);
    }
}
