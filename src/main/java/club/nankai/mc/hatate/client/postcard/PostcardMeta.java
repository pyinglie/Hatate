package club.nankai.mc.hatate.client.postcard;

/**
 * 明信片元数据（服务端传来）
 */
public record PostcardMeta(long shotId, String region, double distance, String question) {

    public String safeRegion() {
        return region == null ? "" : region;
    }

    public String safeQuestion() {
        return question == null ? "" : question;
    }
}