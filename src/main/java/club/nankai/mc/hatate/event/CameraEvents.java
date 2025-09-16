package club.nankai.mc.hatate.event;

import club.nankai.mc.hatate.HatateMod;
import club.nankai.mc.hatate.item.CameraItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Preserve left-click support for blocks/entities; air interactions are handled via CameraShootPacket.
 */
public class CameraEvents {

    @SubscribeEvent
    public void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock e) {
        ItemStack stack = e.getEntity().getMainHandItem();
        if (stack.getItem() instanceof CameraItem && !e.getLevel().isClientSide && e.getEntity() instanceof ServerPlayer sp) {
            HatateMod.get().getCameraManager().handleLeftClick(sp);
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onAttackEntity(AttackEntityEvent e) {
        ItemStack stack = e.getEntity().getMainHandItem();
        if (stack.getItem() instanceof CameraItem && !e.getEntity().level().isClientSide && e.getEntity() instanceof ServerPlayer sp) {
            HatateMod.get().getCameraManager().handleLeftClick(sp);
        }
    }
}