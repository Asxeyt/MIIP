package miip.mc;

import miip.core.Miip;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;

/** Ana menü, duraklatma ve çok oyunculu ekranlarının sağ üstündeki MIIP düğmesi. */
public final class MiipButton {
    private MiipButton() {}

    public static boolean wantedOn(Screen s) {
        return Miip.get() != null && (s instanceof TitleScreen || s instanceof PauseScreen || s instanceof JoinMultiplayerScreen);
    }

    public static Button create(Screen s) {
        int x = s.width - 64;
        String label = Miip.get().buttonLabel();
        Button.OnPress open = b -> Compat.setScreen(Minecraft.getInstance(), new MiipScreen(s));
        //#if MC >= 11903
        return Button.builder(Compat.text(label), open).bounds(x, 4, 60, 20).build();
        //#elif MC >= 11600
        return new Button(x, 4, 60, 20, Compat.text(label), open);
        //#else
        return new Button(x, 4, 60, 20, label, open);
        //#endif
    }
}
