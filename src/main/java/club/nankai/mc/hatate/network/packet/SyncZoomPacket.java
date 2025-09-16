// Retain legacy class but mark as deprecated; no longer in use.
package club.nankai.mc.hatate.network.packet;

import club.nankai.mc.hatate.HatateMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * @deprecated Use SyncCameraStatePacket
 */
@Deprecated
public record SyncZoomPacket(int level) implements CustomPacketPayload {

    public static final Type<SyncZoomPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HatateMod.MOD_ID, "sync_zoom_legacy"));

    public static final StreamCodec<FriendlyByteBuf, SyncZoomPacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SyncZoomPacket::level,
            SyncZoomPacket::new
    );

    public static void handle(SyncZoomPacket packet, net.neoforged.neoforge.network.handling.IPayloadContext context) {
        // Compatibility: forward to the new system
        context.enqueueWork(() -> {
            try {
                Class<?> clazz = Class.forName("club.nankai.mc.hatate.client.ClientCameraState");
                clazz.getMethod("applyState", boolean.class, int.class).invoke(null, true, packet.level);
            } catch (Exception ignored) {
            }
        });
    }

    @Override
    public Type<SyncZoomPacket> type() {
        return TYPE;
    }
}