package com.bodycam.mod.registry;

import com.bodycam.mod.BodycamMod;
import com.bodycam.mod.entity.RpgRocketEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, BodycamMod.MOD_ID);

    public static final RegistryObject<EntityType<RpgRocketEntity>> RPG_ROCKET =
            ENTITY_TYPES.register("rpg_rocket", () -> EntityType.Builder.<RpgRocketEntity>of(
                            RpgRocketEntity::new, MobCategory.MISC)
                    .sized(0.45f, 0.45f)
                    .clientTrackingRange(128)
                    .updateInterval(1)
                    .build("rpg_rocket"));
}
