package com.bodycam.mod.client.renderer;

import com.bodycam.mod.BodycamMod;
import com.bodycam.mod.client.BodycamCameraHandler;
import com.bodycam.mod.item.BodycamGunItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;

public class BodycamGunRenderer extends GeoItemRenderer<BodycamGunItem> {

    private float smoothYaw = 0f;
    private float smoothPitch = 0f;
    private float adsProgress = 0f;
    private float sprintProgress = 0f;

    public BodycamGunRenderer() {
        super(new GeoModel<>() {
            @Override
            public ResourceLocation getModelResource(BodycamGunItem animatable) {
                return new ResourceLocation(BodycamMod.MOD_ID, "geo/item/" + animatable.getModelName() + ".geo.json");
            }

            @Override
            public ResourceLocation getTextureResource(BodycamGunItem animatable) {
                return new ResourceLocation(BodycamMod.MOD_ID, "textures/item/" + animatable.getModelName() + ".png");
            }

            @Override
            public ResourceLocation getAnimationResource(BodycamGunItem animatable) {
                return new ResourceLocation(BodycamMod.MOD_ID, "animations/item/" + animatable.getModelName() + ".animation.json");
            }
        });
    }

    @Override
    public RenderType getRenderType(BodycamGunItem animatable, ResourceLocation texture,
                                    MultiBufferSource bufferSource, float partialTick) {
        return RenderType.entityTranslucent(texture);
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack poseStack,
                             MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        if (context == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND) {
            Player player = Minecraft.getInstance().player;
            if (player != null && stack.getItem() instanceof BodycamGunItem gun) {
                BodycamGunItem.GunStats stats = gun.getStats();

                float targetAds = BodycamCameraHandler.isAiming() && !player.isSprinting() ? 1.0f : 0.0f;
                float targetSprint = player.isSprinting() && !BodycamCameraHandler.isAiming() ? 1.0f : 0.0f;
                adsProgress = Mth.lerp(0.18f, adsProgress, targetAds);
                sprintProgress = Mth.lerp(0.14f, sprintProgress, targetSprint);

                smoothYaw = Mth.lerp(0.14f, smoothYaw, player.getYRot());
                smoothPitch = Mth.lerp(0.14f, smoothPitch, player.getXRot());
                float swayScale = Mth.lerp(adsProgress, 1.0f, 0.22f);

                float swayYaw = Mth.clamp(smoothYaw - player.getYRot(), -15f, 15f) * swayScale;
                float swayPitch = Mth.clamp(smoothPitch - player.getXRot(), -11f, 11f) * swayScale;

                float hipX = 0.02f;
                float hipY = -0.15f;
                float hipZ = 0.06f;

                float tx = Mth.lerp(adsProgress, hipX, stats.adsX());
                float ty = Mth.lerp(adsProgress, hipY, stats.adsY());
                float tz = Mth.lerp(adsProgress, hipZ, 0.16f);

                float kick = BodycamCameraHandler.getVisualKick();
                poseStack.translate(tx, ty - sprintProgress * 0.14f, tz + kick * 0.08f);

                poseStack.mulPose(Axis.YP.rotationDegrees(swayYaw * 0.9f + sprintProgress * 28f));
                poseStack.mulPose(Axis.XP.rotationDegrees(swayPitch * 0.8f + kick * 3.8f - sprintProgress * 18f));
                poseStack.mulPose(Axis.ZP.rotationDegrees(
                        Mth.lerp(adsProgress, -7.5f, 0.0f) + swayYaw * 0.35f + sprintProgress * 14f));
            }
        }
        super.renderByItem(stack, context, poseStack, bufferSource, packedLight, packedOverlay);
    }
}
