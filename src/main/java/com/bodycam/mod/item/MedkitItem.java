package com.bodycam.mod.item;

import com.bodycam.mod.client.renderer.BodycamMedkitRenderer;
import com.bodycam.mod.wounds.ServerWoundManager;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.SingletonGeoAnimatable;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.function.Consumer;

public class MedkitItem extends Item implements GeoItem {

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final String modelName;
    private final float healAmount;
    private final int useTicks;
    private final boolean heavyKit;

    public MedkitItem(String modelName, float healAmount, int useTicks, boolean heavyKit) {
        super(new Item.Properties().stacksTo(4));
        this.modelName = modelName;
        this.healAmount = healAmount;
        this.useTicks = useTicks;
        this.heavyKit = heavyKit;
        SingletonGeoAnimatable.registerSyncedAnimatable(this);
    }

    public String getModelName() {
        return modelName;
    }

    public float getHealAmount() {
        return healAmount;
    }

    public boolean isHeavyKit() {
        return heavyKit;
    }

    public void tryInspectServer(ServerLevel level, Player player, ItemStack stack) {
        triggerAnim(player, GeoItem.getOrAssignId(stack, level), "med_controller", "inspect");
        level.playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER,
                SoundSource.PLAYERS, 0.65f, 1.25f);
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return useTicks;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.NONE;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getHealth() >= player.getMaxHealth() && ServerWoundManager.getWounds(player).isEmpty() && !heavyKit) {
            return InteractionResultHolder.fail(stack);
        }
        player.startUsingItem(hand);
        if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
            triggerAnim(player, GeoItem.getOrAssignId(stack, serverLevel), "med_controller", "heal");
        }
        level.playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER,
                SoundSource.PLAYERS, 0.9f, 1.15f);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide) {
            entity.heal(healAmount);
            entity.removeEffect(MobEffects.POISON);
            entity.removeEffect(MobEffects.WITHER);
            if (heavyKit) {
                ServerWoundManager.clearAllWounds(entity);
            } else {
                ServerWoundManager.healWounds(entity, 3, true);
            }
            if (heavyKit) {
                entity.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 120, 0));
                entity.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 300, 0));
            }
            if (level instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.HEART, entity.getX(), entity.getY() + 1.4, entity.getZ(),
                        heavyKit ? 8 : 4, 0.35, 0.3, 0.35, 0.05);
            }
            level.playSound(null, entity.blockPosition(), SoundEvents.PLAYER_LEVELUP,
                    SoundSource.PLAYERS, 0.5f, 1.6f);
            if (!(entity instanceof Player p && p.getAbilities().instabuild)) {
                stack.shrink(1);
            }
        }
        return stack;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "med_controller", 2,
                state -> state.setAndContinue(RawAnimation.begin().thenLoop("idle")))
                .triggerableAnim("heal", RawAnimation.begin().thenPlay("heal"))
                .triggerableAnim("inspect", RawAnimation.begin().thenPlay("inspect")));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            private BodycamMedkitRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (this.renderer == null) {
                    this.renderer = new BodycamMedkitRenderer();
                }
                return this.renderer;
            }
        });
    }
}
