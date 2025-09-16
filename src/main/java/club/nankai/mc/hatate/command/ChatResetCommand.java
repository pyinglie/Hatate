package club.nankai.mc.hatate.command;

import club.nankai.mc.hatate.HatateMod;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import static net.minecraft.commands.Commands.literal;

/**
 * /chatreset: Reset the current player's Coze conversation (only when provider is coze).
 */
public class ChatResetCommand {

    @SubscribeEvent
    public void register(RegisterCommandsEvent e) {
        LiteralArgumentBuilder<CommandSourceStack> root = literal("chatreset")
                .requires(src -> src.hasPermission(2))
                .executes(ctx -> {
                    try {
                        var p = ctx.getSource().getPlayerOrException();
                        var mgr = HatateMod.get().getAiManager();
                        if (mgr == null) {
                            p.sendSystemMessage(Component.literal("§cAI 管理器不可用"));
                            return 0;
                        }
                        var clientField = HatateMod.get().getAiManager();
                        if (clientField == null) {
                            p.sendSystemMessage(Component.literal("§cAI 客户端未初始化"));
                            return 0;
                        }
                        if (HatateMod.get().getAiManager().isConfigured()
                                && HatateMod.get().getAiManager() != null
                                && HatateMod.get().getAiManager().isConfigured()
                        ) {
                            // Prefer calling resetConversation in AIManager directly
                            HatateMod.get().getAiManager().resetConversation(p);
                        } else {
                            p.sendSystemMessage(Component.literal("§eAI 未配置"));
                        }
                        return 1;
                    } catch (Exception ex) {
                        ctx.getSource().sendFailure(Component.literal("错误: " + ex.getMessage()));
                        return 0;
                    }
                });
        e.getDispatcher().register(root);
    }
}