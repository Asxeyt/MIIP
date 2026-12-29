package miip.mc;

import java.util.ArrayList;
import java.util.List;
import miip.core.Game;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.util.text.TextComponentString;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;

class GameImpl implements Game {
    private final Minecraft mc = Minecraft.getMinecraft();

    public String playerName() {
        return mc.getSession().getUsername();
    }

    public String minecraftVersion() {
        return "1.12.2";
    }

    public String loader() {
        return "forge";
    }

    public List<String> mods() {
        List<String> out = new ArrayList<String>();
        for (ModContainer m : Loader.instance().getActiveModList()) out.add(m.getModId() + "@" + m.getVersion());
        return out;
    }

    public String language() {
        return mc.gameSettings.language;
    }

    public boolean ownsWorld() {
        IntegratedServer s = mc.getIntegratedServer();
        return mc.isIntegratedServerRunning() && s != null && mc.world != null;
    }

    public String worldName() {
        IntegratedServer s = mc.getIntegratedServer();
        return s == null ? "" : s.getWorldName();
    }

    public int lanPort() {
        IntegratedServer s = mc.getIntegratedServer();
        if (s == null || !s.getPublic()) return 0;
        return LanPort.find(s);
    }

    public int openLan(boolean cheats) {
        IntegratedServer s = mc.getIntegratedServer();
        if (s == null) return 0;
        return s.shareToLAN(s.getGameType(), cheats) == null ? 0 : LanPort.find(s);
    }

    public void setOnlineMode(boolean online) {
        IntegratedServer s = mc.getIntegratedServer();
        if (s != null) s.setOnlineMode(online);
    }

    public void connect(String host, int port) {
        if (mc.world != null) {
            mc.world.sendQuittingDisconnectingPacket();
            mc.loadWorld((WorldClient) null);
        }
        GuiScreen back = new GuiMultiplayer(new GuiMainMenu());
        mc.displayGuiScreen(new GuiConnecting(back, mc, host, port));
    }

    public void closeScreen() {
        if (mc.currentScreen instanceof MiipScreen) mc.displayGuiScreen(((MiipScreen) mc.currentScreen).parent);
    }

    public void notify(String text) {
        if (mc.player != null) mc.ingameGUI.getChatGUI().printChatMessage(new TextComponentString(text));
    }

    public void runOnGameThread(Runnable r) {
        mc.addScheduledTask(r);
    }

    public String getClipboard() {
        return GuiScreen.getClipboardString();
    }

    public void setClipboard(String s) {
        GuiScreen.setClipboardString(s);
    }
}
