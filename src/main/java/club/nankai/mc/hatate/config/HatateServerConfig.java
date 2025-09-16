package club.nankai.mc.hatate.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Expanded config including region postcard build description prompt.
 */
public class HatateServerConfig {

    public static final ModConfigSpec SPEC;

    // Chat & Modes
    public static final ModConfigSpec.ConfigValue<String> CHAT_TRIGGER_KEYWORD;
    public static final ModConfigSpec.ConfigValue<Boolean> DEFAULT_PUBLIC_MODE;
    public static final ModConfigSpec.ConfigValue<Boolean> CHAT_PUBLIC_REPLY_BROADCAST;
    public static final ModConfigSpec.ConfigValue<Integer> CHAT_RATE_PER_PLAYER_PER_MINUTE;
    public static final ModConfigSpec.ConfigValue<Integer> CHAT_RATE_GLOBAL_PER_MINUTE;

    // AI provider / OpenAI
    public static final ModConfigSpec.ConfigValue<String> AI_PROVIDER;
    public static final ModConfigSpec.ConfigValue<Integer> AI_MAX_CONCURRENT;
    public static final ModConfigSpec.ConfigValue<Integer> AI_TIMEOUT_SECONDS;
    public static final ModConfigSpec.ConfigValue<String> PROMPT_SYSTEM_CHAT;
    public static final ModConfigSpec.ConfigValue<String> PROMPT_REGION_ENTER;
    public static final ModConfigSpec.ConfigValue<String> PROMPT_CAMERA_SHOT;
    public static final ModConfigSpec.ConfigValue<String> PROMPT_PLAYER_JOIN;
    public static final ModConfigSpec.ConfigValue<String> PROMPT_REGION_BUILD_DESC; // New: postcard region/building description prompt

    public static final ModConfigSpec.ConfigValue<String> OPENAI_BASE_URL;
    public static final ModConfigSpec.ConfigValue<String> OPENAI_API_KEY;
    public static final ModConfigSpec.ConfigValue<String> OPENAI_MODEL;
    public static final ModConfigSpec.ConfigValue<Integer> OPENAI_MAX_TOKENS;
    public static final ModConfigSpec.ConfigValue<Double> OPENAI_TEMPERATURE;

    // Coze
    public static final ModConfigSpec.ConfigValue<String> COZE_BASE_URL;
    public static final ModConfigSpec.ConfigValue<String> COZE_TOKEN;
    public static final ModConfigSpec.ConfigValue<String> COZE_BOT_ID;
    public static final ModConfigSpec.ConfigValue<String> COZE_USER_ID;

    // Regions
    public static final ModConfigSpec.ConfigValue<Boolean> ENABLE_REGION_COOLDOWN;
    public static final ModConfigSpec.ConfigValue<Integer> REGION_ENTER_COOLDOWN_SECONDS;
    public static final ModConfigSpec.ConfigValue<Boolean> REGION_AI_ENABLED;

    // Camera
    public static final ModConfigSpec.ConfigValue<Boolean> CAMERA_AI_ENABLED;
    public static final ModConfigSpec.ConfigValue<Integer> CAMERA_AI_COOLDOWN_SECONDS;
    public static final ModConfigSpec.ConfigValue<Double> CAMERA_MAX_DETECT_DISTANCE;
    public static final ModConfigSpec.ConfigValue<Integer> CAMERA_ZOOM_LEVEL_COUNT;
    public static final ModConfigSpec.ConfigValue<Boolean> CAMERA_RESET_ZOOM_AFTER_SHOT;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();

        b.push("chat");
        CHAT_TRIGGER_KEYWORD = b.define("trigger_keyword", "南姬");
        DEFAULT_PUBLIC_MODE = b.define("default_public_mode", false);
        CHAT_PUBLIC_REPLY_BROADCAST = b.comment("If true, AI reply in public mode is broadcast to all")
                .define("public_reply_broadcast", false);
        CHAT_RATE_PER_PLAYER_PER_MINUTE = b.comment("Per player AI requests per minute (0=unlimited)")
                .defineInRange("rate_per_player_per_minute", 6, 0, 1000);
        CHAT_RATE_GLOBAL_PER_MINUTE = b.comment("Global AI requests per minute (0=unlimited)")
                .defineInRange("rate_global_per_minute", 60, 0, 10000);
        b.pop();

        b.push("ai");
        AI_PROVIDER = b.comment("openai / coze").define("provider", "openai");
        AI_MAX_CONCURRENT = b.defineInRange("max_concurrent", 4, 1, 100);
        AI_TIMEOUT_SECONDS = b.defineInRange("timeout_seconds", 15, 1, 120);
        PROMPT_SYSTEM_CHAT = b.define("prompt_system_chat", "你是南姬，一个友好可爱的 Minecraft 助手，请用中文简洁回答。");
        PROMPT_REGION_ENTER = b.define("prompt_region_enter", "玩家 {player} 进入了区域 {region}，请做一个简短中文介绍。");
        PROMPT_CAMERA_SHOT = b.define("prompt_camera_shot", "玩家 {player} 拍摄了区域 {region} (距 {distance}m)，文件 {filename} 时间 {time}，请用中文描述与摄影点评。");
        PROMPT_PLAYER_JOIN = b.define("prompt_player_join", "欢迎玩家 {player} 进入服务器，请用一句亲切可爱的中文欢迎语。");
        PROMPT_REGION_BUILD_DESC = b.define("prompt_region_build_desc",
                "请用不超过50字的中文，生动描述此 Minecraft 区域/建筑的特色，区域名：{region}。不要客套，不要加多余符号。");
        b.pop();

        b.push("ai.openai");
        OPENAI_BASE_URL = b.define("base_url", "https://api.openai.com/v1/chat/completions");
        OPENAI_API_KEY = b.define("api_key", "");
        OPENAI_MODEL = b.define("model", "gpt-3.5-turbo");
        OPENAI_MAX_TOKENS = b.defineInRange("max_tokens", 256, 32, 8192);
        OPENAI_TEMPERATURE = b.defineInRange("temperature", 0.7d, 0d, 2d);
        b.pop();

        b.push("ai.coze");
        COZE_BASE_URL = b.define("base_url", "https://api.coze.cn");
        COZE_TOKEN = b.define("token", "");
        COZE_BOT_ID = b.define("bot_id", "");
        COZE_USER_ID = b.define("user_id", "hatate_user");
        b.pop();

        b.push("regions");
        ENABLE_REGION_COOLDOWN = b.define("enable_cooldown", true);
        REGION_ENTER_COOLDOWN_SECONDS = b.defineInRange("enter_cooldown_seconds", 300, 0, 86400);
        REGION_AI_ENABLED = b.define("region_ai_enabled", true);
        b.pop();

        b.push("camera");
        CAMERA_AI_ENABLED = b.define("camera_ai_enabled", true);
        CAMERA_AI_COOLDOWN_SECONDS = b.defineInRange("camera_ai_cooldown_seconds", 120, 0, 86400);
        CAMERA_MAX_DETECT_DISTANCE = b.defineInRange("max_detect_distance", 250.0d, 10.0d, 1000.0d);
        CAMERA_ZOOM_LEVEL_COUNT = b.defineInRange("zoom_level_count", 4, 1, 10);
        CAMERA_RESET_ZOOM_AFTER_SHOT = b.define("reset_zoom_after_shot", true);
        b.pop();

        SPEC = b.build();
    }
}