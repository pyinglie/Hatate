package club.nankai.mc.hatate.client;

import club.nankai.mc.hatate.HatateMod;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * FOV 缩放保持 (仍保留)
 */
@EventBusSubscriber(modid = HatateMod.MOD_ID, value = Dist.CLIENT)
public class FovClientHandler {

    @SubscribeEvent
    public static void onFovCompute(ViewportEvent.ComputeFov e) {
        if (!ClientCameraState.isViewfinder()) return;
        int z = ClientCameraState.getZoom();
        if (z <= 0) return;
        double base = e.getFOV();
        double factor = switch (z) {
            case 1 -> 0.75d;
            case 2 -> 0.50d;
            case 3 -> 0.30d;
            default -> 1.0d;
        };
        e.setFOV(base * factor);
    }
}