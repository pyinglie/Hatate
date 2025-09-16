package club.nankai.mc.hatate.event;

import club.nankai.mc.hatate.HatateMod;
import club.nankai.mc.hatate.item.CameraItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * - Region enter detection
 * - Camera view HUD synchronization & exit reset
 */
public class PlayerTickEvents {

    private final HatateMod mod;

    public PlayerTickEvents(HatateMod mod) {
        this.mod = mod;
    }

    @SubscribeEvent
    public void onPlayerTick(PlayerTickEvent.Post e) {
        if (e.getEntity().level().isClientSide) return;
        if (!(e.getEntity() instanceof ServerPlayer sp)) return;

        // Region enter logic
        mod.getRegionManager().handlePlayerTick(sp);

        // Camera logic: holding camera or not
        boolean holdingCamera = isHoldingCamera(sp);
        var cm = mod.getCameraManager();
        if (holdingCamera) {
            cm.tickHoldingCamera(sp);
        } else {
            if (cm.isInViewfinder(sp.getUUID()) || cm.getZoom(sp.getUUID()) != 0) {
                cm.reset(sp);
            }
        }
    }

    private boolean isHoldingCamera(ServerPlayer sp) {
        ItemStack main = sp.getMainHandItem();
        return main.getItem() instanceof CameraItem;
    }
}