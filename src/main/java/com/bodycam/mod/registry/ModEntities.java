package com.bodycam.mod.registry;

import com.bodycam.mod.BodycamMod;
import com.bodycam.mod.entity.BallisticTesterEntity;
import com.bodycam.mod.entity.RpgRocketEntity;
import com.bodycam.mod.entity.TacticalEnemyEntity;
import com.bodycam.mod.entity.TacticalGrenadeEntity;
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

    public static final RegistryObject<EntityType<BallisticTesterEntity>> BALLISTIC_TESTER =
            ENTITY_TYPES.register("ballistic_tester", () -> EntityType.Builder.<BallisticTesterEntity>of(
                            BallisticTesterEntity::new, MobCategory.MISC)
                    .sized(0.65f, 2.0f)
                    .clientTrackingRange(96)
                    .updateInterval(2)
                    .build("ballistic_tester"));

    public static final RegistryObject<EntityType<TacticalGrenadeEntity>> TACTICAL_GRENADE =
            ENTITY_TYPES.register("tactical_grenade", () -> EntityType.Builder.<TacticalGrenadeEntity>of(
                            TacticalGrenadeEntity::new, MobCategory.MISC)
                    .sized(0.28f, 0.28f)
                    .clientTrackingRange(96)
                    .updateInterval(1)
                    .build("tactical_grenade"));

    public static final RegistryObject<EntityType<TacticalEnemyEntity>> TACTICAL_ENEMY =
            ENTITY_TYPES.register("tactical_enemy", () -> EntityType.Builder.<TacticalEnemyEntity>of(
                            TacticalEnemyEntity::new, MobCategory.MONSTER)
                    .sized(0.65f, 1.98f)
                    .clientTrackingRange(96)
                    .updateInterval(2)
                    .build("tactical_enemy"));
}
