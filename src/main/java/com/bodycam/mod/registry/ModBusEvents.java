package com.bodycam.mod.registry;

import com.bodycam.mod.BodycamMod;
import com.bodycam.mod.entity.BallisticTesterEntity;
import com.bodycam.mod.entity.TacticalEnemyEntity;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = BodycamMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class ModBusEvents {
    @SubscribeEvent
    public static void onEntityAttributes(EntityAttributeCreationEvent event) {
        event.put(ModEntities.BALLISTIC_TESTER.get(), BallisticTesterEntity.createAttributes().build());
        event.put(ModEntities.TACTICAL_ENEMY.get(), TacticalEnemyEntity.createAttributes().build());
    }
}
