package club.nankai.mc.hatate.client.postcard;

import club.nankai.mc.hatate.HatateMod;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * World render stage listener.
 * <p>
 * In some NeoForge versions, RenderLevelStageEvent#getStage() may not return an enum (or enum metadata is stripped),
 * so calling name() directly can fail. Use String.valueOf(...) and string matching to avoid compile issues.
 * <p>
 * Trigger condition: stage name contains "AFTER_LEVEL" (basic post stage). If future versions use other late-stage names,
 * extend the isLate condition accordingly.
 */
@EventBusSubscriber(modid = HatateMod.MOD_ID, value = Dist.CLIENT)
public class PostcardCaptureStageListener {

    private static final boolean DEBUG = false;

    @SubscribeEvent
    public static void onStage(RenderLevelStageEvent e) {
        if (!PostcardService.internalNeedsStageCapture()) return;

        // Compatibility: don't assume exact type; stringify instead
        String stageName = String.valueOf(e.getStage());
        // Normalize
        String upper = stageName.toUpperCase(java.util.Locale.ROOT);

        boolean isLate =
                upper.contains("AFTER_LEVEL") ||      // commonly present
                        upper.contains("AFTER_TRANSLUCENT") ||// if present
                        upper.equals("END") ||                // some branches may use END / FINAL
                        upper.contains("FINAL");

        if (DEBUG) {
            HatateMod.getLogger().debug("[PostcardStage] stage=" + stageName + " late=" + isLate);
        }

        if (isLate) {
            PostcardService.internalOnFinalStage();
        }
    }
}