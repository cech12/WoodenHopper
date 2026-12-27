package de.cech12.woodenhopper.client;

import de.cech12.woodenhopper.Constants;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.listener.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegisterEvent;

@Mod.EventBusSubscriber(modid = Constants.MOD_ID, value = Dist.CLIENT)
public class ClientEvents {

    @SubscribeEvent
    public static void onRegister(RegisterEvent event) {
        event.register(ClientRegistries.MENU_SCREEN, Constants.id("woodenhopper"), () -> WoodenHopperScreen.CONSTRUCTOR);
    }

}
