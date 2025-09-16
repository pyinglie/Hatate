package club.nankai.mc.hatate.network;

import club.nankai.mc.hatate.HatateMod;
import club.nankai.mc.hatate.network.packet.*;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Protocol version increment +1: add UpdatePostcardQuestionPacket.
 */
public class PacketHandler {

    private static final String PROTOCOL = "9"; // was 8

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(HatateMod.MOD_ID).versioned(PROTOCOL);

        // C -> S
        registrar.playToServer(ClientScreenshotAckPacket.TYPE, ClientScreenshotAckPacket.STREAM_CODEC, ClientScreenshotAckPacket::handle);
        registrar.playToServer(CameraShootPacket.TYPE, CameraShootPacket.STREAM_CODEC, CameraShootPacket::handle);

        // S -> C
        registrar.playToClient(SyncCameraStatePacket.TYPE, SyncCameraStatePacket.STREAM_CODEC, SyncCameraStatePacket::handle);
        registrar.playToClient(OpenPostcardPacket.TYPE, OpenPostcardPacket.STREAM_CODEC, OpenPostcardPacket::handle);
        registrar.playToClient(UpdatePostcardQuestionPacket.TYPE, UpdatePostcardQuestionPacket.STREAM_CODEC, UpdatePostcardQuestionPacket::handle);
    }
}