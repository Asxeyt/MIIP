package miip.mc;

import java.io.File;
import miip.core.AutoTest;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;

public class DevDriver implements AutoTest.Driver {
    public DevDriver() { AutoTest.start(this); }

    private static Minecraft mc() { return Minecraft.getInstance(); }

    private static boolean loading() {
        //#if MC >= 260200
        return mc().gui == null || mc().gui.overlay() != null;
        //#elif MC >= 11500
        return mc().getOverlay() != null;
        //#else
        return mc().overlay != null;
        //#endif
    }

    public boolean onTitleScreen() {
        if (mc() == null || mc().options == null || loading()) return false;
        mc().options.pauseOnLostFocus = false;
        Screen s = Compat.screen(mc());
        // Ana menüden önce gelen bilgilendirme ekranlarını geç
        if (s != null && !(s instanceof TitleScreen)) mc().execute(() -> Compat.setScreen(mc(), new TitleScreen()));
        return s instanceof TitleScreen;
    }

    public boolean hasButton() {
        for (Object o : Compat.screen(mc()).children()) {
            if (!(o instanceof net.minecraft.client.gui.components.Button)) continue;
            //#if MC >= 11600
            String label = ((net.minecraft.client.gui.components.Button) o).getMessage().getString();
            //#else
            String label = ((net.minecraft.client.gui.components.Button) o).getMessage();
            //#endif
            if (label.startsWith("MIIP")) return true;
        }
        return false;
    }

    public void createWorld() { DevWorld.create(mc(), "miip-test-" + System.currentTimeMillis()); }
    public boolean inRemoteWorld() { return mc().level != null && mc().getSingleplayerServer() == null; }
    public int players() { return mc().player == null ? 0 : mc().player.connection.getOnlinePlayers().size(); }
    public void openMiip() { Compat.setScreen(mc(), new MiipScreen(Compat.screen(mc()))); }

    public void screenshot(String n) {
        File dir = new File(System.getProperty("miip.autotest.dir"));
        //#if MC >= 260200
        Screenshot.grab(dir, n, mc().gameRenderer.mainRenderTarget(), 1, c -> { });
        //#elif MC >= 12106
        Screenshot.grab(dir, n, mc().getMainRenderTarget(), 1, c -> { });
        //#elif MC >= 11701
        Screenshot.grab(dir, n, mc().getMainRenderTarget(), c -> { });
        //#elif MC >= 11500
        Screenshot.grab(dir, n, mc().getWindow().getWidth(), mc().getWindow().getHeight(), mc().getMainRenderTarget(), c -> { });
        //#else
        Screenshot.grab(dir, n, mc().window.getWidth(), mc().window.getHeight(), mc().getMainRenderTarget(), c -> { });
        //#endif
    }

    public void quit() { mc().stop(); }
}
