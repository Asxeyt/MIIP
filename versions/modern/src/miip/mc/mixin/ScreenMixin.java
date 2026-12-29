//#if FABRIC
package miip.mc.mixin;

import miip.mc.MiipButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
public abstract class ScreenMixin {
    //#if MC >= 11700
    @Shadow
    protected abstract <T extends net.minecraft.client.gui.components.events.GuiEventListener
            //#if MC >= 11903
            & net.minecraft.client.gui.components.Renderable
            //#else
            & net.minecraft.client.gui.components.Widget
            //#endif
            & net.minecraft.client.gui.narration.NarratableEntry> T addRenderableWidget(T widget);
    //#else
    @Shadow
    protected abstract <T extends AbstractWidget> T addButton(T widget);
    //#endif

    //#if MC >= 12111
    @Inject(method = {"init(II)V", "rebuildWidgets()V"},
    //#elif MC >= 11904 || MC == 11900
    @Inject(method = {"init(Lnet/minecraft/client/Minecraft;II)V", "rebuildWidgets()V"},
    //#elif MC >= 11901
    @Inject(method = "rebuildWidgets()V",
    //#else
    @Inject(method = "init(Lnet/minecraft/client/Minecraft;II)V",
    //#endif
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;init()V", shift = At.Shift.AFTER))
    private void miip$addButton(CallbackInfo ci) {
        Screen self = (Screen) (Object) this;
        if (!MiipButton.wantedOn(self)) return;
        //#if MC >= 11700
        addRenderableWidget(MiipButton.create(self));
        //#else
        addButton(MiipButton.create(self));
        //#endif
    }
}
//#endif
