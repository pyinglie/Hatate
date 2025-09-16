package club.nankai.mc.hatate.registry;

import club.nankai.mc.hatate.HatateMod;
import club.nankai.mc.hatate.item.CameraItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Item registration: Camera + Geta (region selector)
 */
public class ModItems {

    private static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(Registries.ITEM, HatateMod.MOD_ID);

    // Camera
    public static final DeferredHolder<Item, Item> CAMERA = ITEMS.register("camera",
            () -> new CameraItem(new Item.Properties().stacksTo(1)));

    // Geta (region selection tool)
    public static final DeferredHolder<Item, Item> GETA = ITEMS.register("geta",
            () -> new Item(new Item.Properties().stacksTo(1)));

    public static void register(net.neoforged.bus.api.IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(ModItems::addToTabs);
    }

    public static void addToTabs(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            e.accept(CAMERA.get());
            e.accept(GETA.get());
        }
    }
}