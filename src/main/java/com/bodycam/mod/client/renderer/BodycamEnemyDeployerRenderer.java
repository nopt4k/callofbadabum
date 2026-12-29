package com.bodycam.mod.client.renderer;

import com.bodycam.mod.BodycamMod;
import com.bodycam.mod.item.EnemyDeployerItem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;

public class BodycamEnemyDeployerRenderer extends GeoItemRenderer<EnemyDeployerItem> {

    public BodycamEnemyDeployerRenderer() {
        super(new GeoModel<>() {
            @Override
            public ResourceLocation getModelResource(EnemyDeployerItem item) {
                return new ResourceLocation(BodycamMod.MOD_ID, "geo/item/tester_deployer.geo.json");
            }

            @Override
            public ResourceLocation getTextureResource(EnemyDeployerItem item) {
                return new ResourceLocation(BodycamMod.MOD_ID, "textures/item/tester_deployer.png");
            }

            @Override
            public ResourceLocation getAnimationResource(EnemyDeployerItem item) {
                return new ResourceLocation(BodycamMod.MOD_ID, "animations/item/tester_deployer.animation.json");
            }
        });
    }

    @Override
    public RenderType getRenderType(EnemyDeployerItem animatable, ResourceLocation texture,
                                    MultiBufferSource bufferSource, float partialTick) {
        return RenderType.entityTranslucent(texture);
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack poseStack,
                             MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        super.renderByItem(stack, context, poseStack, bufferSource, packedLight, packedOverlay);
    }
}
