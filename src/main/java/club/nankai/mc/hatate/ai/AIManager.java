package club.nankai.mc.hatate.ai;

import club.nankai.mc.hatate.HatateMod;
import club.nankai.mc.hatate.config.HatateServerConfig;
import club.nankai.mc.hatate.data.Region;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Updated to work with ChatResponse-returning AIClient.
 * Postcard "region description" now uses a separate one-off AI conversation (does not pollute the player's persistent context).
 */
public class AIManager {

    private final HatateMod mod;
    private final Map<UUID, Deque<Long>> perPlayer = new ConcurrentHashMap<>();
    private final Deque<Long> global = new ArrayDeque<>();
    private AIClient client;
    private volatile int inFlight = 0;

    public AIManager(HatateMod mod) {
        this.mod = mod;
    }

    public void reloadClient() {
        if (client != null) client.shutdown();
        String provider = HatateServerConfig.AI_PROVIDER.get().toLowerCase(Locale.ROOT);
        AISecrets secrets = mod.getAiSecrets();
        switch (provider) {
            case "coze" -> client = new CozeClient(secrets);
            case "openai", "generic", "openai_compat" -> client = new OpenAIClient(secrets);
            default -> client = new OpenAIClient(secrets);
        }
        HatateMod.getLogger().info("[Hatate] AI provider: " + client.provider() + " (configured=" + client.isConfigured() + ")");
    }

    public void initializeClient() {
        if (client == null) reloadClient();
    }

    public boolean isConfigured() {
        return client != null && client.isConfigured();
    }

    private boolean allow(UUID uid) {
        if (client == null) {
            try {
                initializeClient();
            } catch (Exception e) {
                return false;
            }
        }
        int perMin = HatateServerConfig.CHAT_RATE_PER_PLAYER_PER_MINUTE.get();
        int globalMin = HatateServerConfig.CHAT_RATE_GLOBAL_PER_MINUTE.get();
        int maxConc = HatateServerConfig.AI_MAX_CONCURRENT.get();
        long now = System.currentTimeMillis();
        if (inFlight >= maxConc) return false;
        prune(global, now);
        if (globalMin > 0 && global.size() >= globalMin) return false;
        Deque<Long> dq = perPlayer.computeIfAbsent(uid, k -> new ArrayDeque<>());
        prune(dq, now);
        if (perMin > 0 && dq.size() >= perMin) return false;
        dq.addLast(now);
        global.addLast(now);
        return true;
    }

    private void prune(Deque<Long> dq, long now) {
        while (!dq.isEmpty() && now - dq.peekFirst() > 60_000L) dq.pollFirst();
    }

    public void requestChat(ServerPlayer player, String userMessage, boolean publicMode) {
        if (!isConfigured()) {
            player.sendSystemMessage(Component.literal("§c[小开] 未配置"));
            return;
        }
        if (!allow(player.getUUID())) {
            player.sendSystemMessage(Component.literal("§7[小开] 速率限制"));
            return;
        }
        List<ChatMessage> msgs = List.of(
                ChatMessage.system(HatateServerConfig.PROMPT_SYSTEM_CHAT.get()),
                ChatMessage.user(userMessage)
        );
        dispatch(player, msgs, publicMode && HatateServerConfig.CHAT_PUBLIC_REPLY_BROADCAST.get(),
                "[小开]");
    }

    public void onRegionEnter(ServerPlayer player, Region region) {
        if (!isConfigured() || !HatateServerConfig.REGION_AI_ENABLED.get()) return;
        if (!allow(player.getUUID())) return;
        String regionPrompt = (region.getQuestion() != null && !region.getQuestion().isBlank())
                ? region.getQuestion()
                : HatateServerConfig.PROMPT_REGION_ENTER.get()
                .replace("{player}", player.getName().getString()).replace("{region}", region.getName());
        if (!regionPrompt.contains("{region}")) {
            regionPrompt = regionPrompt.replace("{player}", player.getName().getString())
                    .replace("{region}", region.getName());
        }
        List<ChatMessage> msgs = List.of(
                ChatMessage.system(HatateServerConfig.PROMPT_SYSTEM_CHAT.get()),
                ChatMessage.user(regionPrompt)
        );
        dispatch(player, msgs, false, "[小开]");
    }

    public void onCameraShot(ServerPlayer player, Region region, double distance, String fileName) {
        if (!isConfigured() || !HatateServerConfig.CAMERA_AI_ENABLED.get()) return;
        if (!allow(player.getUUID())) return;
        String tmpl = HatateServerConfig.PROMPT_CAMERA_SHOT.get();
        String u = tmpl.replace("{player}", player.getName().getString())
                .replace("{region}", region != null ? region.getName() : "无区域")
                .replace("{distance}", String.format(Locale.ROOT, "%.1f", distance))
                .replace("{filename}", fileName)
                .replace("{time}", new Date().toString());
        List<ChatMessage> msgs = List.of(
                ChatMessage.system(HatateServerConfig.PROMPT_SYSTEM_CHAT.get()),
                ChatMessage.user(u)
        );
        dispatch(player, msgs, false, "[小开]");
    }

    public void onPlayerJoin(ServerPlayer player) {
        if (!isConfigured()) return;
        if (!allow(player.getUUID())) return;
        String u = HatateServerConfig.PROMPT_PLAYER_JOIN.get()
                .replace("{player}", player.getName().getString());
        List<ChatMessage> msgs = List.of(
                ChatMessage.system(HatateServerConfig.PROMPT_SYSTEM_CHAT.get()),
                ChatMessage.user(u)
        );
        dispatch(player, msgs, false, "[小开]");
    }

    /**
     * Postcard region description: use an isolated one-shot conversation.
     * Purpose: avoid writing short descriptive replies into the player's persistent context and affecting later chats.
     */
    public CompletableFuture<String> describeRegion(Region region, ServerPlayer player) {
        if (!isConfigured()) return CompletableFuture.completedFuture("");
        if (!allow(player.getUUID())) return CompletableFuture.completedFuture("");
        String prompt = HatateServerConfig.PROMPT_REGION_BUILD_DESC.get()
                .replace("{region}", region.getName());
        List<ChatMessage> msgs = List.of(
                ChatMessage.system(HatateServerConfig.PROMPT_SYSTEM_CHAT.get()),
                ChatMessage.user(prompt)
        );
        inFlight++;
        // 区别点：如果是 CozeClient，则调用其 sendChat（临时会话），而不是持久会话的 sendChatWithPlayer
        CompletableFuture<ChatResponse> future;
        if (client instanceof CozeClient coze) {
            future = coze.sendChat(msgs); // 临时
        } else {
            // 其它提供商本来就是无上下文或自行处理，不需要特殊区分
            client.beforePlayerRequest(player);
            future = client.sendChat(msgs);
        }
        return future.handle((resp, err) -> {
            inFlight = Math.max(0, inFlight - 1);
            if (err != null || resp == null || resp.hasError()) return "";
            String c = resp.content();
            return c == null ? "" : c.trim();
        });
    }

    public void resetConversation(ServerPlayer player) {
        if (client instanceof CozeClient cc) {
            cc.resetConversation(player.getUUID());
            player.sendSystemMessage(Component.literal("§a已重置 Coze 会话"));
        } else {
            player.sendSystemMessage(Component.literal("§e当前提供商无独立会话需要重置"));
        }
    }

    private void dispatch(ServerPlayer player, List<ChatMessage> msgs, boolean broadcast, String tag) {
        // Optionally show a temporary "thinking..." message to the player here
        MinecraftServer server = player.server;
        inFlight++;
        invoke(player, msgs).whenComplete((resp, err) -> server.execute(() -> {
            inFlight = Math.max(0, inFlight - 1);
            if (err != null) {
                player.sendSystemMessage(Component.literal("§c" + tag + " 错误: " + err.getMessage()));
                return;
            }
            if (resp == null) {
                player.sendSystemMessage(Component.literal("§c" + tag + " 空响应"));
                return;
            }
            String reply;
            if (resp.hasError()) {
                reply = "错误: " + (resp.error != null ? resp.error.message : "未知");
            } else {
                reply = (resp.content() == null || resp.content().isBlank()) ? "(空)" : resp.content().trim();
            }
            if (broadcast) {
                String finalReply = reply;
                server.getPlayerList().getPlayers()
                        .forEach(p -> p.sendSystemMessage(Component.literal("§b" + tag + " §f" + finalReply)));
            } else {
                player.sendSystemMessage(Component.literal("§b" + tag + " §f" + reply));
            }
        }));
    }

    private CompletableFuture<ChatResponse> invoke(ServerPlayer player, List<ChatMessage> msgs) {
        if (client instanceof CozeClient cc) {
            return cc.sendChatWithPlayer(player, msgs);
        }
        client.beforePlayerRequest(player);
        return client.sendChat(msgs);
    }

    public CompletableFuture<Boolean> testProvider() {
        if (client == null) return CompletableFuture.completedFuture(false);
        return client.test();
    }

    public void shutdown() {
        if (client != null) client.shutdown();
    }
}