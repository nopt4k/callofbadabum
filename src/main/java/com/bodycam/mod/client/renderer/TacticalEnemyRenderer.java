package com.bodycam.mod.client.renderer;

import com.bodycam.mod.BodycamMod;
import com.bodycam.mod.entity.EnemyRole;
import com.bodycam.mod.entity.TacticalEnemyEntity;
import com.bodycam.mod.wounds.BodyZone;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public class TacticalEnemyRenderer extends GeoEntityRenderer<TacticalEnemyEntity> {

    public TacticalEnemyRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new GeoModel<>() {
            @Override
            public ResourceLocation getModelResource(TacticalEnemyEntity entity) {
                return new ResourceLocation(BodycamMod.MOD_ID, "geo/entity/tactical_enemy.geo.json");
            }

            @Override
            public ResourceLocation getTextureResource(TacticalEnemyEntity entity) {
                return new ResourceLocation(BodycamMod.MOD_ID, "textures/entity/" + entity.getRole().textureName + ".png");
            }

            @Override
            public ResourceLocation getAnimationResource(TacticalEnemyEntity entity) {
                return new ResourceLocation(BodycamMod.MOD_ID, "animations/entity/tactical_enemy.animation.json");
            }

            @Override
            public void setCustomAnimations(TacticalEnemyEntity entity, long instanceId,
                                            AnimationState<TacticalEnemyEntity> state) {
                super.setCustomAnimations(entity, instanceId, state);

                // Strip outer armor/uniform layers to expose true 3D inner bones when hit by shotgun!
                hideBone("head_outer", entity.isBoneExposed(BodyZone.HEAD));
                hideBone("throat_outer", entity.isZoneArterial(BodyZone.THROAT) || entity.isBoneExposed(BodyZone.THROAT));
                hideBone("chest_outer", entity.isBoneExposed(BodyZone.CHEST));
                hideBone("abdomen_outer", entity.isBoneExposed(BodyZone.ABDOMEN));
                hideBone("left_arm_outer", entity.isBoneExposed(BodyZone.LEFT_ARM));
                hideBone("right_arm_outer", entity.isBoneExposed(BodyZone.RIGHT_ARM));
                hideBone("left_leg_outer", entity.isBoneExposed(BodyZone.LEFT_LEG));
                hideBone("right_leg_outer", entity.isBoneExposed(BodyZone.RIGHT_LEG));

                // Toggle role-specific 3D weapons & tactical gear!
                EnemyRole role = entity.getRole();
                hideBone("gear_assault_rifle", role != EnemyRole.ASSAULT);
                hideBone("gear_medic_smg", role != EnemyRole.MEDIC);
                hideBone("gear_medic_pack", role != EnemyRole.MEDIC);
                hideBone("gear_shotgun", role != EnemyRole.SHOTGUNNER);
                hideBone("gear_breacher_armor", role != EnemyRole.SHOTGUNNER);
                hideBone("gear_rpg_launcher", role != EnemyRole.RPG);
            }

            private void hideBone(String name, boolean hidden) {
                CoreGeoBone bone = this.getAnimationProcessor().getBone(name);
                if (bone != null) {
                    bone.setHidden(hidden);
                }
            }
        });
        this.shadowRadius = 0.45f;
    }

    @Override
    public void render(TacticalEnemyEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        EntityWoundRenderer.renderWoundsForEntity(entity, partialTick, poseStack, bufferSource, packedLight);
    }
}
