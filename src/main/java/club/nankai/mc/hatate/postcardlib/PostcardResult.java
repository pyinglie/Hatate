package club.nankai.mc.hatate.postcardlib;

import java.awt.*;
import java.awt.image.BufferedImage;

public record PostcardResult(BufferedImage image, Rectangle photoRect, Rectangle panelRect) {

    public int cardWidth() {
        return image.getWidth();
    }

    public int cardHeight() {
        return image.getHeight();
    }
}