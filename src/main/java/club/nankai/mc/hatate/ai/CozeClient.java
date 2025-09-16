package club.nankai.mc.hatate.ai;

import club.nankai.mc.hatate.HatateMod;
import club.nankai.mc.hatate.config.HatateServerConfig;
import com.google.gson.*;
import net.minecraft.server.level.ServerPlayer;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Coze API client (v1 conversation + v3/chat streaming).
 * <p>
 * Design notes:
 * - One persistent conversation per player (sendChatWithPlayer); can reset via /chatreset.
 * - sendChat() is a one-off conversation, used where player context should not be polluted (e.g., postcard short description).
 * - system/assistant history is converted into initial messages (assistant answer); the user query goes as the last additional_message.
 * - Streaming events:
 * conversation.message.delta -> incremental chunks
 * conversation.message.completed(answer) -> final answer replaces incremental
 * conversation.chat.completed -> captures usage
 * error / conversation.chat.failed -> failure
 * <p>
 * - Returns unified ChatResponse (OpenAI-like shape).
 */
public class CozeClient implements AIClient {

    /* Config */
    private final String token;
    private final String baseUrl;
    private final String botId;
    private final String baseUserId;
    private final int timeoutSeconds;
    private final int createConvTimeoutSeconds;
    private final boolean debugLog = false; // can be exposed via config later

    /* Runtime resources */
    private final HttpClient http;
    private final Gson gson;
    private final ExecutorService pool;

    /* Conversation cache: playerUUID -> conversationId */
    private final ConcurrentMap<UUID, String> playerConversation = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, Long> conversationCreatedAt = new ConcurrentHashMap<>();
    private final AtomicLong tempConversationCounter = new AtomicLong();

    public CozeClient(AISecrets secrets) {
        this.token = secrets.getCozeToken().trim();
        String rawBase = secrets.getCozeBaseUrl().isBlank()
                ? HatateServerConfig.COZE_BASE_URL.get()
                : secrets.getCozeBaseUrl().trim();
        if (!rawBase.matches("(?i)^https?://.*")) rawBase = "https://" + rawBase;
        while (rawBase.endsWith("/")) rawBase = rawBase.substring(0, rawBase.length() - 1);
        this.baseUrl = rawBase;

        this.botId = secrets.getCozeBotId().isBlank()
                ? HatateServerConfig.COZE_BOT_ID.get()
                : secrets.getCozeBotId().trim();
        this.baseUserId = secrets.getCozeUserId().isBlank()
                ? HatateServerConfig.COZE_USER_ID.get()
                : secrets.getCozeUserId().trim();

        this.timeoutSeconds = HatateServerConfig.AI_TIMEOUT_SECONDS.get();
        this.createConvTimeoutSeconds = Math.min(10, Math.max(5, timeoutSeconds));

        this.http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(timeoutSeconds))
                .build();
        this.gson = new GsonBuilder().disableHtmlEscaping().create();

        this.pool = Executors.newFixedThreadPool(4, r -> {
            Thread t = new Thread(r, "Hatate-Coze");
            t.setDaemon(true);
            return t;
        });

