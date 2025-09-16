package club.nankai.mc.hatate.command;

import club.nankai.mc.hatate.HatateMod;
import club.nankai.mc.hatate.data.Region;
import club.nankai.mc.hatate.registry.ModItems;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * /airegion camera: regular players can claim a camera.
 * Other subcommands remain the same as before.
 */
public class AIRegionCommand {

    private static final int MAX_LEN = 64;

    @SubscribeEvent
    public void register(RegisterCommandsEvent e) {
        var dispatcher = e.getDispatcher();

        LiteralArgumentBuilder<CommandSourceStack> root = literal("airegion")
                .then(literal("camera").executes(ctx -> {
                    var sp = ctx.getSource().getPlayerOrException();
                    if (!giveCameraIfMissing(sp, false)) {
                        sp.sendSystemMessage(Component.literal("§e你已经拥有相机"));
                    } else {
                        sp.sendSystemMessage(Component.literal("§a已发放相机"));
                    }
                    return 1;
                }))
                .then(literal("pos1").executes(ctx -> {
                    var sp = ctx.getSource().getPlayerOrException();
                    HatateMod.get().getRegionManager().setPos(sp, true);
                    sp.sendSystemMessage(Component.literal("§a已记录 pos1"));
                    return 1;
                }))
                .then(literal("pos2").executes(ctx -> {
                    var sp = ctx.getSource().getPlayerOrException();
                    HatateMod.get().getRegionManager().setPos(sp, false);
                    sp.sendSystemMessage(Component.literal("§a已记录 pos2"));
                    return 1;
                }))
                .then(literal("create").then(
                        argument("name", StringArgumentType.greedyString())
                                .executes(ctx -> {
                                    var sp = ctx.getSource().getPlayerOrException();
                                    String raw = StringArgumentType.getString(ctx, "name").trim();
                                    if (raw.isEmpty()) {
                                        sp.sendSystemMessage(Component.literal("§c区域名不能为空"));
                                        return 0;
                                    }
                                    if (raw.length() > MAX_LEN) {
                                        sp.sendSystemMessage(Component.literal("§c区域名过长 (>" + MAX_LEN + ")"));
                                        return 0;
                                    }
                                    boolean ok = HatateMod.get().getRegionManager().createRegion(sp, raw);
                                    if (ok) {
                                        HatateMod.get().getDataManager().saveRegions(HatateMod.get().getRegionManager().snapshotRegions());
                                    }
                                    return ok ? 1 : 0;
                                })
                ))
                .then(literal("set").then(
                        argument("name", StringArgumentType.greedyString())
                                .then(argument("question", StringArgumentType.greedyString())
                                        .executes(ctx -> {
                                            var source = ctx.getSource();
                                            String name = StringArgumentType.getString(ctx, "name").trim();
                                            String q = StringArgumentType.getString(ctx, "question");
                                            Region r = HatateMod.get().getRegionManager().get(name);
                                            if (r == null) {
                                                source.sendFailure(Component.literal("区域不存在: " + name));
                                            } else {
                                                r.setQuestion(q);
                                                source.sendSuccess(() -> Component.literal("已设置区域问题: " + name), false);
                                                HatateMod.get().getDataManager().saveRegions(HatateMod.get().getRegionManager().snapshotRegions());
                                            }
                                            return 1;
                                        })
                                )
                ))
                .then(literal("info").then(
                        argument("name", StringArgumentType.greedyString())
                                .executes(ctx -> {
                                    String name = StringArgumentType.getString(ctx, "name").trim();
                                    Region r = HatateMod.get().getRegionManager().get(name);
                                    if (r == null) {
                                        ctx.getSource().sendFailure(Component.literal("区域不存在: " + name));
                                    } else {
                                        ctx.getSource().sendSuccess(() -> Component.literal(
                                                "区域 " + r.getName() + " 维度=" + r.getDimension()
                                                        + " 体积=" + r.volume()
                                                        + " 问题=" + (r.getQuestion().isBlank() ? "无" : r.getQuestion())
                                                        + " 边界=(" + r.getMinX() + "," + r.getMinY() + "," + r.getMinZ()
                                                        + " -> " + r.getMaxX() + "," + r.getMaxY() + "," + r.getMaxZ() + ")"
                                        ), false);
                                    }
                                    return 1;
                                })
                ))
                .then(literal("list").executes(ctx -> {
                    int c = 0;
                    for (Region r : HatateMod.get().getRegionManager().getAllRegions()) {
                        ctx.getSource().sendSuccess(() -> Component.literal(
                                "- " + r.getName()
                                        + " (" + r.getDimension()
                                        + ") vol=" + r.volume()
                                        + " 问题=" + (r.getQuestion().isBlank() ? "无" : "有")), false);
                        c++;
                    }
                    if (c == 0)
                        ctx.getSource().sendSuccess(() -> Component.literal("无区域"), false);
                    return 1;
                }))
                .then(literal("test").executes(ctx -> {
                    var source = ctx.getSource();
                    source.sendSuccess(() -> Component.literal("[Hatate] 测试 AI provider..."), false);
                    HatateMod.get().getAiManager().testProvider().whenComplete((ok, err) ->
                            source.getServer().execute(() -> {
                                if (err != null) {
                                    source.sendFailure(Component.literal("测试失败: " + err.getMessage()));
                                } else {
                                    source.sendSuccess(() -> Component.literal("测试结果: " + (ok ? "成功" : "失败")), false);
                                }
                            }));
                    return 1;
                }))
                .executes(ctx -> {
                    ctx.getSource().sendSuccess(() -> Component.literal("/airegion camera | pos1|pos2|create <名>|set <名> <问题>|info <名>|list|test"), false);
                    return 1;
                });

        dispatcher.register(root);
    }

    private boolean giveCameraIfMissing(net.minecraft.server.level.ServerPlayer sp, boolean silent) {
        boolean has = sp.getInventory().items.stream().anyMatch(s -> s.is(ModItems.CAMERA.get()));
        if (!has) {
            sp.getInventory().add(new ItemStack(ModItems.CAMERA.get()));
            if (!silent)
                sp.sendSystemMessage(Component.literal("§a已给予相机"));
            return true;
        }
        return false;
    }
}