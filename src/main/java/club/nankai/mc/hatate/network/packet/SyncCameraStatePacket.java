package club.nankai.mc.hatate.network.packet;

import club.nankai.mc.hatate.HatateMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Synchronize camera state: whether viewfinder is active & zoom level
 */
public record SyncCameraStatePacket(boolean viewfinder, int zoom) implements CustomPacketPayload {

    public static final Type<SyncCameraStatePacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HatateMod.MOD_ID, "sync_camera_state"));

    public static final StreamCodec<FriendlyByteBuf, SyncCameraStatePacket> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.BOOL, SyncCameraStatePacket::viewfinder,
                    ByteBufCodecs.VAR_INT, SyncCameraStatePacket::zoom,
                    SyncCameraStatePacket::new
            );

    public static void handle(SyncCameraStatePacket packet, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (FMLLoader.getDist() == Dist.CLIENT) {
                try {
                    Class<?> clazz = Class.forName("club.nankai.mc.hatate.client.ClientCameraState");
                    clazz.getMethod("applyState", boolean.class, int.class)
                            .invoke(null, packet.viewfinder, packet.zoom);
                } catch (Exception ex) {
                    HatateMod.getLogger().warn("Apply camera state failed: " + ex.getMessage());
                }
            }
        });
    }

    public static void send(net.minecraft.server.level.ServerPlayer player, boolean viewfinder, int zoom) {
        player.connection.send(new SyncCameraStatePacket(viewfinder, zoom));
    }

    @Override
    public Type<SyncCameraStatePacket> type() {
        return TYPE;
    }
}