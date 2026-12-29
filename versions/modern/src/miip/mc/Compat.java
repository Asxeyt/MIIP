package miip.mc;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
//#if MC >= 260200
import net.minecraft.server.MinecraftServer;
//#endif
//#if MC < 11900
import net.minecraft.network.chat.TextComponent;
//#endif
//#if MC >= 11700
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
//#endif

/** Minecraft sürümleri arasında imzası değişen küçük çağrılar. */
final class Compat {
    private Compat() {}

    static Component text(String s) {
        //#if MC >= 11900
        return Component.literal(s);
        //#else
        return new TextComponent(s);
        //#endif
    }

    static Screen screen(Minecraft mc) {
        //#if MC >= 260200
        return mc.gui.screen();
        //#else
        return mc.screen;
        //#endif
    }

    static void setScreen(Minecraft mc, Screen s) {
        //#if MC >= 260200
        mc.gui.setScreen(s);
        //#else
        mc.setScreen(s);
        //#endif
    }

    static void chatLine(Minecraft mc, String s) {
        //#if MC >= 260200
        mc.gui.hud.getChat().addClientSystemMessage(text(s));
        //#elif MC >= 260100
        mc.gui.getChat().addClientSystemMessage(text(s));
        //#else
        mc.gui.getChat().addMessage(text(s));
        //#endif
    }

    static boolean publish(IntegratedServer s, boolean cheats, int port) {
        //#if MC >= 260300
        return s.publishServer(MinecraftServer.MultiplayerScope.LAN, cheats, port);
        //#elif MC >= 260200
        return s.publishServer(MinecraftServer.MultiplayerScope.LAN, s.getDefaultGameType(), cheats, port);
        //#else
        return s.publishServer(s.getDefaultGameType(), cheats, port);
        //#endif
    }

    static void connect(Minecraft mc, String host, int port) {
        if (mc.level != null) {
            //#if MC >= 12106
            mc.level.disconnect(text(""));
            mc.disconnectWithProgressScreen();
            //#elif MC >= 12002
            mc.level.disconnect();
            mc.disconnect();
            //#else
            mc.level.disconnect();
            mc.clearLevel();
            //#endif
        }
        JoinMultiplayerScreen back = new JoinMultiplayerScreen(new TitleScreen());
        //#if MC >= 11700
        ServerAddress address = ServerAddress.parseString(host + ":" + port);
        //#if MC >= 12002
        ServerData data = new ServerData("MIIP", host + ":" + port, ServerData.Type.OTHER);
        //#else
        ServerData data = new ServerData("MIIP", host + ":" + port, false);
        //#endif
        //#if MC >= 12005
        ConnectScreen.startConnecting(back, mc, address, data, false, null);
        //#elif MC >= 12000
        ConnectScreen.startConnecting(back, mc, address, data, false);
        //#else
        ConnectScreen.startConnecting(back, mc, address, data);
        //#endif
        //#else
        mc.setScreen(new ConnectScreen(back, mc, host, port));
        //#endif
    }
}
