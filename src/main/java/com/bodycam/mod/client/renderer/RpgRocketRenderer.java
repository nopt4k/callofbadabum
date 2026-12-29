package com.bodycam.mod.client.renderer;

import com.bodycam.mod.BodycamMod;
import com.bodycam.mod.entity.RpgRocketEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public class RpgRocketRenderer extends GeoEntityRenderer<RpgRocketEntity> {
    public RpgRocketRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new GeoModel<>() {
            @Override
            public ResourceLocation getModelResource(RpgRocketEntity entity) {
                return new ResourceLocation(BodycamMod.MOD_ID, "geo/entity/rpg_rocket.geo.json");
            }

            @Override
            public ResourceLocation getTextureResource(RpgRocketEntity entity) {
                return new ResourceLocation(BodycamMod.MOD_ID, "textures/entity/rpg_rocket.png");
            }

            @Override
            public ResourceLocation getAnimationResource(RpgRocketEntity entity) {
                return new ResourceLocation(BodycamMod.MOD_ID, "animations/entity/rpg_rocket.animation.json");
            }
        });
    }

    @Override
    public void render(RpgRocketEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        poseStack.pushPose();
        float yaw = Mth.lerp(partialTick, entity.yRotO, entity.getYRot());
        float pitch = Mth.lerp(partialTick, entity.xRotO, entity.getXRot());
        poseStack.mulPose(Axis.YP.rotationDegrees(yaw - 180f));
        poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        poseStack.popPose();
    }
}
