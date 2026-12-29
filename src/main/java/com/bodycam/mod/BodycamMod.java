package com.bodycam.mod;

import com.bodycam.mod.network.ModNetwork;
import com.bodycam.mod.registry.ModCreativeTabs;
import com.bodycam.mod.registry.ModEntities;
import com.bodycam.mod.registry.ModItems;
import com.bodycam.mod.registry.ModSounds;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import software.bernie.geckolib.GeckoLib;

@Mod(BodycamMod.MOD_ID)
public class BodycamMod {
    public static final String MOD_ID = "bodycammod";

    public BodycamMod() {
        GeckoLib.initialize();
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();

        ModSounds.SOUND_EVENTS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModEntities.ENTITY_TYPES.register(modBus);
        ModCreativeTabs.CREATIVE_TABS.register(modBus);

        modBus.addListener(this::onCommonSetup);
    }

    private void onCommonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(ModNetwork::register);
    }
}
