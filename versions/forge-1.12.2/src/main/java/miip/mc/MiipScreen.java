package miip.mc;

import java.io.IOException;
import miip.core.Gfx;
import miip.core.Miip;
import miip.core.MiipUi;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

public class MiipScreen extends GuiScreen implements Gfx {
    final GuiScreen parent;
    private final MiipUi ui = new MiipUi(Miip.get());

    MiipScreen(GuiScreen parent) {
        this.parent = parent;
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
    }

    @Override
    public void drawScreen(int mx, int my, float partial) {
        drawDefaultBackground();
        ui.render(this, width, height, mx, my);
    }

    @Override
    protected void mouseClicked(int x, int y, int button) {
        if (button == 0) ui.click(x, y);
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int d = Mouse.getEventDWheel();
        if (d != 0) ui.scroll(Mouse.getEventX() * width / mc.displayWidth, d);
    }

    @Override
    protected void keyTyped(char c, int key) {
        if (key == Keyboard.KEY_ESCAPE) mc.displayGuiScreen(parent);
        else if (key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER) ui.key(MiipUi.Key.ENTER);
        else if (key == Keyboard.KEY_BACK) ui.key(MiipUi.Key.BACKSPACE);
        else if (isKeyComboCtrlV(key)) ui.key(MiipUi.Key.PASTE);
        else ui.type(c);
    }

    @Override
    public void rect(int x1, int y1, int x2, int y2, int argb) {
        drawRect(x1, y1, x2, y2, argb);
    }

    @Override
    public void text(String s, int x, int y, int argb) {
        fontRenderer.drawStringWithShadow(s, x, y, argb);
    }

    @Override
    public int textWidth(String s) {
        return fontRenderer.getStringWidth(s);
    }
}
