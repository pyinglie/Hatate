package club.nankai.mc.hatate.camera;

import club.nankai.mc.hatate.HatateMod;
import club.nankai.mc.hatate.config.HatateServerConfig;
import club.nankai.mc.hatate.data.Region;
import club.nankai.mc.hatate.network.packet.OpenPostcardPacket;
import club.nankai.mc.hatate.network.packet.SyncCameraStatePacket;
import club.nankai.mc.hatate.network.packet.UpdatePostcardQuestionPacket;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentSkipListSet;

/**
 * Changes:
 * - Immediately send OpenPostcardPacket (question="(description generating...)") to trigger a screenshot
 * - After AI generates the description, update the text via UpdatePostcardQuestionPacket
 */
public class CameraManager {

    private final Map<UUID, Integer> zoomLevels = new ConcurrentHashMap<>();
    private final Set<UUID> viewfinderPlayers = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Map<String, Long>> shotCooldowns = new ConcurrentHashMap<>();
    private final Set<UUID> pendingZoomReset = new ConcurrentSkipListSet<>();

    public boolean isInViewfinder(UUID player) {
        return viewfinderPlayers.contains(player);
    }

    public int getZoom(UUID player) {
        return zoomLevels.getOrDefault(player, 0);
    }

    public void reset(ServerPlayer sp) {
        UUID id = sp.getUUID();
        viewfinderPlayers.remove(id);
        zoomLevels.put(id, 0);
        pendingZoomReset.remove(id);
        syncState(sp);
    }

    public void resetZoom(ServerPlayer sp, boolean keepViewfinder) {
        if (!keepViewfinder) {
            reset(sp);
        } else {
            zoomLevels.put(sp.getUUID(), 0);
            pendingZoomReset.remove(sp.getUUID());
            syncState(sp);
            if (isInViewfinder(sp.getUUID())) sp.displayClientMessage(Component.literal("§dZoom x1"), true);
        }
    }

    public void handleRightClick(ServerPlayer player) {
        UUID id = player.getUUID();
        int maxZoom = HatateServerConfig.CAMERA_ZOOM_LEVEL_COUNT.get();
        if (!isInViewfinder(id)) {
            viewfinderPlayers.add(id);
            zoomLevels.put(id, 0);
            player.displayClientMessage(Component.literal("§dZoom x1"), true);
        } else {
            int current = getZoom(id);
            if (current < maxZoom - 1) {
                zoomLevels.put(id, current + 1);
                player.displayClientMessage(Component.literal("§dZoom x" + (current + 2)), true);
            } else {
                viewfinderPlayers.remove(id);
                zoomLevels.put(id, 0);
            }
        }
        syncState(player);
    }

    public void tickHoldingCamera(ServerPlayer player) {
        if (!isInViewfinder(player.getUUID())) return;
        RegionDetected rd = detectRegionAlongRay(player, HatateServerConfig.CAMERA_MAX_DETECT_DISTANCE.get());
        sendHud(player, rd);
    }

    private void sendHud(ServerPlayer player, RegionDetected rd) {
        if (!isInViewfinder(player.getUUID())) return;
        String regionName = rd.region != null ? rd.region.getName() : "";
        StringBuilder sb = new StringBuilder("§4● §fREC §a").append(regionName);
        if (rd.region != null) {
            sb.append(" §fDist§e").append(String.format(Locale.ROOT, "%.1f", rd.distance)).append("m");
        }
        sb.append(" §d").append("x").append(getZoom(player.getUUID()) + 1);
        player.displayClientMessage(Component.literal(sb.toString()), true);
    }

    public void handleLeftClick(ServerPlayer player) {
        if (!isInViewfinder(player.getUUID())) return;
        RegionDetected rd = detectRegionAlongRay(player, HatateServerConfig.CAMERA_MAX_DETECT_DISTANCE.get());

        long shotId = System.currentTimeMillis();
        saveMeta(player, rd, shotId);

        Region region = rd.region;
        double dist = region != null ? rd.distance : -1D;
        String fallbackQuestion = region != null ? region.getQuestion() : "";
        if (fallbackQuestion == null) fallbackQuestion = "";

        boolean commentaryCooldown = region != null && !canShootRegion(player.getUUID(), region.getName());
        boolean aiConfigured = HatateMod.get().getAiManager().isConfigured();

        // 1. Send placeholder postcard immediately (triggers client screenshot)
        String initialQuestion = "这里是像素南开的一个角落……";
        if (!fallbackQuestion.isBlank()) {
            // If the region has a bound question, show it first and overwrite later when a descriptive output is available
            initialQuestion = fallbackQuestion;
        }
        OpenPostcardPacket.send(player, shotId, region != null ? region.getName() : "", dist, initialQuestion);

        // 2. Start async description generation (if region exists and AI is available)
        if (region != null && aiConfigured) {
            String finalFallbackQuestion = fallbackQuestion;
            HatateMod.get().getAiManager().describeRegion(region, player).whenComplete((desc, err) -> {
                player.server.execute(() -> {
                    String finalDesc = (desc != null && !desc.isBlank()) ? desc.trim() :
                            (!finalFallbackQuestion.isBlank() ? finalFallbackQuestion : "(no description)");
                    UpdatePostcardQuestionPacket.send(player, shotId, finalDesc);
                });
            });
        } else {
            player.server.execute(() -> {
                String finalDesc = "这里是像素南开的一个角落……";
                UpdatePostcardQuestionPacket.send(player, shotId, finalDesc);
            });
        }

        // 3. Commentary logic remains (skip if on cooldown)
        if (region != null && aiConfigured && !commentaryCooldown && HatateServerConfig.CAMERA_AI_ENABLED.get()) {
            recordShot(player.getUUID(), region.getName());
            HatateMod.get().getAiManager().onCameraShot(player, region, rd.distance, "shot_" + shotId + ".meta");
        } else if (commentaryCooldown) {
            player.sendSystemMessage(Component.literal("§7Commentary on cooldown; only screenshot generated"));
        }

        // 4. Zoom reset delay
        if (HatateServerConfig.CAMERA_RESET_ZOOM_AFTER_SHOT.get()) {
            pendingZoomReset.add(player.getUUID());
        }
    }

