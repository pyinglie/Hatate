package club.nankai.mc.hatate.client.screen;

import club.nankai.mc.hatate.postcardlib.ImageBridge;
import club.nankai.mc.hatate.postcardlib.PostcardConfig;
import club.nankai.mc.hatate.postcardlib.PostcardInfo;
import club.nankai.mc.hatate.postcardlib.PostcardResult;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * Supports dynamically updating the right-side question text:
 * - Render with placeholder initially
 * - After UpdatePostcardQuestionPacket arrives, call updateQuestion()
 */
public class PostcardScreen extends Screen {

    private static final int BUTTON_W = 90;
    private static final int BUTTON_H = 20;
    private static final int BUTTON_GAP = 14;
    private static final int GAP_CARD_BUTTONS = 24;
    private static final int SIDE_MARGIN_MIN = 16;
    private static final int TOP_MARGIN_MIN = 16;
    private static final int BOTTOM_MARGIN = 20;
    private static final SimpleDateFormat OUT_FMT = new SimpleDateFormat("yyyy-MM-dd_HH.mm.ss");
    public static boolean DEBUG_POSTCARD = false;
    private final long shotId;
    private final Path baseScreenshot;
    private final String region;
    private final double distance;
    private final BufferedImage baseImage; // Store original screenshot to allow regeneration
    private String question;
    private PostcardResult result;
    private NativeImage nativeImage;
    private DynamicTexture texture;
    private ResourceLocation texId;
    private Button saveBtn;
    private Button exitBtn;
    private int frameX, frameY, frameW, frameH;
    private double scale = 1.0;

    public PostcardScreen(long shotId, Path baseScreenshot, PostcardResult initialResult,
                          BufferedImage baseImage, String region, double distance, String question) {
        super(Component.literal("明信片"));
        this.shotId = shotId;
        this.baseScreenshot = baseScreenshot;
        this.result = initialResult;
        this.baseImage = baseImage;
        this.region = region == null ? "" : region;
        this.distance = distance;
        this.question = question == null ? "" : question;

        uploadResultAsTexture();
    }

    /* Factory method: called by PostcardService to match the new constructor signature */
    public static PostcardScreen create(long shotId, Path baseScreenshot, String region,
                                        double distance, String question) throws IOException {
        BufferedImage base = ImageIO.read(baseScreenshot.toFile());
        if (base == null) throw new IOException("无法读取截图");
        PostcardConfig cfg = new PostcardConfig();
        PostcardResult res = club.nankai.mc.hatate.postcardlib.PostcardGenerator.generate(
                base, new PostcardInfo(region, distance, question), cfg);
        return new PostcardScreen(shotId, baseScreenshot, res, base, region, distance, question);
    }

    private void uploadResultAsTexture() {
        if (this.nativeImage != null) {
            this.nativeImage.close();
        }
        if (this.texture != null) {
            this.texture.close();
        }
        this.nativeImage = ImageBridge.toNative(result.image());
        this.texture = new DynamicTexture(nativeImage);
        this.texId = Minecraft.getInstance().getTextureManager()
                .register("hatate_postcard_final/" + shotId + "_" + System.nanoTime(), texture);
    }

    public long getShotId() {
        return shotId;
    }

    /**
     * Update right-side question text and regenerate the image.
     */
    public void updateQuestion(String newQuestion) {
        if (newQuestion == null || newQuestion.isBlank()) return;
        this.question = newQuestion;
        try {
            PostcardConfig cfg = new PostcardConfig();
            this.result = club.nankai.mc.hatate.postcardlib.PostcardGenerator.generate(
                    baseImage,
                    new PostcardInfo(region, distance, question),
                    cfg
            );
            uploadResultAsTexture();
        } catch (Exception ex) {
            if (minecraft != null && minecraft.player != null) {
                minecraft.player.displayClientMessage(Component.literal("§c更新描述失败: " + ex.getMessage()), false);
            }
        }
    }

    @Override
    protected void init() {
        saveBtn = addRenderableWidget(Button.builder(
                Component.translatable("gui.hatate.postcard.save"),
                b -> save()
        ).bounds(0, 0, BUTTON_W, BUTTON_H).build());

        exitBtn = addRenderableWidget(Button.builder(
                Component.translatable("gui.hatate.postcard.exit"),
                b -> onClose()
        ).bounds(0, 0, BUTTON_W, BUTTON_H).build());
    }

