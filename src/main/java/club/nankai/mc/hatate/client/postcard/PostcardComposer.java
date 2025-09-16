package club.nankai.mc.hatate.client.postcard;

import com.mojang.blaze3d.platform.NativeImage;

/**
 * Compose the postcard base image by scaling the raw world screenshot and adding a right-side white panel.
 * Do not draw text here; text is rendered on the Screen to leverage localized font rendering.
 */
public class PostcardComposer {

    /**
     * @param base          Raw full-screen screenshot (no GUI)
     * @param targetScreenW Current window width
     * @param targetScreenH Current window height
     * @return PostcardComposite
     */
    public static PostcardComposite compose(NativeImage base, int targetScreenW, int targetScreenH) {
        // Desired layout: 16:9 photo on the left, white panel on the right, margins around
        int padding = 36;
        int gap = 20;
        int panelMinWidth = Math.max(220, targetScreenW / 5);

        int usableW = targetScreenW - padding * 2;
        int usableH = targetScreenH - padding * 2;
        int tentativePhotoW = usableW - panelMinWidth - gap;

        // Maintain 16:9 aspect ratio
        int photoW = Math.max(64, tentativePhotoW);
        int photoH = (int) (photoW / 16.0 * 9.0);
        if (photoH > usableH) {
            photoH = usableH;
            photoW = (int) (photoH * (16.0 / 9.0));
        }

        int photoX = padding;
        int photoY = (targetScreenH - photoH) / 2;
        int panelX = photoX + photoW + gap;
        int panelY = photoY;
        int panelW = panelMinWidth;
        int panelH = photoH;

        int cardW = (panelX + panelW) - photoX;
        int cardH = photoH;

        // Simplify: create a new image of cardW x cardH, write scaled photo (left) and white panel (right)
        NativeImage postcard = new NativeImage(cardW, cardH, false);

        // Scaling method: nearest (good enough); can switch to bilinear if needed
        scaleAndBlit(base, postcard, 0, 0, photoW, photoH);

        // Fill right panel & draw border
        fillRect(postcard, photoW + gap, 0, panelW, panelH, 0xFFFFFFFF);
        drawBorder(postcard, photoW + gap, 0, panelW, panelH, 0xFFCCCCCC);

        return new PostcardComposite(postcard,
                photoX /*=0 when aligning relative to screen, offset handled in Screen*/, photoY /*screen offset needed*/,
                photoW, photoH,
                photoX + photoW + gap, photoY,
                panelW, panelH);
    }

    private static void scaleAndBlit(NativeImage src, NativeImage dst,
                                     int dstX, int dstY, int dstW, int dstH) {
        int sw = src.getWidth();
        int sh = src.getHeight();
        for (int y = 0; y < dstH; y++) {
            int sy = (int) ((y / (double) dstH) * sh);
            for (int x = 0; x < dstW; x++) {
                int sx = (int) ((x / (double) dstW) * sw);
                int rgba = src.getPixelRGBA(sx, sy);
                dst.setPixelRGBA(dstX + x, dstY + y, rgba);
            }
        }
    }

    private static void fillRect(NativeImage img, int x, int y, int w, int h, int argb) {
        for (int yy = 0; yy < h; yy++) {
            for (int xx = 0; xx < w; xx++) {
                img.setPixelRGBA(x + xx, y + yy, argb);
            }
        }
    }

    private static void drawBorder(NativeImage img, int x, int y, int w, int h, int argb) {
        int x2 = x + w - 1;
        int y2 = y + h - 1;
        for (int xx = x; xx <= x2; xx++) {
            img.setPixelRGBA(xx, y, argb);
            img.setPixelRGBA(xx, y2, argb);
        }
        for (int yy = y; yy <= y2; yy++) {
            img.setPixelRGBA(x, yy, argb);
            img.setPixelRGBA(x2, yy, argb);
        }
    }
}