package club.nankai.mc.hatate.client.postcard;

import club.nankai.mc.hatate.HatateMod;
import club.nankai.mc.hatate.client.screen.PostcardScreen;
import club.nankai.mc.hatate.network.packet.ClientScreenshotAckPacket;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.CompletableFuture;

/**
 * Refactor: composeAndOpen no longer builds PostcardResult + Screen directly,
 * instead calls PostcardScreen.create (which supports regeneration). Other logic unchanged.
 */
@EventBusSubscriber(modid = HatateMod.MOD_ID, value = Dist.CLIENT)
public class PostcardService {

    private static final int REQUIRED_STAGE_COUNT = 5;
    private static final boolean DEBUG_LOG = false;
    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss");
    private static Phase phase = Phase.IDLE;
    private static long shotId;
    private static String region;
    private static double distance;
    private static String question;

    private static boolean originalHide;
    private static int stageStableCount = 0;
    private static CompletableFuture<Path> captureFuture;

    public static void requestOpen(long sid, String reg, double dist, String q) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) return;
        if (phase != Phase.IDLE) return;

        shotId = sid;
        region = reg == null ? "" : reg;
        distance = dist;
        question = q == null ? "" : q;

        Options opt = mc.options;
        originalHide = opt.hideGui;
        opt.hideGui = true;

        phase = Phase.PREP_HIDE;
        stageStableCount = 0;
    }

    @SubscribeEvent
    public static void onGuiPost(RenderGuiEvent.Post e) {
        if (phase == Phase.IDLE) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            failAndRestore(mc, "no player/level");
            return;
        }
        switch (phase) {
            case PREP_HIDE -> phase = Phase.WAIT_STAGE;
            case CAPTURE_WAIT -> {
                if (captureFuture != null && captureFuture.isDone()) {
                    try {
                        Path f = captureFuture.get();
                        mc.options.hideGui = originalHide;
                        if (f == null || !Files.exists(f)) throw new IOException("file missing");
                        composeAndOpen(mc, f);
                    } catch (Exception ex) {
                        HatateMod.getLogger().warn("[PostcardService] capture failed: " + ex.getMessage());
                    } finally {
                        phase = Phase.IDLE;
                    }
                }
            }
            default -> {
            }
        }
    }

    public static boolean internalNeedsStageCapture() {
        return phase == Phase.WAIT_STAGE;
    }

    public static synchronized void internalOnFinalStage() {
        if (phase != Phase.WAIT_STAGE) return;
        stageStableCount++;
        if (stageStableCount >= REQUIRED_STAGE_COUNT) {
            phase = Phase.CAPTURE_ENQUEUE;
            enqueueCapture(Minecraft.getInstance());
            phase = Phase.CAPTURE_WAIT;
        }
    }

    private static void enqueueCapture(Minecraft mc) {
        if (mc == null) {
            failAndRestore(null, "mc null");
            return;
        }
        RenderTarget rt = mc.getMainRenderTarget();
        Path dir = mc.gameDirectory.toPath().resolve("screenshots");
        try {
            Files.createDirectories(dir);
        } catch (Exception ignored) {
        }

        CompletableFuture<Path> vanilla = tryVanilla(rt, dir);
        if (vanilla != null) {
            captureFuture = vanilla;
            return;
        }

        CompletableFuture<Path> cf = new CompletableFuture<>();
        RenderSystem.recordRenderCall(() -> {
            try {
                Path out = uniqueScreenshotPath(dir);
                safeResolve(rt);
                com.mojang.blaze3d.platform.NativeImage img =
                        new com.mojang.blaze3d.platform.NativeImage(rt.width, rt.height, false);
                rt.bindRead();
                RenderSystem.bindTexture(rt.getColorTextureId());
                img.downloadTexture(0, false);
                img.flipY();
                img.writeToFile(out.toFile());
                img.close();
                cf.complete(out);
            } catch (Throwable t) {
                cf.completeExceptionally(t);
            }
        });
        captureFuture = cf;
    }

    private static CompletableFuture<Path> tryVanilla(RenderTarget rt, Path dir) {
        try {
            Class<?> sc = Class.forName("net.minecraft.client.Screenshot");
            for (Method m : sc.getDeclaredMethods()) {
                if (!java.lang.reflect.Modifier.isStatic(m.getModifiers())) continue;
                Class<?>[] ps = m.getParameterTypes();
                if (ps.length == 2 && ps[0] == Path.class) {
                    m.setAccessible(true);
                    Object r = m.invoke(null, dir, rt);
                    if (r instanceof CompletableFuture<?> cf) {
                        return cf.thenApply(obj -> extractPath(obj, dir));
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static Path extractPath(Object obj, Path dir) {
        if (obj instanceof Path p) return p;
        try {
            for (String f : new String[]{"file", "path", "resultFile", "savedFile"}) {
                var fld = obj.getClass().getDeclaredField(f);
                fld.setAccessible(true);
                Object v = fld.get(obj);
                if (v instanceof Path p) return p;
                if (v instanceof java.io.File f2) return f2.toPath();
            }
        } catch (Throwable ignored) {
        }
        Path guess = dir.resolve(TS_FMT.format(LocalDateTime.now()) + ".png");
        return Files.exists(guess) ? guess : null;
    }

    private static void safeResolve(RenderTarget rt) {
        try {
            Method m = rt.getClass().getMethod("resolve");
            m.setAccessible(true);
            m.invoke(rt);
        } catch (Throwable ignored) {
        }
    }

    private static void composeAndOpen(Minecraft mc, Path file) throws IOException {
        // Use the new factory to create a Screen that supports dynamic updates
        PostcardScreen screen = PostcardScreen.create(shotId, file, region, distance, question);
        mc.execute(() -> {
            mc.setScreen(screen);
            if (mc.getConnection() != null) {
                mc.getConnection().send(new ClientScreenshotAckPacket());
            }
        });
    }

    private static Path uniqueScreenshotPath(Path dir) {
        Path p = dir.resolve(TS_FMT.format(LocalDateTime.now()) + ".png");
        int i = 1;
        while (Files.exists(p)) {
            p = dir.resolve(TS_FMT.format(LocalDateTime.now()) + "_" + i + ".png");
            i++;
        }
        return p;
    }

    private static void failAndRestore(Minecraft mc, String reason) {
        HatateMod.getLogger().warn("[PostcardService] abort: " + reason);
        if (mc != null) mc.options.hideGui = originalHide;
        phase = Phase.IDLE;
    }

    private enum Phase {IDLE, PREP_HIDE, WAIT_STAGE, CAPTURE_ENQUEUE, CAPTURE_WAIT}
}