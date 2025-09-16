package club.nankai.mc.hatate.postcardlib;

/**
 * Postcard generation configuration.
 */
public class PostcardConfig {

    /* ---------------- Base ratio ---------------- */
    public int targetRatioW = 165;
    public int targetRatioH = 115;

    /* ---------------- Input size limits ---------------- */
    public int maxBaseWidth = 4096;
    public int maxBaseHeight = 2304;

    /* ---------------- Layout ---------------- */
    public int panelMinWidth = 400;
    public int gap = 20;
    public int panelInnerMargin = 14;
    public int lineSpacing = 4;

    /* ---------------- Panel colors (ARGB) ---------------- */
    public int panelBackgroundColor = 0xFF711A5F;
    public int panelBorderColor = 0xFF93408A;
    public int photoBackgroundColor = 0xFF000000;

    /* ---------------- Font (primary) ---------------- */
    public String panelFontFile = "";
    public String panelFontClasspath = "zpix.ttf";
    public int panelFontSize = 32;
    public int panelFontColor = 0xFFFFFFFF;

    /* ---------------- Font (fallback) ---------------- */
    public boolean enableFontFallback = true;
    public String panelFallbackFile = "";
    public String panelFallbackClasspath = "zpix.ttf";
    public Integer panelFallbackFontSize = null;
    public int panelSecondaryColor = 0xFFE3CBE0;
    public String panelSystemFontName = "SansSerif";
    public String panelSystemFallbackFontName = "Dialog";

    /* ---------------- Transparency repair options ---------------- */
    public boolean repairTransparentRows = true;
    public int transparentRowFillStrategy = 1;
    public int singlePixelAlphaThreshold = 4;

    /* ---------------- Other drawing options ---------------- */
    public boolean hiQualityScale = true;
    public boolean debugFontLog = false;
    public boolean debugRepairLog = false;

    /* ---------------- Overlay icon (bottom-right PNG) ---------------- */
    /**
     * Whether to enable the bottom-right overlay icon.
     */
    public boolean overlayEnabled = true;

    /**
     * External file preferred (absolute or relative to startup directory). If empty, use the resource pack.
     */
    public String externalOverlayFile = "";

    /**
     * Classpath resource path (inside jar: /assets/hatate/textures/gui/<overlayClasspath>).
     */
    public String overlayClasspath = "voxelnku_icon.png";

    /**
     * Overlay icon width as a fraction of the whole card width (0.0~1.0, recommended 0.08~0.25).
     */
    public double overlayScale = 0.12;

    /**
     * Padding in pixels between the overlay icon and the card edges.
     */
    public int overlayMargin = 8;

    /**
     * If true, loading failures will not report errors and the overlay will be skipped.
     */
    public boolean overlaySilentFail = true;
}