package miip.mc;

import miip.core.Miip;
//#if FABRIC
import net.fabricmc.api.ClientModInitializer;
//#elif FORGE
//#if MC >= 11800
import net.minecraftforge.client.event.ScreenEvent;
//#else
import net.minecraftforge.client.event.GuiScreenEvent;
//#endif
//#if MC < 12106
import net.minecraftforge.common.MinecraftForge;
//#endif
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;
//#else
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
//#endif

//#if FABRIC
public class MiipMod implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Client.init();
    }
//#else
@Mod("miip")
public class MiipMod {
    public MiipMod() {
        //#if NEOFORGE && MC >= 12109
        if (FMLEnvironment.getDist() == Dist.CLIENT) Client.init();
        //#else
        if (FMLEnvironment.dist == Dist.CLIENT) Client.init();
        //#endif
    }
//#endif

    /** Ayrı sınıf: sunucuda istemci sınıfları hiç yüklenmez. */
    private static final class Client {
        static void init() {
            Miip.init(new GameImpl());
            //#if NEOFORGE
            NeoForge.EVENT_BUS.addListener((ScreenEvent.Init.Post e) -> {
                if (MiipButton.wantedOn(e.getScreen())) e.addListener(MiipButton.create(e.getScreen()));
            });
            //#elif FORGE && MC >= 12106
            ScreenEvent.Init.Post.BUS.addListener(e -> {
                if (MiipButton.wantedOn(e.getScreen())) e.addListener(MiipButton.create(e.getScreen()));
            });
            //#elif FORGE && MC >= 11900
            MinecraftForge.EVENT_BUS.addListener((ScreenEvent.Init.Post e) -> {
                if (MiipButton.wantedOn(e.getScreen())) e.addListener(MiipButton.create(e.getScreen()));
            });
            //#elif FORGE && MC >= 11800
            MinecraftForge.EVENT_BUS.addListener((ScreenEvent.InitScreenEvent.Post e) -> {
                if (MiipButton.wantedOn(e.getScreen())) e.addListener(MiipButton.create(e.getScreen()));
            });
            //#elif FORGE
            MinecraftForge.EVENT_BUS.addListener((GuiScreenEvent.InitGuiEvent.Post e) -> {
                if (MiipButton.wantedOn(e.getGui())) e.addWidget(MiipButton.create(e.getGui()));
            });
            //#endif
            if (System.getProperty("miip.autotest") != null) {
                // Yalnızca geliştirme; yayınlanan jar'da bu sınıf yoktur.
                try {
                    Class.forName("miip.mc.DevDriver").getDeclaredConstructor().newInstance();
                } catch (ReflectiveOperationException ignored) {
                }
            }
        }
    }
}
