package club.nankai.mc.hatate.network.packet;

import club.nankai.mc.hatate.HatateMod;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server -> Client: update the right-side text (question) of an open postcard.
 * Used to resend the generated description when the screenshot is taken first and the description is generated later.
 */
public record UpdatePostcardQuestionPacket(long shotId, String newQuestion) implements CustomPacketPayload {

    public static final Type<UpdatePostcardQuestionPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(HatateMod.MOD_ID, "update_postcard_question"));

    public static final StreamCodec<FriendlyByteBuf, UpdatePostcardQuestionPacket> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_LONG, UpdatePostcardQuestionPacket::shotId,
                    ByteBufCodecs.STRING_UTF8, UpdatePostcardQuestionPacket::newQuestion,
                    UpdatePostcardQuestionPacket::new
            );

    public static void handle(UpdatePostcardQuestionPacket packet, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (FMLLoader.getDist() != Dist.CLIENT) return;
            var mc = Minecraft.getInstance();
            if (mc == null || mc.screen == null) return;
            try {
                Class<?> sc = Class.forName("club.nankai.mc.hatate.client.screen.PostcardScreen");
                if (sc.isInstance(mc.screen)) {
                    var mShot = sc.getDeclaredMethod("getShotId");
                    long cur = (long) mShot.invoke(mc.screen);
                    if (cur == packet.shotId()) {
                        var mUpd = sc.getDeclaredMethod("updateQuestion", String.class);
                        mUpd.invoke(mc.screen, packet.newQuestion());
                    }
                }
            } catch (Exception ex) {
                HatateMod.getLogger().warn("Update postcard question failed: " + ex.getMessage());
            }
        });
    }

    public static void send(net.minecraft.server.level.ServerPlayer player, long shotId, String question) {
        player.connection.send(new UpdatePostcardQuestionPacket(shotId, question));
    }

    @Override
    public Type<UpdatePostcardQuestionPacket> type() {
        return TYPE;
    }
}