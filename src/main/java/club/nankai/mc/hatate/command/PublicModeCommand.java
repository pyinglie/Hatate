package club.nankai.mc.hatate.command;

import club.nankai.mc.hatate.HatateMod;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import static net.minecraft.commands.Commands.literal;

public class PublicModeCommand {

    @SubscribeEvent
    public void register(RegisterCommandsEvent e) {
        LiteralArgumentBuilder<CommandSourceStack> root = literal("publicmode")
                .executes(ctx -> toggle(ctx.getSource()))
                .then(literal("toggle").executes(ctx -> toggle(ctx.getSource())))
                .then(literal("on").executes(ctx -> set(ctx.getSource(), true)))
                .then(literal("off").executes(ctx -> set(ctx.getSource(), false)))
                .then(literal("status").executes(ctx -> status(ctx.getSource())));
        e.getDispatcher().register(root);
    }

    private int toggle(CommandSourceStack src) throws CommandSyntaxException {
        var p = src.getPlayerOrException();
        boolean nv = !HatateMod.get().getPlayerModeManager().isPublic(p.getUUID());
        HatateMod.get().getPlayerModeManager().setPublic(p.getUUID(), nv);
        p.sendSystemMessage(Component.literal("§a聊天模式已切换为: " + (nv ? "公开" : "私密")));
        return 1;
    }

    private int set(CommandSourceStack src, boolean val) throws CommandSyntaxException {
        var p = src.getPlayerOrException();
        HatateMod.get().getPlayerModeManager().setPublic(p.getUUID(), val);
        p.sendSystemMessage(Component.literal("§a聊天模式已设置为: " + (val ? "公开" : "私密")));
        return 1;
    }

    private int status(CommandSourceStack src) throws CommandSyntaxException {
        var p = src.getPlayerOrException();
        boolean v = HatateMod.get().getPlayerModeManager().isPublic(p.getUUID());
        p.sendSystemMessage(Component.literal("§e当前聊天模式: " + (v ? "公开" : "私密")));
        return 1;
    }
}