        HatateMod.getLogger().info("[Hatate][CozeClient] base=" + baseUrl + " bot=" + mask(botId));
    }

    /* ========== AIClient implementation ========== */

    /**
     * sendChat: one-off call without player context; does not reuse a conversation.
     * Used for scenarios where we don't want to write into the player's long-term context (e.g., postcard region description).
     */
    @Override
    public CompletableFuture<ChatResponse> sendChat(List<ChatMessage> messages) {
        if (!isConfigured()) {
            return CompletableFuture.completedFuture(ChatResponse.error("Coze 未配置 token/bot/baseUrl", "config"));
        }
        return CompletableFuture.supplyAsync(() -> {
            try {
                String convId = createConversation(messages); // temporary conversation
                String userContent = lastUser(messages);
                if (userContent == null) {
                    return ChatResponse.error("缺少 user 消息", "input");
                }
                StreamResult sr = runStream(convId, buildUserId(null), userContent);
                if (sr.error != null) {
                    return ChatResponse.error("Coze��误: " + sr.error, "coze_error");
                }
                ChatResponse cr = ChatResponse.single(sr.answer, "coze-bot:" + botId, "stop");
                if (sr.usageTotal >= 0) {
                    ChatResponse.Usage u = new ChatResponse.Usage();
                    u.total_tokens = (int) sr.usageTotal;
                    u.prompt_tokens = sr.usageInput >= 0 ? (int) sr.usageInput : null;
                    u.completion_tokens = sr.usageOutput >= 0 ? (int) sr.usageOutput : null;
                    cr.usage = u;
                }
                return cr;
            } catch (Exception e) {
                return ChatResponse.error("异常: " + e.getMessage(), "exception");
            }
        }, pool);
    }

    /**
     * Player-scoped context: reuse a persistent (multi-turn) conversation.
     */
    public CompletableFuture<ChatResponse> sendChatWithPlayer(ServerPlayer player, List<ChatMessage> messages) {
        if (!isConfigured()) {
            return CompletableFuture.completedFuture(ChatResponse.error("Coze 未配置", "config"));
        }
        UUID pid = player.getUUID();
        return CompletableFuture.supplyAsync(() -> {
            try {
                String convId = playerConversation.computeIfAbsent(pid, k -> {
                    try {
                        return createConversation(messages);
                    } catch (Exception ex) {
                        throw new CompletionException(ex);
                    }
                });
                String userContent = lastUser(messages);
                if (userContent == null) {
                    return ChatResponse.error("缺少 user 消息", "input");
                }
                StreamResult sr = runStream(convId, buildUserId(player), userContent);
                if (sr.error != null) {
                    return ChatResponse.error("Coze错误: " + sr.error, "coze_error");
                }
                ChatResponse cr = ChatResponse.single(sr.answer, "coze-bot:" + botId, "stop");
                if (sr.usageTotal >= 0) {
                    ChatResponse.Usage u = new ChatResponse.Usage();
                    u.total_tokens = (int) sr.usageTotal;
                    u.prompt_tokens = sr.usageInput >= 0 ? (int) sr.usageInput : null;
                    u.completion_tokens = sr.usageOutput >= 0 ? (int) sr.usageOutput : null;
                    cr.usage = u;
                }
                return cr;
            } catch (CompletionException ce) {
                Throwable c = ce.getCause();
                return ChatResponse.error("异常: " + (c == null ? ce.getMessage() : c.getMessage()), "exception");
            } catch (Exception e) {
                return ChatResponse.error("异常: " + e.getMessage(), "exception");
            }
        }, pool);
    }

    @Override
    public CompletableFuture<Boolean> test() {
        return sendChat(List.of(ChatMessage.user("只回复 OK")))
                .thenApply(r -> !r.hasError() && r.content() != null &&
                        r.content().toUpperCase(Locale.ROOT).contains("OK"));
    }

    @Override
    public String provider() {
        return "coze";
    }

    @Override
    public boolean isConfigured() {
        return !token.isBlank() && !botId.isBlank() && !baseUrl.isBlank();
    }

    @Override
    public void shutdown() {
        pool.shutdownNow();
    }

    /* ========== Extended command support ========== */

    public void resetConversation(UUID player) {
        String conv = playerConversation.remove(player);
        if (conv != null) {
            conversationCreatedAt.remove(conv);
        }
    }

    /* ========== Conversation creation ========== */

    private String createConversation(List<ChatMessage> allMessages) throws Exception {
        List<JsonObject> history = buildHistory(allMessages);
        JsonObject body = new JsonObject();
        if (!botId.isBlank()) body.addProperty("bot_id", botId);
        if (!history.isEmpty()) {
            JsonArray arr = new JsonArray();
            history.forEach(arr::add);
            body.add("messages", arr);
        }
        JsonObject meta = new JsonObject();
        meta.addProperty("uuid", UUID.randomUUID().toString());
        body.add("meta_data", meta);

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/v1/conversation/create"))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json")
                .timeout(Duration.ofSeconds(createConvTimeoutSeconds))
                .POST(HttpRequest.BodyPublishers.ofString(gson.toJson(body)))
                .build();

        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() / 100 != 2) {
            throw new RuntimeException("HTTP " + resp.statusCode());
        }
        JsonObject root = JsonParser.parseString(resp.body()).getAsJsonObject();
        long code = root.has("code") ? root.get("code").getAsLong() : -1;
        if (code != 0) {
            String msg = root.has("msg") ? root.get("msg").getAsString() : "Unknown";
            throw new RuntimeException("创建会话失败 code=" + code + " msg=" + msg);
        }
        JsonObject data = root.getAsJsonObject("data");
        if (data == null || !data.has("id")) {
            throw new RuntimeException("创建会话响应解析异常");
        }
        String convId = data.get("id").getAsString();
        conversationCreatedAt.put(convId, System.currentTimeMillis());
        return convId;
    }

    private List<JsonObject> buildHistory(List<ChatMessage> src) {
        List<JsonObject> history = new ArrayList<>();
        for (int i = 0; i < src.size(); i++) {
            ChatMessage m = src.get(i);
            // Leave the last user message for additional_messages
            if (i == src.size() - 1 && "user".equalsIgnoreCase(m.role())) continue;

            if ("system".equalsIgnoreCase(m.role())) {
                history.add(asAssistantAnswer(m.content()));
            } else if ("assistant".equalsIgnoreCase(m.role())) {
                history.add(asAssistantAnswer(m.content()));
            } else if ("user".equalsIgnoreCase(m.role())) {
                history.add(asUserQuestion(m.content()));
            }
        }
        return history;
    }

    private JsonObject asAssistantAnswer(String content) {
        JsonObject o = new JsonObject();
        o.addProperty("role", "assistant");
        o.addProperty("type", "answer");
        o.addProperty("content", content);
        o.addProperty("content_type", "text");
        return o;
    }

    private JsonObject asUserQuestion(String content) {
        JsonObject o = new JsonObject();
        o.addProperty("role", "user");
        o.addProperty("content", content);
        o.addProperty("content_type", "text");
        return o;
    }

    /* ========== Streaming ========== */

    private StreamResult runStream(String conversationId, String userId, String userMessage) throws Exception {
        StreamResult result = new StreamResult();

        JsonObject body = new JsonObject();
        body.addProperty("bot_id", botId);
        body.addProperty("user_id", userId);
        body.addProperty("stream", true);
        body.addProperty("auto_save_history", true);

        JsonArray additional = new JsonArray();
        JsonObject usr = new JsonObject();
        usr.addProperty("role", "user");
        usr.addProperty("content", userMessage);
        usr.addProperty("content_type", "text");
        additional.add(usr);
        body.add("additional_messages", additional);

        String query = conversationId == null ? "" :
                "?conversation_id=" + URLEncoder.encode(conversationId, StandardCharsets.UTF_8);

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/v3/chat" + query))
                .timeout(Duration.ofSeconds(timeoutSeconds))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(gson.toJson(body)))
                .build();

        HttpResponse<java.io.InputStream> resp = http.send(req, HttpResponse.BodyHandlers.ofInputStream());
        if (resp.statusCode() / 100 != 2) {
            result.error = "HTTP " + resp.statusCode();
            return result;
        }

        StringBuilder incremental = new StringBuilder();
        String finalAnswer = null;
        try (BufferedReader br = new BufferedReader(new InputStreamReader(resp.body(), StandardCharsets.UTF_8))) {
            String line;
            String currentEvent = null;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;

                if (line.startsWith("event:")) {
                    currentEvent = line.substring("event:".length()).trim();
                    continue;
                }
                if (line.startsWith("data:")) {
                    String dataPart = line.substring("data:".length()).trim();
                    if ("[DONE]".equalsIgnoreCase(dataPart)) break;
                    if (handlePacket(currentEvent, dataPart, incremental, result)) {
                        break;
                    }
                    if ("conversation.message.completed".equalsIgnoreCase(currentEvent)) {
                        JsonObject obj = safeObj(dataPart);
                        if (obj != null && "assistant".equalsIgnoreCase(opt(obj, "role"))
                                && "answer".equalsIgnoreCase(opt(obj, "type"))
                                && "text".equalsIgnoreCase(opt(obj, "content_type"))) {
                            finalAnswer = opt(obj, "content");
                        }
                    }
                }
                if ("done".equalsIgnoreCase(currentEvent)) break;
                if (result.error != null) break;
            }
        }
        String ans = finalAnswer != null ? finalAnswer : incremental.toString();
        result.answer = ans == null ? "" : ans.trim();
        if (result.answer.isBlank() && result.error == null) {
            result.answer = "(空响应)";
        }
        return result;
    }

    /**
     * @return true indicates further reading can stop
     */
    private boolean handlePacket(String event, String data,
                                 StringBuilder incremental,
                                 StreamResult result) {
        if (event == null) return false;
        switch (event) {
            case "error", "conversation.chat.failed" -> {
                result.error = parseError(data);
                return true;
            }
            case "conversation.message.delta" -> {
                JsonObject o = safeObj(data);
                if (o != null &&
                        "assistant".equalsIgnoreCase(opt(o, "role")) &&
                        "answer".equalsIgnoreCase(opt(o, "type")) &&
                        "text".equalsIgnoreCase(opt(o, "content_type"))) {
                    incremental.append(opt(o, "content"));
                }
            }
            case "conversation.chat.completed" -> {
                JsonObject o = safeObj(data);
                if (o != null && o.has("usage") && o.get("usage").isJsonObject()) {
                    JsonObject u = o.getAsJsonObject("usage");
                    result.usageTotal = longOpt(u, "token_count", -1);
                    result.usageInput = longOpt(u, "input_count", -1);
                    result.usageOutput = longOpt(u, "output_count", -1);
                }
            }
        }
        return false;
    }

    private JsonObject safeObj(String json) {
        try {
            return JsonParser.parseString(json).getAsJsonObject();
        } catch (Exception e) {
            return null;
        }
    }

    /* ========== Utilities ========== */

    private String opt(JsonObject o, String k) {
        return (o != null && o.has(k) && o.get(k).isJsonPrimitive()) ? o.get(k).getAsString() : "";
    }

    private long longOpt(JsonObject o, String k, long def) {
        try {
            if (o != null && o.has(k) && o.get(k).isJsonPrimitive())
                return o.get(k).getAsLong();
        } catch (Exception ignored) {
        }
        return def;
    }

    private String parseError(String dataJson) {
        JsonObject o = safeObj(dataJson);
        if (o == null) return dataJson;
        String msg = opt(o, "msg");
        if (!msg.isBlank()) return msg;
        return o.toString();
    }

    private String lastUser(List<ChatMessage> msgs) {
        for (int i = msgs.size() - 1; i >= 0; i--) {
            if ("user".equalsIgnoreCase(msgs.get(i).role())) return msgs.get(i).content();
        }
        return null;
    }

    private String buildUserId(ServerPlayer player) {
        if (player == null) {
            return (baseUserId.isBlank() ? "hatate_temp" : baseUserId) +
                    "_tmp_" + tempConversationCounter.incrementAndGet();
        }
        return (baseUserId.isBlank() ? "hatate_user" : baseUserId) + "_" + player.getUUID();
    }

    private String mask(String raw) {
        if (raw == null || raw.isBlank()) return "(empty)";
        if (raw.length() <= 6) return "***";
        return raw.substring(0, 3) + "***" + raw.substring(raw.length() - 3);
    }

    private static class StreamResult {
        String answer = "";
        String error;
        long usageTotal = -1;
        long usageInput = -1;
        long usageOutput = -1;
    }
}