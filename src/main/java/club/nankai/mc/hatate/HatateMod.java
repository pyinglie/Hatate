package club.nankai.mc.hatate;

import club.nankai.mc.hatate.ai.AIManager;
import club.nankai.mc.hatate.ai.AISecrets;
import club.nankai.mc.hatate.camera.CameraManager;
import club.nankai.mc.hatate.command.AIKeyCommand;
import club.nankai.mc.hatate.command.AIRegionCommand;
import club.nankai.mc.hatate.command.ChatResetCommand;
import club.nankai.mc.hatate.command.PublicModeCommand;
import club.nankai.mc.hatate.config.HatateServerConfig;
import club.nankai.mc.hatate.data.DataManager;
import club.nankai.mc.hatate.data.PlayerModeManager;
import club.nankai.mc.hatate.data.RegionManager;
import club.nankai.mc.hatate.event.*;
import club.nankai.mc.hatate.network.PacketHandler;
import club.nankai.mc.hatate.registry.ModItems;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.slf4j.Logger;

/**
 * Core entry point
 */
@Mod(HatateMod.MOD_ID)
public class HatateMod {

    public static final String MOD_ID = "hatate";
    private static final Logger LOGGER = LogUtils.getLogger();
    private static HatateMod INSTANCE;
    private final DataManager dataManager;
    private final RegionManager regionManager;
    private final PlayerModeManager playerModeManager;
    private final CameraManager cameraManager;
    private final AIManager aiManager;
    private AISecrets aiSecrets;

    public HatateMod(IEventBus modBus, ModContainer modContainer) {
        INSTANCE = this;
        LOGGER.info("Hatate Mod init");

        modContainer.registerConfig(ModConfig.Type.SERVER, HatateServerConfig.SPEC);

        ModItems.register(modBus);
        modBus.addListener((RegisterPayloadHandlersEvent event) -> PacketHandler.register(event));

        this.dataManager = new DataManager();
        this.regionManager = new RegionManager();
        this.playerModeManager = new PlayerModeManager();
        this.cameraManager = new CameraManager();
        this.aiManager = new AIManager(this);
        this.aiSecrets = new AISecrets(); // real load in ServerLifecycleHandler

        // Event / command registration
        NeoForge.EVENT_BUS.register(new ServerLifecycleHandler(this));
        NeoForge.EVENT_BUS.register(new ServerTickHandler(this));
        NeoForge.EVENT_BUS.register(new PlayerTickEvents(this));
        NeoForge.EVENT_BUS.register(new ChatEvents(this));
        NeoForge.EVENT_BUS.register(new CameraEvents());
        NeoForge.EVENT_BUS.register(new AIRegionCommand());
        NeoForge.EVENT_BUS.register(new PublicModeCommand());
        NeoForge.EVENT_BUS.register(new PlayerJoinEvents(this));
        NeoForge.EVENT_BUS.register(new RegionSelectEvents());
        NeoForge.EVENT_BUS.register(new AIKeyCommand());
        NeoForge.EVENT_BUS.register(new ChatResetCommand()); // add chatreset

        LOGGER.info("Hatate Mod initialized.");
    }

    public static HatateMod get() {
        return INSTANCE;
    }

    public static Logger getLogger() {
        return LOGGER;
    }

    public DataManager getDataManager() {
        return dataManager;
    }

    public RegionManager getRegionManager() {
        return regionManager;
    }

    public PlayerModeManager getPlayerModeManager() {
        return playerModeManager;
    }

    public CameraManager getCameraManager() {
        return cameraManager;
    }

    public AIManager getAiManager() {
        return aiManager;
    }

    public AISecrets getAiSecrets() {
        return aiSecrets;
    }

    public void setAiSecrets(AISecrets s) {
        this.aiSecrets = s;
    }

    public void reloadAIConfig() {
        if (aiManager != null) {
            try {
                aiManager.reloadClient();
                LOGGER.info("[Hatate] AI configuration reloaded.");
            } catch (Exception e) {
                LOGGER.error("[Hatate] Failed to reload AI configuration: " + e.getMessage());
            }
        }
    }
}