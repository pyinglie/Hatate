package club.nankai.mc.hatate.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**
 * 客户端专用的网络包处理器
 */
@OnlyIn(Dist.CLIENT)
public class ClientPacketHandler {

    /**
     * 处理缩放同步包的客户端逻辑
     */
    public static void handleSyncZoom(int level) {
        ClientZoomState.setZoom(level);
    }
}