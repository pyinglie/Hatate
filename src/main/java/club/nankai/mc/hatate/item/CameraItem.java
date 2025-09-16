package club.nankai.mc.hatate.item;

import club.nankai.mc.hatate.HatateMod;
import club.nankai.mc.hatate.camera.CameraManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Camera item:
 * - Right-click: enter viewfinder / zoom / exit
 * - Left-click (handled via events) is used for shooting
 */
public class CameraItem extends Item {

    public CameraItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            CameraManager cm = HatateMod.get().getCameraManager();
            cm.handleRightClick(sp);
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }
}