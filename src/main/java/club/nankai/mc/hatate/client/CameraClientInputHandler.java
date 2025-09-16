package club.nankai.mc.hatate.client;

import club.nankai.mc.hatate.HatateMod;
import club.nankai.mc.hatate.item.CameraItem;
import club.nankai.mc.hatate.network.packet.CameraShootPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;

@EventBusSubscriber(modid = HatateMod.MOD_ID, value = Dist.CLIENT)
public class CameraClientInputHandler {

    @SubscribeEvent
    public static void onAttackKey(InputEvent.InteractionKeyMappingTriggered e) {
        if (!e.isAttack()) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;
        if (!(player.getMainHandItem().getItem() instanceof CameraItem)) return;
        if (!ClientCameraState.isViewfinder()) return;

        if (mc.getConnection() != null) {
            mc.getConnection().send(new CameraShootPacket());
        }
        e.setCanceled(true);
    }
}