package de.cech12.woodenhopper;

import de.cech12.woodenhopper.platform.ForgeConfigHelper;
import de.cech12.woodenhopper.platform.ForgeRegistryHelper;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.eventbus.api.listener.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(Constants.MOD_ID)
@Mod.EventBusSubscriber(modid= Constants.MOD_ID)
public class ForgeWoodenHopperMod {

    public ForgeWoodenHopperMod(FMLJavaModLoadingContext context) {
        final BusGroup modEventBus = context.getModBusGroup();
        ForgeRegistryHelper.BLOCKS.register(modEventBus);
        ForgeRegistryHelper.ITEMS.register(modEventBus);
        ForgeRegistryHelper.BLOCK_ENTITY_TYPES.register(modEventBus);
        ForgeRegistryHelper.MENU_TYPES.register(modEventBus);
        ForgeConfigHelper.registerConfig(context);
        CommonLoader.init();
    }

    @SubscribeEvent
    public static void addItemsToTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.REDSTONE_BLOCKS) {
            event.accept(Constants.WOODEN_HOPPER_ITEM);
        }
    }

}
