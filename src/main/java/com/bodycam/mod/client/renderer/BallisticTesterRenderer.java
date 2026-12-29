package com.bodycam.mod.client.renderer;

import com.bodycam.mod.BodycamMod;
import com.bodycam.mod.entity.BallisticTesterEntity;
import com.bodycam.mod.wounds.BodyZone;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public class BallisticTesterRenderer extends GeoEntityRenderer<BallisticTesterEntity> {

    public BallisticTesterRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new GeoModel<>() {
            @Override
            public ResourceLocation getModelResource(BallisticTesterEntity entity) {
                return new ResourceLocation(BodycamMod.MOD_ID, "geo/entity/ballistic_tester.geo.json");
            }

            @Override
            public ResourceLocation getTextureResource(BallisticTesterEntity entity) {
                return new ResourceLocation(BodycamMod.MOD_ID, "textures/entity/ballistic_tester.png");
            }

            @Override
            public ResourceLocation getAnimationResource(BallisticTesterEntity entity) {
                return new ResourceLocation(BodycamMod.MOD_ID, "animations/entity/ballistic_tester.animation.json");
            }

            @Override
            public void setCustomAnimations(BallisticTesterEntity entity, long instanceId,
                                            AnimationState<BallisticTesterEntity> state) {
                super.setCustomAnimations(entity, instanceId, state);
                // Dynamically strip away outer tactical suit & skin panels when close-range shotgun exposes bones!
                hideBone("head_outer", entity.isBoneExposed(BodyZone.HEAD));
                hideBone("throat_outer", entity.isZoneArterial(BodyZone.THROAT) || entity.isBoneExposed(BodyZone.THROAT));
                hideBone("chest_outer", entity.isBoneExposed(BodyZone.CHEST));
                hideBone("abdomen_outer", entity.isBoneExposed(BodyZone.ABDOMEN));
                hideBone("left_arm_outer", entity.isBoneExposed(BodyZone.LEFT_ARM));
                hideBone("right_arm_outer", entity.isBoneExposed(BodyZone.RIGHT_ARM));
                hideBone("left_leg_outer", entity.isBoneExposed(BodyZone.LEFT_LEG));
                hideBone("right_leg_outer", entity.isBoneExposed(BodyZone.RIGHT_LEG));
            }

            private void hideBone(String name, boolean hidden) {
                CoreGeoBone bone = this.getAnimationProcessor().getBone(name);
                if (bone != null) {
                    bone.setHidden(hidden);
                }
            }
        });
        this.shadowRadius = 0.5f;
    }

    @Override
    public void render(BallisticTesterEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        // Render all 3D bullet holes & shotgun bone cavities directly onto the Tester NPC!
        EntityWoundRenderer.renderWoundsForEntity(entity, partialTick, poseStack, bufferSource, packedLight);
    }
}
