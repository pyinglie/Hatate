package club.nankai.mc.hatate.command;

import club.nankai.mc.hatate.HatateMod;
import club.nankai.mc.hatate.ai.AISecrets;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * Extend /aikey set subcommands to support runtime overrides for Coze base/bot/user.
 */
public class AIKeyCommand {

    @SubscribeEvent
    public void register(RegisterCommandsEvent e) {
        var d = e.getDispatcher();
        d.register(literal("aikey")
                .requires(src -> src.hasPermission(2))
                .then(literal("show").executes(ctx -> show(ctx.getSource())))
                .then(literal("set")
                        .then(literal("openai").then(argument("key", StringArgumentType.greedyString())
                                .executes(c -> {
                                    sec().setOpenaiKey(StringArgumentType.getString(c, "key"));
                                    persistAndReload(c.getSource());
                                    return 1;
                                })))
                        .then(literal("openai_base").then(argument("url", StringArgumentType.greedyString())
                                .executes(c -> {
                                    sec().setOpenaiBaseUrl(StringArgumentType.getString(c, "url"));
                                    persistAndReload(c.getSource());
                                    return 1;
                                })))
                        .then(literal("openai_model").then(argument("model", StringArgumentType.greedyString())
                                .executes(c -> {
                                    sec().setOpenaiModel(StringArgumentType.getString(c, "model"));
                                    persistAndReload(c.getSource());
                                    return 1;
                                })))
                        .then(literal("coze").then(argument("token", StringArgumentType.greedyString())
                                .executes(c -> {
                                    sec().setCozeToken(StringArgumentType.getString(c, "token"));
                                    persistAndReload(c.getSource());
                                    return 1;
                                })))
                        .then(literal("coze_base").then(argument("url", StringArgumentType.greedyString())
                                .executes(c -> {
                                    sec().setCozeBaseUrl(StringArgumentType.getString(c, "url"));
                                    persistAndReload(c.getSource());
                                    return 1;
                                })))
                        .then(literal("coze_bot").then(argument("botId", StringArgumentType.greedyString())
                                .executes(c -> {
                                    sec().setCozeBotId(StringArgumentType.getString(c, "botId"));
                                    persistAndReload(c.getSource());
                                    return 1;
                                })))
                        .then(literal("coze_user").then(argument("userId", StringArgumentType.greedyString())
                                .executes(c -> {
                                    sec().setCozeUserId(StringArgumentType.getString(c, "userId"));
                                    persistAndReload(c.getSource());
                                    return 1;
                                })))
                )
                .then(literal("test").executes(ctx -> test(ctx.getSource())))
                .executes(ctx -> help(ctx.getSource()))
        );
    }

    private AISecrets sec() {
        return HatateMod.get().getAiSecrets();
    }

    private void persistAndReload(CommandSourceStack s) {
        HatateMod.get().getDataManager().saveAISecrets(sec());
        HatateMod.get().getAiManager().reloadClient();
        s.sendSuccess(() -> Component.literal("§a已保存并重载 AI 客户端"), false);
    }

    private int help(CommandSourceStack s) {
        s.sendSuccess(() -> Component.literal("/aikey show | set openai <key> | set openai_base <url> | set openai_model <m> | set coze <token> | set coze_base <url> | set coze_bot <id> | set coze_user <id> | test"), false);
        return 1;
    }

    private int show(CommandSourceStack s) {
        AISecrets sc = sec();
        s.sendSuccess(() -> Component.literal("OpenAI Key: " + AISecrets.mask(sc.getOpenaiKey())), false);
        s.sendSuccess(() -> Component.literal("OpenAI Base: " + (sc.getOpenaiBaseUrl().isBlank() ? "(config)" : sc.getOpenaiBaseUrl())), false);
        s.sendSuccess(() -> Component.literal("OpenAI Model: " + (sc.getOpenaiModel().isBlank() ? "(config)" : sc.getOpenaiModel())), false);
        s.sendSuccess(() -> Component.literal("Coze Token: " + AISecrets.mask(sc.getCozeToken())), false);
        s.sendSuccess(() -> Component.literal("Coze Base: " + (sc.getCozeBaseUrl().isBlank() ? "(config)" : sc.getCozeBaseUrl())), false);
        s.sendSuccess(() -> Component.literal("Coze Bot: " + (sc.getCozeBotId().isBlank() ? "(config)" : sc.getCozeBotId())), false);
        s.sendSuccess(() -> Component.literal("Coze User: " + (sc.getCozeUserId().isBlank() ? "(config)" : sc.getCozeUserId())), false);
        return 1;
    }

    private int test(CommandSourceStack s) {
        s.sendSuccess(() -> Component.literal("测试 AI 配置中..."), false);
        HatateMod.get().getAiManager().testProvider().whenComplete((ok, err) ->
                s.getServer().execute(() -> {
                    if (err != null) s.sendFailure(Component.literal("测试失败: " + err.getMessage()));
                    else s.sendSuccess(() -> Component.literal("测试结果: " + (ok ? "成功" : "失败")), false);
                }));
        return 1;
    }
}