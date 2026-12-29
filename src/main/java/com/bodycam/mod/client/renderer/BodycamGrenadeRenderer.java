package com.bodycam.mod.client.renderer;

import com.bodycam.mod.BodycamMod;
import com.bodycam.mod.item.TacticalGrenadeItem;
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

public class BodycamGrenadeRenderer extends GeoItemRenderer<TacticalGrenadeItem> {

    private float smoothYaw = 0f;
    private float smoothPitch = 0f;

    public BodycamGrenadeRenderer() {
        super(new GeoModel<>() {
            @Override
            public ResourceLocation getModelResource(TacticalGrenadeItem item) {
                return new ResourceLocation(BodycamMod.MOD_ID, "geo/item/" + item.getModelName() + ".geo.json");
            }

            @Override
            public ResourceLocation getTextureResource(TacticalGrenadeItem item) {
                return new ResourceLocation(BodycamMod.MOD_ID, "textures/item/" + item.getModelName() + ".png");
            }

            @Override
            public ResourceLocation getAnimationResource(TacticalGrenadeItem item) {
                return new ResourceLocation(BodycamMod.MOD_ID, "animations/item/" + item.getModelName() + ".animation.json");
            }
        });
    }

    @Override
    public RenderType getRenderType(TacticalGrenadeItem animatable, ResourceLocation texture,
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
                smoothYaw = Mth.lerp(0.14f, smoothYaw, player.getYRot());
                smoothPitch = Mth.lerp(0.14f, smoothPitch, player.getXRot());
                poseStack.translate(0.02f, -0.14f, 0.08f);
                poseStack.mulPose(Axis.YP.rotationDegrees(Mth.clamp(smoothYaw - player.getYRot(), -14f, 14f) * 0.8f));
                poseStack.mulPose(Axis.XP.rotationDegrees(Mth.clamp(smoothPitch - player.getXRot(), -10f, 10f) * 0.7f));
            }
        }
        super.renderByItem(stack, context, poseStack, bufferSource, packedLight, packedOverlay);
        poseStack.popPose();
    }
}
