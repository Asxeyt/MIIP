package miip.mc;

import miip.core.Gfx;
import miip.core.Miip;
import miip.core.MiipUi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
//#if MC >= 260100
import net.minecraft.client.gui.GuiGraphicsExtractor;
//#elif MC >= 12000
import net.minecraft.client.gui.GuiGraphics;
//#elif MC >= 11600
import com.mojang.blaze3d.vertex.PoseStack;
//#endif
//#if MC >= 12109
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
//#endif

/** Girdi ve çizimi bütün sürümlerde ortak olan {@link MiipUi}'ye aktarır. */
public class MiipScreen extends Screen implements Gfx {
    private static final int ENTER = 257, BACKSPACE = 259, KP_ENTER = 335;

    final Screen parent;
    private final MiipUi ui = new MiipUi(Miip.get());

    public MiipScreen(Screen parent) {
        super(Compat.text("MIIP"));
        this.parent = parent;
    }

    // ---------------------------------------------------------------- çizim

    //#if MC >= 260100
    private GuiGraphicsExtractor g;

    //#if MC >= 260400
    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        g = graphics;
        ui.render(this, width, height, graphics.mouseX(), graphics.mouseY());
    }
    //#else
    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mx, int my, float partial) {
        g = graphics;
        ui.render(this, width, height, mx, my);
    }
    //#endif

    @Override
    public void rect(int x1, int y1, int x2, int y2, int argb) {
        g.fill(x1, y1, x2, y2, argb);
    }

    @Override
    public void text(String s, int x, int y, int argb) {
        g.text(font, s, x, y, argb);
    }
    //#elif MC >= 12000
    private GuiGraphics g;

    @Override
    public void render(GuiGraphics graphics, int mx, int my, float partial) {
        g = graphics;
        ui.render(this, width, height, mx, my);
    }

    @Override
    public void rect(int x1, int y1, int x2, int y2, int argb) {
        g.fill(x1, y1, x2, y2, argb);
    }

    @Override
    public void text(String s, int x, int y, int argb) {
        g.drawString(font, s, x, y, argb);
    }
    //#elif MC >= 11600
    private PoseStack g;

    @Override
    public void render(PoseStack pose, int mx, int my, float partial) {
        g = pose;
        renderBackground(pose);
        ui.render(this, width, height, mx, my);
    }

    @Override
    public void rect(int x1, int y1, int x2, int y2, int argb) {
        fill(g, x1, y1, x2, y2, argb);
    }

    @Override
    public void text(String s, int x, int y, int argb) {
        font.drawShadow(g, s, x, y, argb);
    }
    //#else
    @Override
    public void render(int mx, int my, float partial) {
        renderBackground();
        ui.render(this, width, height, mx, my);
    }

    @Override
    public void rect(int x1, int y1, int x2, int y2, int argb) {
        fill(x1, y1, x2, y2, argb);
    }

    @Override
    public void text(String s, int x, int y, int argb) {
        font.drawShadow(s, x, y, argb);
    }
    //#endif

    @Override
    public int textWidth(String s) {
        return font.width(s);
    }

    // ---------------------------------------------------------------- girdi

    @Override
    public void onClose() {
        Compat.setScreen(Minecraft.getInstance(), parent);
    }

    private boolean handleKey(int key, boolean paste) {
        if (key == ENTER || key == KP_ENTER) ui.key(MiipUi.Key.ENTER);
        else if (key == BACKSPACE) ui.key(MiipUi.Key.BACKSPACE);
        else if (paste) ui.key(MiipUi.Key.PASTE);
        else return false;
        return true;
    }

    //#if MC >= 12109
    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
        return e.button() == 0 && ui.click((int) e.x(), (int) e.y());
    }

    @Override
    public boolean charTyped(CharacterEvent e) {
        for (char c : Character.toChars(e.codepoint())) ui.type(c);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        return handleKey(e.key(), e.isPaste()) || super.keyPressed(e);
    }
    //#else
    @Override
    public boolean mouseClicked(double x, double y, int button) {
        return button == 0 && ui.click((int) x, (int) y);
    }

    @Override
    public boolean charTyped(char c, int modifiers) {
        ui.type(c);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        return handleKey(key, isPaste(key)) || super.keyPressed(key, scan, modifiers);
    }
    //#endif

    //#if MC >= 12002
    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        ui.scroll((int) x, dy);
        return true;
    }
    //#else
    @Override
    public boolean mouseScrolled(double x, double y, double amount) {
        ui.scroll((int) x, amount);
        return true;
    }
    //#endif
}
