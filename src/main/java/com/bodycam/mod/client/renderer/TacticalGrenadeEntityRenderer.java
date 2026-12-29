package com.bodycam.mod.client.renderer;

import com.bodycam.mod.BodycamMod;
import com.bodycam.mod.entity.TacticalGrenadeEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public class TacticalGrenadeEntityRenderer extends GeoEntityRenderer<TacticalGrenadeEntity> {

    public TacticalGrenadeEntityRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new GeoModel<>() {
            @Override
            public ResourceLocation getModelResource(TacticalGrenadeEntity entity) {
                return new ResourceLocation(BodycamMod.MOD_ID, "geo/entity/thrown_grenade.geo.json");
            }

            @Override
            public ResourceLocation getTextureResource(TacticalGrenadeEntity entity) {
                return new ResourceLocation(BodycamMod.MOD_ID, "textures/entity/thrown_grenade.png");
            }

            @Override
            public ResourceLocation getAnimationResource(TacticalGrenadeEntity entity) {
                return new ResourceLocation(BodycamMod.MOD_ID, "animations/entity/thrown_grenade.animation.json");
            }
        });
    }

    @Override
    public void render(TacticalGrenadeEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        poseStack.pushPose();
        poseStack.scale(0.82f, 0.82f, 0.82f);
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        poseStack.popPose();
    }
}
