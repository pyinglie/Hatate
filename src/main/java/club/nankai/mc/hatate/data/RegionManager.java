package club.nankai.mc.hatate.data;

import club.nankai.mc.hatate.HatateMod;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Region storage and enter detection.
 * Note: when creating a region, if the player is already inside it, the region-enter AI
 * will be triggered immediately.
 */
public class RegionManager {

    private final Map<String, Region> regions = new ConcurrentHashMap<>();
    private final Map<UUID, RegionSelection> selections = new ConcurrentHashMap<>();
    private final Map<UUID, BlockPos> lastBlockPos = new ConcurrentHashMap<>();
    private final Map<UUID, String> currentRegion = new ConcurrentHashMap<>();
    private final Map<UUID, Map<String, Long>> enterCooldowns = new ConcurrentHashMap<>();

    public Collection<Region> getAllRegions() {
        return Collections.unmodifiableCollection(regions.values());
    }

    public Region get(String name) {
        return regions.get(name.toLowerCase());
    }

    public boolean createRegion(ServerPlayer player, String name) {
        RegionSelection sel = selections.get(player.getUUID());
        if (sel == null || !sel.isComplete()) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal("§c未选择两个点 (pos1 / pos2)"));
            return false;
        }
        String key = name.toLowerCase();
        if (regions.containsKey(key)) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal("§c区域已存在: " + name));
            return false;
        }
        Region region = new Region(name, player.serverLevel().dimension(), sel.getPos1(), sel.getPos2(), player.getGameProfile().getName());
        regions.put(key, region);
        player.sendSystemMessage(net.minecraft.network.chat.Component.literal("§a创建区域: " + name + " 体积=" + region.volume()));

        // Immediately check whether the player is inside the newly created region; if so, trigger the AI enter event
        if (region.contains(player.serverLevel().dimension(), player.blockPosition())) {
            currentRegion.put(player.getUUID(), region.getName());
            recordEnter(player.getUUID(), region.getName());
            HatateMod.get().getAiManager().onRegionEnter(player, region);
        }

        return true;
    }

    public void setPos(ServerPlayer player, boolean first) {
        setPos(player, first, player.blockPosition());
    }

    public void setPos(ServerPlayer player, boolean first, BlockPos explicit) {
        RegionSelection sel = selections.computeIfAbsent(player.getUUID(), u -> new RegionSelection());
        if (first) sel.setPos1(explicit);
        else sel.setPos2(explicit);
    }

    public RegionSelection getSelection(UUID pid) {
        return selections.get(pid);
    }

    public void loadRegions(Map<String, Region> loaded) {
        regions.clear();
        if (loaded != null) loaded.forEach((k, v) -> regions.put(k.toLowerCase(), v));
        HatateMod.getLogger().info("[Hatate] Regions loaded: " + regions.size());
    }

    public Map<String, Region> snapshotRegions() {
        return new HashMap<>(regions);
    }

    public void loadCooldowns(Map<UUID, Map<String, Long>> data) {
        enterCooldowns.clear();
        if (data != null) data.forEach((u, m) -> enterCooldowns.put(u, new ConcurrentHashMap<>(m)));
        HatateMod.getLogger().info("[Hatate] Region cooldown entries: " + enterCooldowns.size());
    }

    public Map<UUID, Map<String, Long>> snapshotCooldowns() {
        Map<UUID, Map<String, Long>> copy = new HashMap<>();
        enterCooldowns.forEach((u, m) -> copy.put(u, new HashMap<>(m)));
        return copy;
    }

    public void handlePlayerTick(ServerPlayer player) {
        BlockPos now = player.blockPosition();
        BlockPos last = lastBlockPos.get(player.getUUID());
        if (last != null && last.equals(now)) return;
        lastBlockPos.put(player.getUUID(), now);

        ResourceKey<Level> dim = player.serverLevel().dimension();
        Region inside = findContaining(dim, now);
        String prev = currentRegion.get(player.getUUID());
        if (inside != null) {
            if (!inside.getName().equalsIgnoreCase(prev)) {
                if (!isOnCooldown(player.getUUID(), inside.getName())) {
                    recordEnter(player.getUUID(), inside.getName());
                    currentRegion.put(player.getUUID(), inside.getName());
                    HatateMod.get().getAiManager().onRegionEnter(player, inside);
                } else {
                    currentRegion.put(player.getUUID(), inside.getName());
                }
            }
        } else {
            if (prev != null) currentRegion.remove(player.getUUID());
        }
    }

    public Region findContaining(ResourceKey<Level> dim, BlockPos p) {
        for (Region r : regions.values()) {
            if (r.contains(dim, p)) return r;
        }
        return null;
    }

    public boolean isOnCooldown(UUID player, String regionName) {
        if (!club.nankai.mc.hatate.config.HatateServerConfig.ENABLE_REGION_COOLDOWN.get()) return false;
        Map<String, Long> map = enterCooldowns.get(player);
        if (map == null) return false;
        Long last = map.get(regionName.toLowerCase());
        if (last == null) return false;
        long cdMillis = club.nankai.mc.hatate.config.HatateServerConfig.REGION_ENTER_COOLDOWN_SECONDS.get() * 1000L;
        return System.currentTimeMillis() - last < cdMillis;
    }

    public void recordEnter(UUID player, String region) {
        enterCooldowns.computeIfAbsent(player, u -> new ConcurrentHashMap<>())
                .put(region.toLowerCase(), System.currentTimeMillis());
    }

    public int cleanup(long cdMillis) {
        long now = System.currentTimeMillis();
        int removed = 0;
        Iterator<Map.Entry<UUID, Map<String, Long>>> it = enterCooldowns.entrySet().iterator();
        while (it.hasNext()) {
            Map<String, Long> inner = it.next().getValue();
            inner.entrySet().removeIf(e -> now - e.getValue() > cdMillis * 2);
            if (inner.isEmpty()) {
                it.remove();
                removed++;
            }
        }
        return removed;
    }
}