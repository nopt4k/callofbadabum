package com.bodycam.mod.client.renderer;

import com.bodycam.mod.BodycamMod;
import com.bodycam.mod.client.BodycamCameraHandler;
import com.bodycam.mod.client.ClientWoundManager;
import com.bodycam.mod.item.AttachmentHelper;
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
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;

public class BodycamGunRenderer extends GeoItemRenderer<BodycamGunItem> {

    private float smoothYaw = 0f;
    private float smoothPitch = 0f;
    private float adsProgress = 0f;
    private float sprintProgress = 0f;
    private ItemStack activeStack = ItemStack.EMPTY;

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

            @Override
            public void setCustomAnimations(BodycamGunItem animatable, long instanceId,
                                            AnimationState<BodycamGunItem> state) {
                super.setCustomAnimations(animatable, instanceId, state);
                ItemStack stack = state.getData(DataTickets.ITEMSTACK);
                if (stack == null || stack.isEmpty()) return;

                String m = animatable.getModelName();
                int optic  = AttachmentHelper.getSlot(stack, m, AttachmentHelper.SLOT_OPTIC);
                int muzzle = AttachmentHelper.getSlot(stack, m, AttachmentHelper.SLOT_MUZZLE);
                int grip   = AttachmentHelper.getSlot(stack, m, AttachmentHelper.SLOT_GRIP);
                int side   = AttachmentHelper.getSlot(stack, m, AttachmentHelper.SLOT_SIDE);

                setBoneVisible("att_holo", optic == 1);
                setBoneVisible("att_acog", optic == 2);
                setBoneVisible("att_suppressor", muzzle == 1);
                setBoneVisible("att_compensator", muzzle == 2);
                setBoneVisible("att_vert_grip", grip == 1);
                setBoneVisible("att_angled_grip", grip == 2);
                setBoneVisible("att_peq15", side == 1);
            }

            private void setBoneVisible(String boneName, boolean visible) {
                CoreGeoBone bone = this.getAnimationProcessor().getBone(boneName);
                if (bone != null) {
                    bone.setHidden(!visible);
                }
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
        this.activeStack = stack;
        poseStack.pushPose();
        if (context == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND) {
            Player player = Minecraft.getInstance().player;
            if (player != null && stack.getItem() instanceof BodycamGunItem gun) {
                BodycamGunItem.GunStats stats = gun.getStats();
                String m = gun.getModelName();

                float targetAds = BodycamCameraHandler.isAiming() && !player.isSprinting() ? 1.0f : 0.0f;
                float targetSprint = player.isSprinting() && !BodycamCameraHandler.isAiming() ? 1.0f : 0.0f;
                float adsSpeed = AttachmentHelper.getAdsSpeed(stack, m);
                adsProgress = Mth.lerp(adsSpeed, adsProgress, targetAds);
                sprintProgress = Mth.lerp(0.14f, sprintProgress, targetSprint);

                // Authentic Bodycam / Unrecord free-aim lagging 3D arms!
                smoothYaw = Mth.lerp(0.13f, smoothYaw, player.getYRot());
                smoothPitch = Mth.lerp(0.13f, smoothPitch, player.getXRot());
                float swayScale = Mth.lerp(adsProgress, 1.0f, 0.20f);

                float swayYaw = Mth.clamp(smoothYaw - player.getYRot(), -16f, 16f) * swayScale;
                float swayPitch = Mth.clamp(smoothPitch - player.getXRot(), -12f, 12f) * swayScale;

                float t = player.tickCount * 0.08f;
                float tremor = ClientWoundManager.getLocalArmTremor();
                float breathY = Mth.sin(t * 1.4f) * 0.008f * swayScale + Mth.sin(t * 11.0f) * 0.012f * tremor;
                float breathX = Mth.cos(t * 0.9f) * 0.006f * swayScale + Mth.cos(t * 13.0f) * 0.014f * tremor;

                // Slight tactical cant when customization overlay is open so you clearly see rails!
                boolean customOpen = BodycamCameraHandler.isCustomizeMenuOpen();
                float hipX = customOpen ? -0.06f : 0.02f;
                float hipY = customOpen ? -0.08f : -0.14f;
                float hipZ = customOpen ? 0.14f : 0.06f;

                int optic = AttachmentHelper.getSlot(stack, m, AttachmentHelper.SLOT_OPTIC);
                float opticYShift = optic == 2 ? -0.025f : (optic == 0 ? 0.04f : 0.0f);

                float tx = Mth.lerp(adsProgress, hipX, stats.adsX()) + breathX;
                float ty = Mth.lerp(adsProgress, hipY, stats.adsY() + opticYShift) + breathY;
                float tz = Mth.lerp(adsProgress, hipZ, optic == 2 ? 0.22f : 0.16f);

                float kick = BodycamCameraHandler.getVisualKick();
                poseStack.translate(tx, ty - sprintProgress * 0.14f, tz + kick * 0.085f);

                poseStack.mulPose(Axis.YP.rotationDegrees(swayYaw * 0.92f + sprintProgress * 28f + (customOpen ? -16f : 0f)));
                poseStack.mulPose(Axis.XP.rotationDegrees(swayPitch * 0.82f + kick * 4.2f - sprintProgress * 18f));
                poseStack.mulPose(Axis.ZP.rotationDegrees(
                        Mth.lerp(adsProgress, customOpen ? -14f : -7.5f, 0.0f) + swayYaw * 0.35f + sprintProgress * 14f));
            }
        }
        super.renderByItem(stack, context, poseStack, bufferSource, packedLight, packedOverlay);
        poseStack.popPose();
    }
}
