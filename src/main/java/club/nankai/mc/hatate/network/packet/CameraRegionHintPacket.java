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
 * HUD region hint
 */
public record CameraRegionHintPacket(String regionName) implements CustomPacketPayload {

    public static final Type<CameraRegionHintPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HatateMod.MOD_ID, "camera_region_hint"));

    public static final StreamCodec<FriendlyByteBuf, CameraRegionHintPacket> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.STRING_UTF8, CameraRegionHintPacket::regionName,
                    CameraRegionHintPacket::new
            );

    public static void handle(CameraRegionHintPacket packet, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (FMLLoader.getDist() == Dist.CLIENT) {
                try {
                    Class<?> clazz = Class.forName("club.nankai.mc.hatate.client.ClientCameraState");
                    clazz.getMethod("setRegionHint", String.class).invoke(null, packet.regionName);
                } catch (Exception ex) {
                    HatateMod.getLogger().warn("Apply region hint failed: " + ex.getMessage());
                }
            }
        });
    }

    public static void send(net.minecraft.server.level.ServerPlayer player, String name) {
        player.connection.send(new CameraRegionHintPacket(name));
    }

    @Override
    public Type<CameraRegionHintPacket> type() {
        return TYPE;
    }
}