package club.nankai.mc.hatate.postcardlib;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;

/**
 * Generates the final postcard according to the configuration
 * (includes panel and text + optional bottom-right overlay icon).
 */
public class PostcardGenerator {

    public static boolean DEBUG_LOG = false;

    public static PostcardResult generate(BufferedImage rawScreenshot,
                                          PostcardInfo info,
                                          PostcardConfig cfg) {
        if (cfg == null) cfg = new PostcardConfig();
        if (rawScreenshot == null) throw new IllegalArgumentException("rawScreenshot null");

        double R = cfg.targetRatioW / (double) cfg.targetRatioH;

        BufferedImage source = preprocess(rawScreenshot, cfg);
        if (cfg.repairTransparentRows) {
            repairTransparencyInPlace(source, cfg);
        }
        int sw = source.getWidth();
        int sh = source.getHeight();

        int panelW = cfg.panelMinWidth;
        int gap = cfg.gap;

        int maxPhotoHByWidth = (int) Math.floor((sw + gap + panelW) / R);
        int photoH = Math.min(sh, maxPhotoHByWidth);
        if (photoH < 16) photoH = Math.min(sh, 16);

        int photoW = (int) Math.round(R * photoH - gap - panelW);
        if (photoW > sw) {
            photoW = sw;
            photoH = (int) Math.round((photoW + gap + panelW) / R);
            if (photoH > sh) photoH = sh;
        }
        if (photoW < 16) photoW = Math.min(sw, 16);

        int cardW = photoW + gap + panelW;
        int cardH = photoH;

        int cropX = Math.max(0, (sw - photoW) / 2);
        int cropY = Math.max(0, (sh - photoH) / 2);
        BufferedImage photo = crop(source, cropX, cropY, photoW, photoH);
        if (cfg.repairTransparentRows) {
            repairTransparencyInPlace(photo, cfg);
        }

        BufferedImage canvas = new BufferedImage(cardW, cardH, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = canvas.createGraphics();
        enableQuality(g);
        g.setColor(new Color(cfg.photoBackgroundColor, true));
        g.fillRect(0, 0, photoW, photoH);
        g.drawImage(photo, 0, 0, null);

        int panelX = photoW + gap;
        g.setColor(new Color(cfg.panelBackgroundColor, true));
        g.fillRect(panelX, 0, panelW, photoH);
        g.setColor(new Color(cfg.panelBorderColor, true));
        g.drawRect(panelX, 0, panelW - 1, photoH - 1);

        Font primary = loadFont(cfg.panelFontFile, cfg.panelFontClasspath, cfg.panelFontSize, cfg.panelSystemFontName, cfg.debugFontLog);
        Font fallback = null;
        if (cfg.enableFontFallback) {
            fallback = loadFont(cfg.panelFallbackFile, cfg.panelFallbackClasspath,
                    cfg.panelFallbackFontSize != null ? cfg.panelFallbackFontSize : cfg.panelFontSize,
                    cfg.panelSystemFallbackFontName, cfg.debugFontLog);
        }
        drawTexts(g, info, cfg, panelX, panelW, photoH, primary, fallback);

        // Overlay bottom-right icon
        if (cfg.overlayEnabled) {
            drawOverlay(g, canvas, cfg);
        }

        g.dispose();
        flattenOpaque(canvas);

        if (DEBUG_LOG) {
            System.out.printf(Locale.ROOT,
                    "[PostGen] src=%dx%d card=%dx%d photo=%dx%d panel=%d R=%.3f%n",
                    sw, sh, cardW, cardH, photoW, photoH, panelW, cardW / (double) cardH);
        }

        return new PostcardResult(canvas,
                new java.awt.Rectangle(0, 0, photoW, photoH),
                new java.awt.Rectangle(panelX, 0, panelW, photoH));
    }

    /* ========== Overlay drawing ========== */
    private static void drawOverlay(Graphics2D g, BufferedImage canvas, PostcardConfig cfg) {
        BufferedImage overlay = loadOverlay(cfg);
        if (overlay == null) return;
        int cardW = canvas.getWidth();
        int cardH = canvas.getHeight();

        double scale = Math.max(0.01, Math.min(cfg.overlayScale, 1.0));
        int targetW = (int) Math.round(cardW * scale);
        if (targetW < 1) targetW = 1;
        double ratio = overlay.getHeight() / (double) overlay.getWidth();
        int targetH = (int) Math.round(targetW * ratio);
        if (targetH < 1) targetH = 1;

        int x = cardW - cfg.overlayMargin - targetW;
        int y = cardH - cfg.overlayMargin - targetH;
        if (x < 0) x = 0;
        if (y < 0) y = 0;

        Object oldHint = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(overlay, x, y, targetW, targetH, null);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, oldHint);
    }

