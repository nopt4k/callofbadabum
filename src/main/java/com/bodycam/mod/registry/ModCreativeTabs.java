package com.bodycam.mod.registry;

import com.bodycam.mod.BodycamMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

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
                        output.accept(ModItems.IFAK_BANDAGE.get());
                        output.accept(ModItems.FIELD_MEDKIT.get());
                    })
                    .build());
}
