package club.nankai.mc.hatate.postcardlib;

public record PostcardInfo(String region, double distance, String question) {
    public String safeRegion() {
        return region == null ? "" : region;
    }

    public String safeQuestion() {
        return question == null ? "" : question;
    }
}