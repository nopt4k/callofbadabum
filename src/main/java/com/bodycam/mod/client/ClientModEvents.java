package com.bodycam.mod.client;

import com.bodycam.mod.BodycamMod;
import com.bodycam.mod.client.renderer.BallisticTesterRenderer;
import com.bodycam.mod.client.renderer.RpgRocketRenderer;
import com.bodycam.mod.client.renderer.TacticalEnemyRenderer;
import com.bodycam.mod.client.renderer.TacticalGrenadeEntityRenderer;
import com.bodycam.mod.registry.ModEntities;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = BodycamMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public class ClientModEvents {
    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.RPG_ROCKET.get(), RpgRocketRenderer::new);
        event.registerEntityRenderer(ModEntities.BALLISTIC_TESTER.get(), BallisticTesterRenderer::new);
        event.registerEntityRenderer(ModEntities.TACTICAL_GRENADE.get(), TacticalGrenadeEntityRenderer::new);
        event.registerEntityRenderer(ModEntities.TACTICAL_ENEMY.get(), TacticalEnemyRenderer::new);
    }
}
