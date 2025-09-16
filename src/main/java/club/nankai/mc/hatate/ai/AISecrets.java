package club.nankai.mc.hatate.ai;

/**
 * 扩展：加入 cozeBaseUrl / cozeBotId / cozeUserId 以便运行期覆盖。
 */
public class AISecrets {
    // OpenAI
    private String openaiKey = "";
    private String openaiBaseUrl = "";
    private String openaiModel = "";
    private Double openaiTemperature;
    private Double openaiTopP;
    private Double openaiPresencePenalty;
    private Double openaiFrequencyPenalty;
    private Integer openaiMaxTokens;
    private String openaiOrg = "";
    private String openaiExtraHeaders = "";

    // Coze
    private String cozeToken = "";
    private String cozeBaseUrl = "";
    private String cozeBotId = "";
    private String cozeUserId = "";

    public static String mask(String raw) {
        if (raw == null || raw.isBlank()) return "(empty)";
        if (raw.length() <= 6) return "***";
        return raw.substring(0, 3) + "***" + raw.substring(raw.length() - 3);
    }

    public String getOpenaiKey() {
        return safe(openaiKey);
    }

    public void setOpenaiKey(String v) {
        openaiKey = trim(v);
    }

    public String getOpenaiBaseUrl() {
        return safe(openaiBaseUrl);
    }

    public void setOpenaiBaseUrl(String v) {
        openaiBaseUrl = trim(v);
    }

    public String getOpenaiModel() {
        return safe(openaiModel);
    }

    public void setOpenaiModel(String v) {
        openaiModel = trim(v);
    }

    public Double getOpenaiTemperature() {
        return openaiTemperature;
    }

    public void setOpenaiTemperature(Double v) {
        openaiTemperature = v;
    }

    public Double getOpenaiTopP() {
        return openaiTopP;
    }

    public void setOpenaiTopP(Double v) {
        openaiTopP = v;
    }

    public Double getOpenaiPresencePenalty() {
        return openaiPresencePenalty;
    }

    public void setOpenaiPresencePenalty(Double v) {
        openaiPresencePenalty = v;
    }

    public Double getOpenaiFrequencyPenalty() {
        return openaiFrequencyPenalty;
    }

    public void setOpenaiFrequencyPenalty(Double v) {
        openaiFrequencyPenalty = v;
    }

    public Integer getOpenaiMaxTokens() {
        return openaiMaxTokens;
    }

    public void setOpenaiMaxTokens(Integer v) {
        openaiMaxTokens = v;
    }

    public String getOpenaiOrg() {
        return safe(openaiOrg);
    }

    public void setOpenaiOrg(String v) {
        openaiOrg = trim(v);
    }

    public String getOpenaiExtraHeaders() {
        return safe(openaiExtraHeaders);
    }

    public void setOpenaiExtraHeaders(String v) {
        openaiExtraHeaders = trim(v);
    }

    public String getCozeToken() {
        return safe(cozeToken);
    }

    public void setCozeToken(String v) {
        cozeToken = trim(v);
    }

    public String getCozeBaseUrl() {
        return safe(cozeBaseUrl);
    }

    public void setCozeBaseUrl(String v) {
        cozeBaseUrl = trim(v);
    }

    public String getCozeBotId() {
        return safe(cozeBotId);
    }

    public void setCozeBotId(String v) {
        cozeBotId = trim(v);
    }

    public String getCozeUserId() {
        return safe(cozeUserId);
    }

    public void setCozeUserId(String v) {
        cozeUserId = trim(v);
    }

    private String safe(String s) {
        return s == null ? "" : s;
    }

    private String trim(String s) {
        return s == null ? "" : s.trim();
    }
}