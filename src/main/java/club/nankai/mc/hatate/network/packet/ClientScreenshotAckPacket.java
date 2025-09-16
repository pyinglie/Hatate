package club.nankai.mc.hatate.network.packet;

import club.nankai.mc.hatate.HatateMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Sent from client to server when the client screenshot is complete; optionally triggers zoom reset.
 */
public record ClientScreenshotAckPacket() implements CustomPacketPayload {

    public static final Type<ClientScreenshotAckPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HatateMod.MOD_ID, "client_screenshot_ack"));

    public static final StreamCodec<FriendlyByteBuf, ClientScreenshotAckPacket> STREAM_CODEC =
            StreamCodec.unit(new ClientScreenshotAckPacket());

    public static void handle(ClientScreenshotAckPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof net.minecraft.server.level.ServerPlayer sp) {
                HatateMod.get().getCameraManager().onClientAck(sp);
            }
        });
    }

    @Override
    public Type<ClientScreenshotAckPacket> type() {
        return TYPE;
    }
}