    private static BufferedImage loadOverlay(PostcardConfig cfg) {
        // Prefer external file
        if (cfg.externalOverlayFile != null && !cfg.externalOverlayFile.isBlank()) {
            try {
                Path p = Path.of(cfg.externalOverlayFile);
                if (!p.isAbsolute()) p = Path.of("").resolve(cfg.externalOverlayFile).normalize();
                if (Files.exists(p)) {
                    try (InputStream in = Files.newInputStream(p)) {
                        return javax.imageio.ImageIO.read(in);
                    }
                }
            } catch (Exception ex) {
                if (!cfg.overlaySilentFail) {
                    System.err.println("[PostGen] Overlay external load fail: " + ex.getMessage());
                }
            }
        }
        // Resource path
        if (cfg.overlayClasspath != null && !cfg.overlayClasspath.isBlank()) {
            String cp = "/assets/hatate/textures/gui/" + cfg.overlayClasspath;
            try (InputStream in = PostcardGenerator.class.getResourceAsStream(cp)) {
                if (in != null) {
                    return javax.imageio.ImageIO.read(in);
                } else if (!cfg.overlaySilentFail) {
                    System.err.println("[PostGen] Overlay resource not found: " + cp);
                }
            } catch (Exception ex) {
                if (!cfg.overlaySilentFail) {
                    System.err.println("[PostGen] Overlay resource load fail: " + ex.getMessage());
                }
            }
        }
        return null;
    }

    /* ======= Transparency repair / text drawing (preserve original logic) ======= */

    private static void repairTransparencyInPlace(BufferedImage img, PostcardConfig cfg) {
        int w = img.getWidth(), h = img.getHeight();
        int bg = cfg.photoBackgroundColor | 0xFF000000;
        int[] prevRow = new int[w];
        boolean prevValid = false;
        for (int y = 0; y < h; y++) {
            int[] row = img.getRGB(0, y, w, 1, null, 0, w);
            boolean allTransparent = true;
            for (int x = 0; x < w; x++) {
                if (((row[x] >>> 24) & 0xFF) > cfg.singlePixelAlphaThreshold) {
                    allTransparent = false;
                    break;
                }
            }
            if (allTransparent) {
                int[] fill = new int[w];
                switch (cfg.transparentRowFillStrategy) {
                    case 0 -> {
                        if (prevValid) {
                            System.arraycopy(prevRow, 0, fill, 0, w);
                        } else if (y + 1 < h) {
                            int[] next = img.getRGB(0, y + 1, w, 1, null, 0, w);
                            for (int x = 0; x < w; x++) {
                                int nc = next[x];
                                if (((nc >>> 24) & 0xFF) == 0) nc = bg;
                                fill[x] = nc | 0xFF000000;
                            }
                        } else {
                            Arrays.fill(fill, bg);
                        }
                    }
                    case 1 -> {
                        int[] up = prevValid ? prevRow : null;
                        int[] down = (y + 1 < h) ? img.getRGB(0, y + 1, w, 1, null, 0, w) : null;
                        for (int x = 0; x < w; x++) {
                            int c;
                            boolean ua = up != null && ((up[x] >>> 24) & 0xFF) > 0;
                            boolean da = down != null && ((down[x] >>> 24) & 0xFF) > 0;
                            if (ua && da) {
                                int ur = (up[x] >>> 16) & 0xFF, ug = (up[x] >>> 8) & 0xFF, ub = up[x] & 0xFF;
                                int dr = (down[x] >>> 16) & 0xFF, dg = (down[x] >>> 8) & 0xFF, db = down[x] & 0xFF;
                                int r = (ur + dr) / 2, g = (ug + dg) / 2, b = (ub + db) / 2;
                                c = (0xFF << 24) | (r << 16) | (g << 8) | b;
                            } else if (ua) c = up[x] | 0xFF000000;
                            else if (da) c = down[x] | 0xFF000000;
                            else c = bg;
                            fill[x] = c;
                        }
                    }
                    case 2 -> Arrays.fill(fill, bg);
                    default -> Arrays.fill(fill, bg);
                }
                img.setRGB(0, y, w, 1, fill, 0, w);
                System.arraycopy(fill, 0, prevRow, 0, w);
                prevValid = true;
            } else {
                for (int x = 0; x < w; x++) {
                    if (((row[x] >>> 24) & 0xFF) == 0) row[x] |= 0xFF000000;
                }
                img.setRGB(0, y, w, 1, row, 0, w);
                System.arraycopy(row, 0, prevRow, 0, w);
                prevValid = true;
            }
        }
    }

