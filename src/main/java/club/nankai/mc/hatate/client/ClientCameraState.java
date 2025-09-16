package club.nankai.mc.hatate.client;

/**
 * 客户端缓存相机状态（反射调用）
 */
public class ClientCameraState {
    private static boolean viewfinder = false;
    private static int zoom = 0;

    public static void applyState(boolean vf, int z) {
        viewfinder = vf;
        zoom = z;
    }

    public static boolean isViewfinder() {
        return viewfinder;
    }

    public static int getZoom() {
        return zoom;
    }
}