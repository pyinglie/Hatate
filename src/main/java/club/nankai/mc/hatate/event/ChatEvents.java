package club.nankai.mc.hatate.event;

import club.nankai.mc.hatate.HatateMod;
import club.nankai.mc.hatate.config.HatateServerConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.ServerChatEvent;

/**
 * Chat rules (updated):
 * - Private mode (publicmode = false):
 * * Player messages are not broadcast
 * * Every message is forwarded to the AI (no keyword required)
 * - Public mode (publicmode = true):
 * * Normal broadcast
 * * Messages are forwarded to the AI only when they contain the trigger keyword (default "Nanji")
 */
public class ChatEvents {

    private final HatateMod mod;

    public ChatEvents(HatateMod mod) {
        this.mod = mod;
    }

    @SubscribeEvent
    public void onChat(ServerChatEvent e) {
        ServerPlayer player = e.getPlayer();
        String msg = e.getMessage().getString();
        boolean publicMode = mod.getPlayerModeManager().isPublic(player.getUUID());
        String keyword = HatateServerConfig.CHAT_TRIGGER_KEYWORD.get();

        if (publicMode) {
            // Public mode: broadcast; only messages containing the trigger keyword will invoke the AI
            if (msg.contains(keyword)) {
                mod.getAiManager().requestChat(player, msg, true);
            }
            return;
        }

        // Private mode: cancel broadcast & forward every message to the AI
        e.setCanceled(true);
        player.sendSystemMessage(Component.literal("§7[私密] " + player.getName().getString() + ": " + msg));
        mod.getAiManager().requestChat(player, msg, false);
    }
}