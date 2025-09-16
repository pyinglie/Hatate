package club.nankai.mc.hatate.data;

import club.nankai.mc.hatate.config.HatateServerConfig;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Stores player chat mode: true=public / false=private
 */
public class PlayerModeManager {

    private final Map<UUID, Boolean> modes = new ConcurrentHashMap<>();

    public boolean isPublic(UUID uuid) {
        return modes.getOrDefault(uuid, HatateServerConfig.DEFAULT_PUBLIC_MODE.get());
    }

    public void setPublic(UUID uuid, boolean value) {
        modes.put(uuid, value);
    }

    public boolean toggle(UUID uuid) {
        boolean newVal = !isPublic(uuid);
        modes.put(uuid, newVal);
        return newVal;
    }

    public Map<UUID, Boolean> snapshot() {
        return new ConcurrentHashMap<>(modes);
    }

    public void load(Map<UUID, Boolean> loaded) {
        modes.clear();
        if (loaded != null) {
            modes.putAll(loaded);
        }
    }
}