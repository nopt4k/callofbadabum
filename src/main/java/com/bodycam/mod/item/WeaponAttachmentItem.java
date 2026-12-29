package com.bodycam.mod.item;

import com.bodycam.mod.BodycamMod;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.function.Consumer;

/**
 * Standalone 3D GeckoLib Tactical Attachment item (Optics, Suppressor, Compensator, Grip, PEQ-15).
 */
public class WeaponAttachmentItem extends Item implements GeoItem {

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final String modelName;
    private final int slot;
    private final int value;

    public WeaponAttachmentItem(String modelName, int slot, int value) {
        super(new Item.Properties().stacksTo(8));
        this.modelName = modelName;
        this.slot = slot;
        this.value = value;
    }

    public String getModelName() {
        return modelName;
    }

    public int getSlot() {
        return slot;
    }

    public int getValue() {
        return value;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "att_idle", 2,
                state -> state.setAndContinue(RawAnimation.begin().thenLoop("idle"))));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            private GeoItemRenderer<WeaponAttachmentItem> renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (this.renderer == null) {
                   this.renderer = new GeoItemRenderer<>(new GeoModel<WeaponAttachmentItem>() {
                        @Override
                        public ResourceLocation getModelResource(WeaponAttachmentItem item) {
                            return new ResourceLocation(BodycamMod.MOD_ID, "geo/item/" + item.getModelName() + ".geo.json");
                        }

                        @Override
                        public ResourceLocation getTextureResource(WeaponAttachmentItem item) {
                            return new ResourceLocation(BodycamMod.MOD_ID, "textures/item/" + item.getModelName() + ".png");
                        }

                        @Override
                        public ResourceLocation getAnimationResource(WeaponAttachmentItem item) {
                            return new ResourceLocation(BodycamMod.MOD_ID, "animations/item/" + item.getModelName() + ".animation.json");
                        }
                    }) {
                        @Override
                        public RenderType getRenderType(WeaponAttachmentItem animatable, ResourceLocation texture,
                                                        MultiBufferSource bufferSource, float partialTick) {
                            return RenderType.entityTranslucent(texture);
                        }
                    };
                }
                return this.renderer;
            }
        });
    }
}
