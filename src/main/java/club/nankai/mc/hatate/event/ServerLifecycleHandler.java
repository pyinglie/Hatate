package club.nankai.mc.hatate.event;

import club.nankai.mc.hatate.HatateMod;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

/**
 * Load & save data on server lifecycle.
 */
public class ServerLifecycleHandler {

    private final HatateMod mod;

    public ServerLifecycleHandler(HatateMod mod) {
        this.mod = mod;
    }

    @SubscribeEvent
    public void onServerStarted(ServerStartedEvent e) {
        HatateMod.getLogger().info("[Hatate] Loading persisted data...");
        var dm = mod.getDataManager();
        mod.getRegionManager().loadRegions(dm.loadRegions());
        mod.getPlayerModeManager().load(dm.loadPlayerModes());
        mod.getRegionManager().loadCooldowns(dm.loadRegionCooldowns());
        mod.getCameraManager().loadShotCooldowns(dm.loadCameraCooldowns());

        // Load secrets (server-only)
        var secrets = dm.loadAISecrets();
        mod.setAiSecrets(secrets);
        HatateMod.getLogger().info("[Hatate] AI secrets loaded (OpenAI=" +
                (secrets.getOpenaiKey().isBlank() ? "none" : "present") +
                ", Coze=" + (secrets.getCozeToken().isBlank() ? "none" : "present") + ")");

        HatateMod.getLogger().info("[Hatate] Initializing AI client...");
        try {
            mod.getAiManager().initializeClient();
        } catch (Exception ex) {
            HatateMod.getLogger().warn("[Hatate] Failed to initialize AI client: " + ex.getMessage());
        }
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent e) {
        HatateMod.getLogger().info("[Hatate] Saving data...");
        saveAll();
        mod.getAiManager().shutdown();
    }

    private void saveAll() {
        var dm = mod.getDataManager();
        dm.saveRegions(mod.getRegionManager().snapshotRegions());
        dm.savePlayerModes(mod.getPlayerModeManager().snapshot());
        dm.saveRegionCooldowns(mod.getRegionManager().snapshotCooldowns());
        dm.saveCameraCooldowns(mod.getCameraManager().snapshotShotCooldowns());
        dm.saveAISecrets(mod.getAiSecrets());
    }
}