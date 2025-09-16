package club.nankai.mc.hatate.event;

import club.nankai.mc.hatate.HatateMod;
import club.nankai.mc.hatate.registry.ModItems;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Use Geta (hatate:geta) to set region pos1/pos2 by left/right-clicking blocks
 * The selection anchors use the actual clicked block coordinates (inclusive)
 */
public class RegionSelectEvents {

    private boolean isSelector(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.is(ModItems.GETA.get());
    }

    private boolean hasPermission(ServerPlayer p) {
        return p.hasPermissions(2);
    }

    @SubscribeEvent
    public void onLeftClick(PlayerInteractEvent.LeftClickBlock e) {
        if (e.getLevel().isClientSide) return;
        if (!(e.getEntity() instanceof ServerPlayer sp)) return;
        if (!isSelector(sp.getMainHandItem())) return;
        if (!hasPermission(sp)) return;
        HatateMod.get().getRegionManager().setPos(sp, true, e.getPos());
        sp.sendSystemMessage(Component.literal("§a[木屐] 已设置 pos1 (" + e.getPos().toShortString() + ")"));
        e.setCanceled(true);
    }

    @SubscribeEvent
    public void onRightClick(PlayerInteractEvent.RightClickBlock e) {
        if (e.getLevel().isClientSide) return;
        if (!(e.getEntity() instanceof ServerPlayer sp)) return;
        if (!isSelector(sp.getMainHandItem())) return;
        if (!hasPermission(sp)) return;
        HatateMod.get().getRegionManager().setPos(sp, false, e.getPos());
        sp.sendSystemMessage(Component.literal("§a[木屐] 已设置 pos2 (" + e.getPos().toShortString() + ")"));
        e.setCanceled(true);
    }
}