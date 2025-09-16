package club.nankai.mc.hatate.network.packet;

import club.nankai.mc.hatate.HatateMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client request to take a photo (when left-clicking air / interacting without a hit).
 * Empty-payload packet; use a custom StreamCodec.of to avoid type-erasure issues
 * that can be triggered by unit() in some environments.
 */
public record CameraShootPacket() implements CustomPacketPayload {

    public static final Type<CameraShootPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HatateMod.MOD_ID, "camera_shoot"));

    public static final StreamCodec<FriendlyByteBuf, CameraShootPacket> STREAM_CODEC =
            StreamCodec.of((buf, pkt) -> {
            }, buf -> new CameraShootPacket());

    public static void handle(CameraShootPacket packet, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp) {
                HatateMod.get().getCameraManager().handleLeftClick(sp);
            }
        });
    }

    @Override
    public Type<CameraShootPacket> type() {
        return TYPE;
    }
}