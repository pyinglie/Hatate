package club.nankai.mc.hatate.client;

/**
 * Client static storage for zoom level (Phase 7 optional).
 */
public class ClientZoomState {
    private static int level = 0;

    public static int getZoom() {
        return level;
    }

    public static void setZoom(int l) {
        level = l;
    }
}