package club.nankai.mc.hatate.ai;

import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Unified AI client (Response-oriented).
 */
public interface AIClient {

    /**
     * Send chat completion request asynchronously.
     */
    CompletableFuture<ChatResponse> sendChat(List<ChatMessage> messages);

    /**
     * Connection / config sanity test.
     */
    CompletableFuture<Boolean> test();

    /**
     * Provider id string (openai / coze / custom).
     */
    String provider();

    /**
     * Quick local config validity.
     */
    boolean isConfigured();

    /**
     * Release resources.
     */
    void shutdown();

    /**
     * Optional per-player hook.
     */
    default void beforePlayerRequest(ServerPlayer player) {
    }
}