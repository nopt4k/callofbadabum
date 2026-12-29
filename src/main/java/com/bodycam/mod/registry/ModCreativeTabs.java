package com.bodycam.mod.registry;

import com.bodycam.mod.BodycamMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = BodycamMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, BodycamMod.MOD_ID);

    public static final RegistryObject<CreativeModeTab> ARSENAL_TAB = CREATIVE_TABS.register("arsenal",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.bodycammod.arsenal"))
                    .icon(() -> new ItemStack(ModItems.AK_12.get()))
                    .displayItems((params, output) -> {
                        output.accept(ModItems.AK_12.get());
                        output.accept(ModItems.M4A1.get());
                        output.accept(ModItems.SCAR_H.get());
                        output.accept(ModItems.GLOCK_19.get());
                        output.accept(ModItems.M1911.get());
                        output.accept(ModItems.DESERT_EAGLE.get());
                        output.accept(ModItems.REMINGTON_870.get());
                        output.accept(ModItems.BENELLI_M4.get());
                        output.accept(ModItems.SAIGA_12.get());
                        output.accept(ModItems.RPG_7.get());
                        output.accept(ModItems.TACTICAL_KNIFE.get());
                        output.accept(ModItems.FRAG_GRENADE.get());
                        output.accept(ModItems.FLASHBANG_GRENADE.get());
                        output.accept(ModItems.SMOKE_GRENADE.get());
                        output.accept(ModItems.IFAK_BANDAGE.get());
                        output.accept(ModItems.FIELD_MEDKIT.get());
                        output.accept(ModItems.HOLO_SIGHT.get());
                        output.accept(ModItems.ACOG_SCOPE.get());
                        output.accept(ModItems.TACTICAL_SUPPRESSOR.get());
                        output.accept(ModItems.MUZZLE_COMPENSATOR.get());
                        output.accept(ModItems.VERTICAL_GRIP.get());
                        output.accept(ModItems.PEQ15_LASER.get());
                        output.accept(ModItems.BALLISTIC_TESTER_SPAWN_EGG.get());
                        output.accept(ModItems.ENEMY_ASSAULT_DEPLOYER.get());
                        output.accept(ModItems.ENEMY_MEDIC_DEPLOYER.get());
                        output.accept(ModItems.ENEMY_SHOTGUN_DEPLOYER.get());
                        output.accept(ModItems.ENEMY_RPG_DEPLOYER.get());
                    })
                    .build());

    @SubscribeEvent
    public static void addToVanillaCombatTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(ModItems.AK_12.get());
            event.accept(ModItems.M4A1.get());
            event.accept(ModItems.SCAR_H.get());
            event.accept(ModItems.GLOCK_19.get());
            event.accept(ModItems.M1911.get());
            event.accept(ModItems.DESERT_EAGLE.get());
            event.accept(ModItems.REMINGTON_870.get());
            event.accept(ModItems.BENELLI_M4.get());
            event.accept(ModItems.SAIGA_12.get());
            event.accept(ModItems.RPG_7.get());
            event.accept(ModItems.TACTICAL_KNIFE.get());
            event.accept(ModItems.FRAG_GRENADE.get());
            event.accept(ModItems.FLASHBANG_GRENADE.get());
            event.accept(ModItems.SMOKE_GRENADE.get());
            event.accept(ModItems.IFAK_BANDAGE.get());
            event.accept(ModItems.FIELD_MEDKIT.get());
            event.accept(ModItems.HOLO_SIGHT.get());
            event.accept(ModItems.ACOG_SCOPE.get());
            event.accept(ModItems.TACTICAL_SUPPRESSOR.get());
            event.accept(ModItems.MUZZLE_COMPENSATOR.get());
            event.accept(ModItems.VERTICAL_GRIP.get());
            event.accept(ModItems.PEQ15_LASER.get());
            event.accept(ModItems.BALLISTIC_TESTER_SPAWN_EGG.get());
            event.accept(ModItems.ENEMY_ASSAULT_DEPLOYER.get());
            event.accept(ModItems.ENEMY_MEDIC_DEPLOYER.get());
            event.accept(ModItems.ENEMY_SHOTGUN_DEPLOYER.get());
            event.accept(ModItems.ENEMY_RPG_DEPLOYER.get());
        }
    }
}