    private void computeLayout() {
        int screenW = width;
        int screenH = height;
        int origW = result.cardWidth();
        int origH = result.cardHeight();

        int sideMargin = Math.max(SIDE_MARGIN_MIN, screenW / 40);
        int topMargin = Math.max(TOP_MARGIN_MIN, screenH / 40);
        int availW = screenW - sideMargin * 2;
        int availH = screenH - topMargin - (GAP_CARD_BUTTONS + BUTTON_H + BOTTOM_MARGIN);
        if (availW < 10) availW = 10;
        if (availH < 10) availH = 10;

        scale = Math.min(availW / (double) origW, availH / (double) origH);
        if (scale <= 0) scale = 0.01;

        frameW = (int) Math.round(origW * scale);
        frameH = (int) Math.round(origH * scale);
        frameX = (screenW - frameW) / 2;
        frameY = topMargin + (availH - frameH) / 2;
        if (frameY < topMargin) frameY = topMargin;

        int buttonY = frameY + frameH + GAP_CARD_BUTTONS;
        if (buttonY + BUTTON_H + BOTTOM_MARGIN > screenH) {
            availH = screenH - topMargin - (GAP_CARD_BUTTONS + BUTTON_H + BOTTOM_MARGIN);
            if (availH < 10) availH = 10;
            scale = Math.min(availW / (double) origW, availH / (double) origH);
            if (scale <= 0) scale = 0.01;
            frameW = (int) Math.round(origW * scale);
            frameH = (int) Math.round(origH * scale);
            frameX = (screenW - frameW) / 2;
            frameY = topMargin + (availH - frameH) / 2;
            if (frameY < topMargin) frameY = topMargin;
            buttonY = frameY + frameH + GAP_CARD_BUTTONS;
        }
        int totalBtnW = BUTTON_W * 2 + BUTTON_GAP;
        int btnX = (screenW - totalBtnW) / 2;
        saveBtn.setX(btnX);
        saveBtn.setY(buttonY);
        exitBtn.setX(btnX + BUTTON_W + BUTTON_GAP);
        exitBtn.setY(buttonY);
    }

    @Override
    public void render(GuiGraphics gg, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(gg, mouseX, mouseY, partialTick);
        computeLayout();

        gg.fill(0, 0, width, height, 0xAA000000);
        gg.fill(frameX - 4, frameY - 4, frameX + frameW + 4, frameY + frameH + 4, 0x44000000);

        gg.blit(
                texId,
                frameX, frameY,
                frameW, frameH,
                0, 0,
                result.cardWidth(), result.cardHeight(),
                result.cardWidth(), result.cardHeight()
        );

        int border = 0xFFFFFFFF;
        gg.fill(frameX - 1, frameY - 1, frameX + frameW + 1, frameY, border);
        gg.fill(frameX - 1, frameY + frameH, frameX + frameW + 1, frameY + frameH + 1, border);
        gg.fill(frameX - 1, frameY - 1, frameX, frameY + frameH + 1, border);
        gg.fill(frameX + frameW, frameY - 1, frameX + frameW + 1, frameY + frameH + 1, border);

        gg.drawString(font, "原图: " + baseScreenshot.getFileName(),
                8, height - 8 - font.lineHeight, 0xCCCCCC, false);

        super.render(gg, mouseX, mouseY, partialTick);
    }

    private void save() {
        Minecraft mc = minecraft;
        if (mc == null) return;
        try {
            File dir = new File(mc.gameDirectory, "screenshots");
            if (!dir.exists()) dir.mkdirs();
            String fname = "postcard_" + OUT_FMT.format(new Date()) + "_" + shotId + ".png";
            File out = new File(dir, fname);
            javax.imageio.ImageIO.write(result.image(), "PNG", out);
            if (mc.player != null) {
                mc.player.displayClientMessage(
                        Component.literal("§a已保存明信片: " + out.getAbsolutePath()), false);
            }
            onClose();
        } catch (IOException ex) {
            if (mc.player != null) {
                mc.player.displayClientMessage(
                        Component.literal("§c保存失败: " + ex.getMessage()), false);
            }
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        super.onClose();
        if (texture != null) texture.close();
        if (nativeImage != null) nativeImage.close();
    }
}