    private static void flattenOpaque(BufferedImage img) {
        int w = img.getWidth(), h = img.getHeight();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                img.setRGB(x, y, img.getRGB(x, y) | 0xFF000000);
            }
        }
    }

    private static void drawTexts(Graphics2D g, PostcardInfo info, PostcardConfig cfg,
                                  int panelX, int panelW, int panelH,
                                  Font primary, Font fallback) {
        g.setFont(primary);
        FontMetrics fm = g.getFontMetrics();
        int margin = cfg.panelInnerMargin;
        int x = panelX + margin;
        int baseline = margin + fm.getAscent();

        baseline = drawAdaptive(g, cfg, primary, fallback, (info.safeRegion().isBlank() ? "像素南开" : info.safeRegion()), x, baseline);
        baseline = advance(baseline, fm, cfg.lineSpacing);
        baseline = advance(baseline, fm, cfg.lineSpacing);

        int wrapW = panelW - margin * 2;
        java.util.List<String> lines;
        if (info.safeQuestion().isBlank()) {
            g.setColor(new Color(cfg.panelSecondaryColor, true));
            lines = java.util.List.of("这里是像素南开的一个角落。");
        } else {
            g.setColor(new Color(cfg.panelFontColor, true));
            lines = wrapLines(info.safeQuestion(), fm, wrapW);
        }
        for (String ln : lines) {
            if (baseline > panelH - margin) break;
            baseline = drawAdaptive(g, cfg, primary, fallback, ln, x, baseline);
            baseline = advance(baseline, fm, cfg.lineSpacing - 2);
        }
    }

    private static int drawAdaptive(Graphics2D g, PostcardConfig cfg, Font primary, Font fallback,
                                    String text, int x, int baseline) {
        g.setColor(new Color(cfg.panelFontColor, true));
        if (!cfg.enableFontFallback || fallback == null) {
            g.setFont(primary);
            g.drawString(text, x, baseline);
            return baseline;
        }
        FontMetrics fmP = g.getFontMetrics(primary);
        FontMetrics fmF = g.getFontMetrics(fallback);
        int cx = x;
        StringBuilder seg = new StringBuilder();
        boolean fb = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            boolean can = primary.canDisplay(c);
            if (can && fb) {
                g.setFont(fallback);
                g.drawString(seg.toString(), cx, baseline);
                cx += fmF.stringWidth(seg.toString());
                seg.setLength(0);
                fb = false;
            } else if (!can && !fb) {
                g.setFont(primary);
                g.drawString(seg.toString(), cx, baseline);
                cx += fmP.stringWidth(seg.toString());
                seg.setLength(0);
                fb = true;
            }
            seg.append(c);
        }
        if (seg.length() > 0) {
            g.setFont(fb ? fallback : primary);
            g.drawString(seg.toString(), cx, baseline);
        }
        g.setFont(primary);
        return baseline;
    }

    private static int advance(int baseline, FontMetrics fm, int spacing) {
        return baseline + fm.getHeight() + spacing;
    }

    /* ====== Fonts / utilities ====== */

    private static Font loadFont(String filePath, String classpathName, int size,
                                 String systemFallbackName, boolean log) {
        if (filePath != null && !filePath.isBlank()) {
            try {
                Path p = Path.of(filePath);
                if (!p.isAbsolute()) p = Path.of("").resolve(filePath).normalize();
                if (Files.exists(p)) {
                    try (InputStream in = Files.newInputStream(p)) {
                        Font f = Font.createFont(Font.TRUETYPE_FONT, in).deriveFont(Font.PLAIN, size);
                        if (log) System.out.println("[PostFont] external " + p);
                        return f;
                    }
                }
            } catch (Exception ex) {
                if (log) System.out.println("[PostFont] external fail " + ex.getMessage());
            }
        }
        if (classpathName != null && !classpathName.isBlank()) {
            String cp = "/assets/hatate/fonts/" + classpathName;
            try (InputStream in = PostcardGenerator.class.getResourceAsStream(cp)) {
                if (in != null) {
                    Font f = Font.createFont(Font.TRUETYPE_FONT, in).deriveFont(Font.PLAIN, size);
                    if (log) System.out.println("[PostFont] classpath " + cp);
                    return f;
                }
            } catch (Exception ex) {
                if (log) System.out.println("[PostFont] classpath fail " + ex.getMessage());
            }
        }
        try {
            Font f = new Font(systemFallbackName, Font.PLAIN, size);
            if (log) System.out.println("[PostFont] system " + f.getFontName());
            return f;
        } catch (Exception e) {
            return new Font("SansSerif", Font.PLAIN, size);
        }
    }

    private static BufferedImage preprocess(BufferedImage raw, PostcardConfig cfg) {
        if (raw.getWidth() <= cfg.maxBaseWidth && raw.getHeight() <= cfg.maxBaseHeight) return raw;
        double sx = cfg.maxBaseWidth / (double) raw.getWidth();
        double sy = cfg.maxBaseHeight / (double) raw.getHeight();
        double s = Math.min(sx, sy);
        if (s >= 1) return raw;
        int w = Math.max(1, (int) Math.round(raw.getWidth() * s));
        int h = Math.max(1, (int) Math.round(raw.getHeight() * s));
        return scale(raw, w, h, cfg.hiQualityScale);
    }

    private static BufferedImage crop(BufferedImage src, int x, int y, int w, int h) {
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        enableQuality(g);
        g.drawImage(src, 0, 0, w, h, x, y, x + w, y + h, null);
        g.dispose();
        return out;
    }

    private static java.util.List<String> wrapLines(String text, FontMetrics fm, int maxWidth) {
        java.util.List<String> out = new java.util.ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\n') {
                out.add(line.toString());
                line.setLength(0);
                continue;
            }
            line.append(c);
            if (fm.stringWidth(line.toString()) > maxWidth) {
                line.deleteCharAt(line.length() - 1);
                out.add(line.toString());
                line.setLength(0);
                line.append(c);
            }
        }
        if (!line.isEmpty()) out.add(line.toString());
        return out;
    }

    private static BufferedImage scale(BufferedImage src, int w, int h, boolean quality) {
        if (src.getWidth() == w && src.getHeight() == h) return src;
        BufferedImage dst = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = dst.createGraphics();
        if (quality) enableQuality(g);
        g.drawImage(src, 0, 0, w, h, null);
        g.dispose();
        return dst;
    }

    private static void enableQuality(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    }
}

