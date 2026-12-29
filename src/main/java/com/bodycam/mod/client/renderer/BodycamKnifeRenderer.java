package com.bodycam.mod.client.renderer;

import com.bodycam.mod.BodycamMod;
import com.bodycam.mod.client.ClientWoundManager;
import com.bodycam.mod.item.TacticalKnifeItem;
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

public class BodycamKnifeRenderer extends GeoItemRenderer<TacticalKnifeItem> {

    private float smoothYaw = 0f;
    private float smoothPitch = 0f;
    private float sprintProgress = 0f;

    public BodycamKnifeRenderer() {
        super(new GeoModel<>() {
            @Override
            public ResourceLocation getModelResource(TacticalKnifeItem item) {
                return new ResourceLocation(BodycamMod.MOD_ID, "geo/item/tactical_knife.geo.json");
            }

            @Override
            public ResourceLocation getTextureResource(TacticalKnifeItem item) {
                return new ResourceLocation(BodycamMod.MOD_ID, "textures/item/tactical_knife.png");
            }

            @Override
            public ResourceLocation getAnimationResource(TacticalKnifeItem item) {
                return new ResourceLocation(BodycamMod.MOD_ID, "animations/item/tactical_knife.animation.json");
            }
        });
    }

    @Override
    public RenderType getRenderType(TacticalKnifeItem animatable, ResourceLocation texture,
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
                sprintProgress = Mth.lerp(0.14f, sprintProgress, player.isSprinting() ? 1.0f : 0.0f);
                smoothYaw = Mth.lerp(0.14f, smoothYaw, player.getYRot());
                smoothPitch = Mth.lerp(0.14f, smoothPitch, player.getXRot());

                float swayYaw = Mth.clamp(smoothYaw - player.getYRot(), -15f, 15f);
                float swayPitch = Mth.clamp(smoothPitch - player.getXRot(), -11f, 11f);
                float tremor = ClientWoundManager.getLocalArmTremor();
                float t = player.tickCount * 0.09f;

                poseStack.translate(
                        0.03f + Mth.cos(t * 12f) * 0.01f * tremor,
                        -0.14f - sprintProgress * 0.10f + Mth.sin(t * 10f) * 0.01f * tremor,
                        0.08f
                );
                poseStack.mulPose(Axis.YP.rotationDegrees(swayYaw * 0.85f + sprintProgress * 18f));
                poseStack.mulPose(Axis.XP.rotationDegrees(swayPitch * 0.75f - sprintProgress * 14f));
                poseStack.mulPose(Axis.ZP.rotationDegrees(-4.5f + swayYaw * 0.30f + sprintProgress * 12f));
            }
        }
        super.renderByItem(stack, context, poseStack, bufferSource, packedLight, packedOverlay);
        poseStack.popPose();
    }
}
