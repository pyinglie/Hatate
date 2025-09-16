package club.nankai.mc.hatate.event;

import club.nankai.mc.hatate.HatateMod;
import club.nankai.mc.hatate.registry.ModItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Welcome AI and auto-grant camera on player login.
 * Also re-grant camera on death/respawn when keepInventory is disabled.
 */
public class PlayerJoinEvents {

    private final HatateMod mod;

    public PlayerJoinEvents(HatateMod mod) {
        this.mod = mod;
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer sp)) return;
        giveCameraIfMissing(sp);
        mod.getAiManager().onPlayerJoin(sp);
    }

    @SubscribeEvent
    public void onClone(PlayerEvent.Clone e) {
        if (!(e.getEntity() instanceof ServerPlayer sp)) return;
        if (!e.isWasDeath()) return;
        // Grant only when keepInventory is off (items drop on death)
        if (!sp.serverLevel().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) {
            giveCameraIfMissing(sp);
        }
    }

    private void giveCameraIfMissing(ServerPlayer sp) {
        boolean has = sp.getInventory().items.stream().anyMatch(s -> s.is(ModItems.CAMERA.get()));
        if (!has) {
            sp.getInventory().add(new ItemStack(ModItems.CAMERA.get()));
            sp.displayClientMessage(net.minecraft.network.chat.Component.literal("§a已发放相机"), true);
        }
    }
}