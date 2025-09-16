package club.nankai.mc.hatate.postcardlib;

import com.mojang.blaze3d.platform.NativeImage;

import java.awt.image.BufferedImage;

public class ImageBridge {
    public static NativeImage toNative(BufferedImage img) {
        NativeImage ni = new NativeImage(img.getWidth(), img.getHeight(), false);
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int argb = img.getRGB(x, y);
                int a = (argb >>> 24) & 0xFF;
                int r = (argb >>> 16) & 0xFF;
                int g = (argb >>> 8) & 0xFF;
                int b = (argb) & 0xFF;
                int abgr = (a << 24) | (b << 16) | (g << 8) | r;
                ni.setPixelRGBA(x, y, abgr);
            }
        }
        return ni;
    }
}