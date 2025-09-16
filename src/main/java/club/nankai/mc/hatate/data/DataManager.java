package club.nankai.mc.hatate.data;

import club.nankai.mc.hatate.HatateMod;
import club.nankai.mc.hatate.ai.AISecrets;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.neoforged.fml.loading.FMLPaths;

import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Updated DataManager: adds ai_secrets.json persistence.
 */
public class DataManager {

    private final Path baseDir;
    private final Path regionsFile;
    private final Path playerModesFile;
    private final Path playerRegionCooldownsFile;
    private final Path playerCameraCooldownsFile;
    private final Path aiSecretsFile;

    private final Gson gson;

    public DataManager() {
        this.baseDir = FMLPaths.GAMEDIR.get().resolve("hatate_data");
        this.regionsFile = baseDir.resolve("regions.json");
        this.playerModesFile = baseDir.resolve("player_modes.json");
        this.playerRegionCooldownsFile = baseDir.resolve("player_region_cooldowns.json");
        this.playerCameraCooldownsFile = baseDir.resolve("player_camera_cooldowns.json");
        this.aiSecretsFile = baseDir.resolve("ai_secrets.json");
        this.gson = new GsonBuilder().setPrettyPrinting().serializeNulls().create();
    }

    public Path getBaseDir() {
        return baseDir;
    }

    private void ensureDir() throws java.io.IOException {
        if (!Files.exists(baseDir)) Files.createDirectories(baseDir);
    }

    /* ========== LOAD ========== */

    public Map<String, Region> loadRegions() {
        return readJson(regionsFile, new TypeToken<Map<String, Region>>() {
        }.getType(), new HashMap<>());
    }

    public Map<UUID, Boolean> loadPlayerModes() {
        Map<String, Boolean> raw = readJson(playerModesFile, new TypeToken<Map<String, Boolean>>() {
        }.getType(), new HashMap<>());
        Map<UUID, Boolean> r = new HashMap<>();
        raw.forEach((k, v) -> {
            try {
                r.put(UUID.fromString(k), v);
            } catch (Exception ignored) {
            }
        });
        return r;
    }

    public Map<UUID, Map<String, Long>> loadRegionCooldowns() {
        Map<String, Map<String, Long>> raw = readJson(playerRegionCooldownsFile, new TypeToken<Map<String, Map<String, Long>>>() {
        }.getType(), new HashMap<>());
        Map<UUID, Map<String, Long>> r = new HashMap<>();
        raw.forEach((k, v) -> {
            try {
                r.put(UUID.fromString(k), new HashMap<>(v));
            } catch (Exception ignored) {
            }
        });
        return r;
    }

    public Map<UUID, Map<String, Long>> loadCameraCooldowns() {
        Map<String, Map<String, Long>> raw = readJson(playerCameraCooldownsFile, new TypeToken<Map<String, Map<String, Long>>>() {
        }.getType(), new HashMap<>());
        Map<UUID, Map<String, Long>> r = new HashMap<>();
        raw.forEach((k, v) -> {
            try {
                r.put(UUID.fromString(k), new HashMap<>(v));
            } catch (Exception ignored) {
            }
        });
        return r;
    }

    public AISecrets loadAISecrets() {
        AISecrets s = readJson(aiSecretsFile, AISecrets.class, new AISecrets());
        return s == null ? new AISecrets() : s;
    }

    private <T> T readJson(Path path, Type type, T defVal) {
        if (!Files.exists(path)) return defVal;
        try (Reader r = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            T val = gson.fromJson(r, type);
            return val == null ? defVal : val;
        } catch (Exception e) {
            HatateMod.getLogger().error("Read failed {}: {}", path.getFileName(), e.getMessage());
            return defVal;
        }
    }

    private <T> T readJson(Path path, Class<T> cls, T defVal) {
        if (!Files.exists(path)) return defVal;
        try (Reader r = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            T val = gson.fromJson(r, cls);
            return val == null ? defVal : val;
        } catch (Exception e) {
            HatateMod.getLogger().error("Read failed {}: {}", path.getFileName(), e.getMessage());
            return defVal;
        }
    }

    /* ========== SAVE ========== */

    public void saveRegions(Map<String, Region> data) {
        writeJson(regionsFile, data);
    }

    public void savePlayerModes(Map<UUID, Boolean> modes) {
        Map<String, Boolean> raw = new LinkedHashMap<>();
        modes.forEach((k, v) -> raw.put(k.toString(), v));
        writeJson(playerModesFile, raw);
    }

    public void saveRegionCooldowns(Map<UUID, Map<String, Long>> cooldowns) {
        Map<String, Map<String, Long>> raw = new LinkedHashMap<>();
        cooldowns.forEach((k, v) -> raw.put(k.toString(), new LinkedHashMap<>(v)));
        writeJson(playerRegionCooldownsFile, raw);
    }

    public void saveCameraCooldowns(Map<UUID, Map<String, Long>> cooldowns) {
        Map<String, Map<String, Long>> raw = new LinkedHashMap<>();
        cooldowns.forEach((k, v) -> raw.put(k.toString(), new LinkedHashMap<>(v)));
        writeJson(playerCameraCooldownsFile, raw);
    }

    public void saveAISecrets(AISecrets secrets) {
        writeJson(aiSecretsFile, secrets);
    }

    private void writeJson(Path path, Object data) {
        try {
            ensureDir();
            if (Files.exists(path)) {
                Path bak = path.resolveSibling(path.getFileName().toString() + ".bak");
                try {
                    Files.copy(path, bak, StandardCopyOption.REPLACE_EXISTING);
                } catch (Exception ignored) {
                }
            }
            try (Writer w = Files.newBufferedWriter(path, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)) {
                gson.toJson(data, w);
            }
        } catch (Exception e) {
            HatateMod.getLogger().error("Write failed {}: {}", path.getFileName(), e.getMessage());
        }
    }
}