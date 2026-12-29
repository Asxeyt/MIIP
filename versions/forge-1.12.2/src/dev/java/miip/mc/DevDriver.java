package miip.mc;

import java.io.File;
import miip.core.AutoTest;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLLoadCompleteEvent;

@Mod(modid = "miip_autotest", clientSideOnly = true, acceptableRemoteVersions = "*", dependencies = "after:miip")
public class DevDriver implements AutoTest.Driver {
    private final Minecraft mc = Minecraft.getMinecraft();

    @Mod.EventHandler
    public void done(FMLLoadCompleteEvent e) {
        mc.gameSettings.pauseOnLostFocus = false;
        AutoTest.start(this);
    }

    public boolean onTitleScreen() { return mc.currentScreen instanceof GuiMainMenu; }

    public boolean hasButton() {
        net.minecraft.client.gui.GuiScreen s = mc.currentScreen;
        java.util.List<net.minecraft.client.gui.GuiButton> l = net.minecraftforge.fml.relauncher.ReflectionHelper.getPrivateValue(
                net.minecraft.client.gui.GuiScreen.class, s, "buttonList", "field_146292_n");
        for (net.minecraft.client.gui.GuiButton b : l) if (b.displayString.startsWith("MIIP")) return true;
        return false;
    }

    public void createWorld() {
        mc.launchIntegratedServer("miip-test-" + System.currentTimeMillis(), "MIIP Test",
                new WorldSettings(1L, GameType.SURVIVAL, true, false, WorldType.DEFAULT));
    }

    public boolean inRemoteWorld() { return mc.world != null && !mc.isIntegratedServerRunning(); }
    public int players() { return mc.player == null ? 0 : mc.player.connection.getPlayerInfoMap().size(); }
    public void openMiip() { mc.displayGuiScreen(new MiipScreen(mc.currentScreen)); }
    public void screenshot(String n) { ScreenShotHelper.saveScreenshot(new File(System.getProperty("miip.autotest.dir")), n, mc.displayWidth, mc.displayHeight, mc.getFramebuffer()); }
    public void quit() { mc.shutdown(); }
}
