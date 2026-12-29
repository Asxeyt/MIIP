package miip.mc;

import miip.core.Miip;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

@Mod(modid = "miip", name = "MIIP", clientSideOnly = true, acceptableRemoteVersions = "*", acceptedMinecraftVersions = "[1.12.2]")
public class MiipMod {
    private static final int BUTTON_ID = 0x4D494950;

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent e) {
        Miip.init(new GameImpl());
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void onInit(GuiScreenEvent.InitGuiEvent.Post e) {
        if (e.getGui() instanceof GuiMainMenu || e.getGui() instanceof GuiIngameMenu || e.getGui() instanceof GuiMultiplayer) {
            e.getButtonList().add(new GuiButton(BUTTON_ID, e.getGui().width - 64, 4, 60, 20, Miip.get().buttonLabel()));
        }
    }

    @SubscribeEvent
    public void onClick(GuiScreenEvent.ActionPerformedEvent.Pre e) {
        if (e.getButton().id == BUTTON_ID) {
            e.setCanceled(true);
            Minecraft.getMinecraft().displayGuiScreen(new MiipScreen(e.getGui()));
        }
    }
}
