package miip.mc;

import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.util.List;
import io.netty.channel.ChannelFuture;
import net.minecraft.network.NetworkSystem;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraftforge.fml.relauncher.ReflectionHelper;

/** 1.12.2 LAN portunu saklamaz; dinlenen soketten okunur. */
final class LanPort {
    private LanPort() {}

    static int find(IntegratedServer s) {
        List<ChannelFuture> endpoints =
                ReflectionHelper.getPrivateValue(NetworkSystem.class, s.getNetworkSystem(), "endpoints", "field_151274_e");
        synchronized (endpoints) {
            for (ChannelFuture f : endpoints) {
                SocketAddress a = f.channel().localAddress();
                if (a instanceof InetSocketAddress) return ((InetSocketAddress) a).getPort();
            }
        }
        return 0;
    }
}
