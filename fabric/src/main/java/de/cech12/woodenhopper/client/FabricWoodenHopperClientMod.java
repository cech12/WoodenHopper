package de.cech12.woodenhopper.client;

import de.cech12.woodenhopper.Constants;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

public class FabricWoodenHopperClientMod implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        Registry.register(BuiltInClientRegistries.MENU_SCREEN, BuiltInRegistries.MENU.getKey(Constants.WOODEN_HOPPER_MENU_TYPE.get()), WoodenHopperScreen.CONSTRUCTOR);
    }

}