    public void onClientAck(ServerPlayer player) {
        if (pendingZoomReset.remove(player.getUUID())) {
            resetZoom(player, true);
        }
    }

    private RegionDetected detectRegionAlongRay(ServerPlayer player, double maxDist) {
        Vec3 origin = player.getEyePosition();
        Vec3 dir = player.getLookAngle().normalize();
        String dim = player.serverLevel().dimension().location().toString();
        Region bestRegion = null;
        double bestDist = maxDist + 1;

        for (Region r : HatateMod.get().getRegionManager().getAllRegions()) {
            if (!r.getDimension().equals(dim)) continue;
            AABB box = new AABB(r.getMinX(), r.getMinY(), r.getMinZ(),
                    r.getMaxX() + 1, r.getMaxY() + 1, r.getMaxZ() + 1);
            if (box.contains(origin)) {
                bestRegion = r;
                bestDist = 0;
                break;
            }
            double t = rayAabb(origin, dir, box, maxDist);
            if (t >= 0 && t < bestDist) {
                bestDist = t;
                bestRegion = r;
            }
        }
        if (bestRegion == null) return new RegionDetected(null, maxDist);
        return new RegionDetected(bestRegion, bestDist);
    }

    private double rayAabb(Vec3 o, Vec3 d, AABB box, double maxDist) {
        double tmin = 0, tmax = maxDist;
        for (int axis = 0; axis < 3; axis++) {
            double origin = axis == 0 ? o.x : axis == 1 ? o.y : o.z;
            double dir = axis == 0 ? d.x : axis == 1 ? d.y : d.z;
            double min = axis == 0 ? box.minX : axis == 1 ? box.minY : box.minZ;
            double max = axis == 0 ? box.maxX : axis == 1 ? box.maxY : box.maxZ;
            if (Math.abs(dir) < 1e-7) {
                if (origin < min || origin > max) return -1;
            } else {
                double inv = 1.0 / dir;
                double t1 = (min - origin) * inv;
                double t2 = (max - origin) * inv;
                if (t1 > t2) {
                    double tmp = t1;
                    t1 = t2;
                    t2 = tmp;
                }
                if (t1 > tmin) tmin = t1;
                if (t2 < tmax) tmax = t2;
                if (tmax < tmin) return -1;
            }
        }
        if (tmin < 0) tmin = tmax;
        if (tmin < 0 || tmin > maxDist) return -1;
        return tmin;
    }

    private void saveMeta(ServerPlayer player, RegionDetected rd, long shotId) {
        try {
            Path base = HatateMod.get().getDataManager().getBaseDir().resolve("camera_shots");
            Files.createDirectories(base);
            Path f = base.resolve("shot_" + shotId + ".meta");
            String content = "id=" + shotId +
                    "\nplayer=" + player.getName().getString() +
                    "\nregion=" + (rd.region != null ? rd.region.getName() : "") +
                    "\nquestion=" + (rd.region != null ? rd.region.getQuestion().replace("\n", " ") : "") +
                    "\ndistance=" + rd.distance +
                    "\ntime=" + new Date();
            Files.writeString(f, content, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
        } catch (Exception ignored) {
        }
    }

    /* ===== Cooldown ===== */
    public boolean canShootRegion(UUID player, String region) {
        long cdSec = HatateServerConfig.CAMERA_AI_COOLDOWN_SECONDS.get();
        if (cdSec <= 0) return true;
        Map<String, Long> inner = shotCooldowns.get(player);
        if (inner == null) return true;
        Long last = inner.get(region.toLowerCase());
        if (last == null) return true;
        return System.currentTimeMillis() - last >= cdSec * 1000L;
    }

    public void recordShot(UUID player, String region) {
        shotCooldowns.computeIfAbsent(player, k -> new ConcurrentHashMap<>())
                .put(region.toLowerCase(), System.currentTimeMillis());
    }

    public void loadShotCooldowns(Map<UUID, Map<String, Long>> data) {
        shotCooldowns.clear();
        if (data != null) data.forEach((u, m) -> shotCooldowns.put(u, new ConcurrentHashMap<>(m)));
    }

    public Map<UUID, Map<String, Long>> snapshotShotCooldowns() {
        Map<UUID, Map<String, Long>> copy = new HashMap<>();
        shotCooldowns.forEach((u, m) -> copy.put(u, new HashMap<>(m)));
        return copy;
    }

    private void syncState(ServerPlayer sp) {
        SyncCameraStatePacket.send(sp, isInViewfinder(sp.getUUID()), getZoom(sp.getUUID()));
    }

    /* -------- Region detection and other logic unchanged -------- */
    private record RegionDetected(Region region, double distance) {
    }
}