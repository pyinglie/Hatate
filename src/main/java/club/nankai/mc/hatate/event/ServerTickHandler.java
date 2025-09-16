package club.nankai.mc.hatate.event;

import club.nankai.mc.hatate.HatateMod;
import club.nankai.mc.hatate.config.HatateServerConfig;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Periodic save & cleanup.
 */
public class ServerTickHandler {
    private static final long SAVE_INTERVAL = 20L * 60L * 5L;
    private final HatateMod mod;
    private long ticks = 0;

    public ServerTickHandler(HatateMod mod) {
        this.mod = mod;
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post e) {
        ticks++;
        if (ticks % SAVE_INTERVAL == 0) {
            HatateMod.getLogger().info("[Hatate] Auto-save");
            mod.getDataManager().saveRegions(mod.getRegionManager().snapshotRegions());
            mod.getDataManager().savePlayerModes(mod.getPlayerModeManager().snapshot());
            mod.getDataManager().saveRegionCooldowns(mod.getRegionManager().snapshotCooldowns());
        }
        if (ticks % (20L * 60L * 10L) == 0) { // every 10m cleanup
            long cdMillis = HatateServerConfig.REGION_ENTER_COOLDOWN_SECONDS.get() * 1000L;
            int cleaned = mod.getRegionManager().cleanup(cdMillis);
            if (cleaned > 0) {
                HatateMod.getLogger().info("[Hatate] Cleaned empty cooldown maps: " + cleaned);
            }
        }
    }
}