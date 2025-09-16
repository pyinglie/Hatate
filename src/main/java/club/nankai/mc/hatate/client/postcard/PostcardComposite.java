package club.nankai.mc.hatate.client.postcard;

import com.mojang.blaze3d.platform.NativeImage;

/**
 * 拼接后的明信片底图（不含文字，文字在 Screen 上叠加，这样支持本地化字体渲染）
 */
public record PostcardComposite(NativeImage image, int photoX, int photoY, int photoW, int photoH, int panelX,
                                int panelY, int panelW, int panelH) {

    public int cardX() {
        return photoX;
    }

    public int cardY() {
        return photoY;
    }

    public int cardW() {
        return (panelX + panelW) - photoX;
    }

    public int cardH() {
        return photoH;
    }
}