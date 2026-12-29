package com.bodycam.mod.client.renderer;

import com.bodycam.mod.BodycamMod;
import com.bodycam.mod.item.TesterDeployerItem;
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

public class BodycamDeployerRenderer extends GeoItemRenderer<TesterDeployerItem> {

    private float smoothYaw = 0f;
    private float smoothPitch = 0f;

    public BodycamDeployerRenderer() {
        super(new GeoModel<>() {
            @Override
            public ResourceLocation getModelResource(TesterDeployerItem item) {
                return new ResourceLocation(BodycamMod.MOD_ID, "geo/item/tester_deployer.geo.json");
            }

            @Override
            public ResourceLocation getTextureResource(TesterDeployerItem item) {
                return new ResourceLocation(BodycamMod.MOD_ID, "textures/item/tester_deployer.png");
            }

            @Override
            public ResourceLocation getAnimationResource(TesterDeployerItem item) {
                return new ResourceLocation(BodycamMod.MOD_ID, "animations/item/tester_deployer.animation.json");
            }
        });
    }

    @Override
    public RenderType getRenderType(TesterDeployerItem animatable, ResourceLocation texture,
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
                poseStack.translate(-0.04f, -0.15f, 0.06f);
                poseStack.mulPose(Axis.YP.rotationDegrees(Mth.clamp(smoothYaw - player.getYRot(), -12f, 12f) * 0.7f));
                poseStack.mulPose(Axis.XP.rotationDegrees(Mth.clamp(smoothPitch - player.getXRot(), -9f, 9f) * 0.6f));
            }
        }
        super.renderByItem(stack, context, poseStack, bufferSource, packedLight, packedOverlay);
        poseStack.popPose();
    }
}
