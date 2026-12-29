package com.bodycam.mod.client.renderer;

import com.bodycam.mod.BodycamMod;
import com.bodycam.mod.item.MedkitItem;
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

public class BodycamMedkitRenderer extends GeoItemRenderer<MedkitItem> {

    private float smoothYaw = 0f;
    private float smoothPitch = 0f;

    public BodycamMedkitRenderer() {
        super(new GeoModel<>() {
            @Override
            public ResourceLocation getModelResource(MedkitItem item) {
                return new ResourceLocation(BodycamMod.MOD_ID, "geo/item/" + item.getModelName() + ".geo.json");
            }

            @Override
            public ResourceLocation getTextureResource(MedkitItem item) {
                return new ResourceLocation(BodycamMod.MOD_ID, "textures/item/" + item.getModelName() + ".png");
            }

            @Override
            public ResourceLocation getAnimationResource(MedkitItem item) {
                return new ResourceLocation(BodycamMod.MOD_ID, "animations/item/" + item.getModelName() + ".animation.json");
            }
        });
    }

    @Override
    public RenderType getRenderType(MedkitItem animatable, ResourceLocation texture,
                                    MultiBufferSource bufferSource, float partialTick) {
        return RenderType.entityTranslucent(texture);
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack poseStack,
                             MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        if (context == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND) {
            Player player = Minecraft.getInstance().player;
            if (player != null) {
                smoothYaw = Mth.lerp(0.15f, smoothYaw, player.getYRot());
                smoothPitch = Mth.lerp(0.15f, smoothPitch, player.getXRot());
                float swayYaw = Mth.clamp(smoothYaw - player.getYRot(), -12f, 12f);
                float swayPitch = Mth.clamp(smoothPitch - player.getXRot(), -9f, 9f);

                boolean using = player.isUsingItem();
                poseStack.translate(using ? -0.18f : -0.05f, using ? -0.04f : -0.16f, using ? 0.14f : 0.05f);
                poseStack.mulPose(Axis.YP.rotationDegrees(swayYaw * 0.7f));
                poseStack.mulPose(Axis.XP.rotationDegrees(swayPitch * 0.6f));
            }
        }
        super.renderByItem(stack, context, poseStack, bufferSource, packedLight, packedOverlay);
        poseStack.popPose();
    }
}
