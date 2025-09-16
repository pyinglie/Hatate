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
 * Server -> Client: request to generate and display a postcard
 * Reflection target changed to PostcardService.requestOpen
 */
public record OpenPostcardPacket(long shotId, String region, double distance, String question)
        implements CustomPacketPayload {

    public static final Type<OpenPostcardPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HatateMod.MOD_ID, "open_postcard"));

    public static final StreamCodec<FriendlyByteBuf, OpenPostcardPacket> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_LONG, OpenPostcardPacket::shotId,
                    ByteBufCodecs.STRING_UTF8, OpenPostcardPacket::region,
                    ByteBufCodecs.DOUBLE, OpenPostcardPacket::distance,
                    ByteBufCodecs.STRING_UTF8, OpenPostcardPacket::question,
                    OpenPostcardPacket::new
            );

    public static void handle(OpenPostcardPacket packet, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (FMLLoader.getDist() == Dist.CLIENT) {
                try {
                    Class<?> clazz = Class.forName("club.nankai.mc.hatate.client.postcard.PostcardService");
                    clazz.getMethod("requestOpen", long.class, String.class, double.class, String.class)
                            .invoke(null, packet.shotId, packet.region, packet.distance, packet.question);
                } catch (Exception ex) {
                    HatateMod.getLogger().warn("Schedule postcard failed: " + ex.getMessage());
                }
            }
        });
    }

    public static void send(net.minecraft.server.level.ServerPlayer player,
                            long shotId, String region, double distance, String question) {
        player.connection.send(new OpenPostcardPacket(shotId, region, distance, question));
    }

    @Override
    public Type<OpenPostcardPacket> type() {
        return TYPE;
    }
}