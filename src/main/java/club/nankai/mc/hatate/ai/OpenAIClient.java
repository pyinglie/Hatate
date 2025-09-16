package club.nankai.mc.hatate.ai;

import club.nankai.mc.hatate.HatateMod;
import club.nankai.mc.hatate.config.HatateServerConfig;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

/**
 * OpenAI (or compatible) implementation returning ChatResponse.
 */
public class OpenAIClient implements AIClient {

    private final HttpClient http;
    private final Gson gson;
    private final ExecutorService pool;
    private final int timeoutSeconds;

    private final String apiKey;
    private final String endpoint;
    private final String model;
    private final Integer maxTokens;
    private final Double temperature;
    private final Double topP;
    private final Double presencePenalty;
    private final Double frequencyPenalty;
    private final String organization;
    private final Map<String, String> extraHeaders;

    public OpenAIClient(AISecrets secrets) {
        EffectiveConfig ec = merge(secrets);
        this.apiKey = ec.apiKey == null ? "" : ec.apiKey.trim();
        String base = ec.baseUrl == null ? "" : ec.baseUrl.trim();
        if (!base.matches("(?i)^https?://.*")) base = "https://" + base;
        if (!base.contains("/chat/completions")) {
            if (base.endsWith("/")) base = base.substring(0, base.length() - 1);
            base = base + "/v1/chat/completions";
        }
        this.endpoint = base;
        this.model = ec.model;
        this.maxTokens = ec.maxTokens;
        this.temperature = ec.temperature;
        this.topP = ec.topP;
        this.presencePenalty = ec.presencePenalty;
        this.frequencyPenalty = ec.frequencyPenalty;
        this.organization = ec.organization;
        this.extraHeaders = parseHeaders(ec.extraHeadersRaw);

        this.timeoutSeconds = HatateServerConfig.AI_TIMEOUT_SECONDS.get();
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(timeoutSeconds)).build();
        this.gson = new GsonBuilder().create();
        this.pool = Executors.newFixedThreadPool(3, r -> {
            Thread th = new Thread(r, "Hatate-OpenAI");
            th.setDaemon(true);
            return th;
        });

        HatateMod.getLogger().info("[Hatate][OpenAIClient] endpoint=" + endpoint + " model=" + model);
    }

    public static EffectiveConfig merge(AISecrets secrets) {
        EffectiveConfig ec = new EffectiveConfig();
        ec.apiKey = !secrets.getOpenaiKey().isBlank() ? secrets.getOpenaiKey() : HatateServerConfig.OPENAI_API_KEY.get();
        ec.baseUrl = !secrets.getOpenaiBaseUrl().isBlank() ? secrets.getOpenaiBaseUrl() : HatateServerConfig.OPENAI_BASE_URL.get();
        ec.model = !secrets.getOpenaiModel().isBlank() ? secrets.getOpenaiModel() : HatateServerConfig.OPENAI_MODEL.get();
        ec.temperature = secrets.getOpenaiTemperature() != null ? secrets.getOpenaiTemperature() : HatateServerConfig.OPENAI_TEMPERATURE.get();
        ec.topP = secrets.getOpenaiTopP();
        ec.presencePenalty = secrets.getOpenaiPresencePenalty();
        ec.frequencyPenalty = secrets.getOpenaiFrequencyPenalty();
        ec.maxTokens = secrets.getOpenaiMaxTokens() != null ? secrets.getOpenaiMaxTokens() : HatateServerConfig.OPENAI_MAX_TOKENS.get();
        ec.organization = !secrets.getOpenaiOrg().isBlank() ? secrets.getOpenaiOrg() : "";
        ec.extraHeadersRaw = secrets.getOpenaiExtraHeaders();
        return ec;
    }

    private Map<String, String> parseHeaders(String raw) {
        if (raw == null || raw.isBlank()) return Map.of();
        return Arrays.stream(raw.split(";"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> {
                    int idx = s.indexOf(':');
                    if (idx < 0) return null;
                    return new String[]{s.substring(0, idx).trim(), s.substring(idx + 1).trim()};
                })
                .filter(Objects::nonNull)
                .collect(Collectors.toMap(a -> a[0], a -> a[1], (a, b) -> b));
    }

    @Override
    public CompletableFuture<ChatResponse> sendChat(List<ChatMessage> messages) {
        if (!isConfigured())
            return CompletableFuture.completedFuture(ChatResponse.error("OpenAI 未配置 api_key", "config"));
        return CompletableFuture.supplyAsync(() -> {
            try {
                ChatRequest req = new ChatRequest(model, messages);
                req.temperature = temperature;
                req.max_tokens = maxTokens;
                if (topP != null) req.top_p = topP;
                if (presencePenalty != null) req.presence_penalty = presencePenalty;
                if (frequencyPenalty != null) req.frequency_penalty = frequencyPenalty;

                String json = gson.toJson(req);
                HttpRequest.Builder b = HttpRequest.newBuilder()
                        .uri(URI.create(endpoint))
                        .header("Authorization", "Bearer " + apiKey)
                        .header("Content-Type", "application/json")
                        .timeout(Duration.ofSeconds(timeoutSeconds))
                        .POST(HttpRequest.BodyPublishers.ofString(json));
                if (!organization.isBlank()) b.header("OpenAI-Organization", organization);
                extraHeaders.forEach(b::header);

                HttpResponse<String> resp = http.send(b.build(), HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                    return ChatResponse.error("HTTP " + resp.statusCode(), "http_error");
                }
                ChatResponse cr = gson.fromJson(resp.body(), ChatResponse.class);
                if (cr == null) return ChatResponse.error("解析失败", "parse");
                return cr;
            } catch (Exception ex) {
                return ChatResponse.error("异常: " + ex.getMessage(), "exception");
            }
        }, pool);
    }

    @Override
    public CompletableFuture<Boolean> test() {
        return sendChat(List.of(ChatMessage.system("You are a test helper."), ChatMessage.user("reply OK")))
                .thenApply(r -> !r.hasError() && r.content() != null && r.content().toUpperCase().contains("OK"));
    }

    @Override
    public String provider() {
        return "openai";
    }

    @Override
    public boolean isConfigured() {
        return !apiKey.isBlank() && !endpoint.isBlank() && !model.isBlank();
    }

    @Override
    public void shutdown() {
        pool.shutdownNow();
    }

    public static class EffectiveConfig {
        public String apiKey;
        public String baseUrl;
        public String model;
        public Integer maxTokens;
        public Double temperature;
        public Double topP;
        public Double presencePenalty;
        public Double frequencyPenalty;
        public String organization;
        public String extraHeadersRaw;
    }
}