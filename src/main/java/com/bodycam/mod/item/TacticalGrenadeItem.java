package com.bodycam.mod.item;

import com.bodycam.mod.client.renderer.BodycamGrenadeRenderer;
import com.bodycam.mod.coop.CoopSquadManager;
import com.bodycam.mod.entity.TacticalGrenadeEntity;
import com.bodycam.mod.registry.ModSounds;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.SingletonGeoAnimatable;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.function.Consumer;

/**
 * 3D GeckoLib Tactical Grenade Item (M67 Frag, M84 Flashbang, M18 Smoke):
 * - LMB: Instant pin-pull & long throw
 * - RMB Hold: Cook grenade in hand (pull_pin anim + live fuse timer!) -> release to throw!
 * - H: 3D Inspect animation (spin pull-ring on finger)
 */
public class TacticalGrenadeItem extends Item implements GeoItem {

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final String modelName;
    private final int grenadeType;
    private final int defaultFuseTicks;

    public TacticalGrenadeItem(String modelName, int grenadeType, int defaultFuseTicks) {
        super(new Item.Properties().stacksTo(8));
        this.modelName = modelName;
        this.grenadeType = grenadeType;
        this.defaultFuseTicks = defaultFuseTicks;
        SingletonGeoAnimatable.registerSyncedAnimatable(this);
    }

    public String getModelName() {
        return modelName;
    }

    public int getGrenadeType() {
        return grenadeType;
    }

    public int getDefaultFuseTicks() {
        return defaultFuseTicks;
    }

    @Override
    public boolean onEntitySwing(ItemStack stack, LivingEntity entity) {
        return true;
    }

    public void tryInspectServer(ServerLevel level, ServerPlayer player, ItemStack stack) {
        if (player.getCooldowns().isOnCooldown(this)) return;
        if (CoopSquadManager.isDowned(player.getUUID())) return;
        triggerAnim(player, GeoItem.getOrAssignId(stack, level), "grenade_controller", "inspect");
        level.playSound(null, player.blockPosition(), ModSounds.GRENADE_PIN.get(),
                SoundSource.PLAYERS, 0.55f, 1.35f);
    }

    public void onPullPinServer(ServerLevel level, ServerPlayer player, ItemStack stack) {
        if (CoopSquadManager.isDowned(player.getUUID())) return;
        triggerAnim(player, GeoItem.getOrAssignId(stack, level), "grenade_controller", "pull_pin");
        level.playSound(null, player.blockPosition(), ModSounds.GRENADE_PIN.get(),
                SoundSource.PLAYERS, 0.85f, 0.96f + level.random.nextFloat() * 0.08f);
    }

    public void onThrowServer(ServerLevel level, ServerPlayer player, ItemStack stack, int remainingFuseTicks, boolean overcooked) {
        if (player.getCooldowns().isOnCooldown(this)) return;
        if (CoopSquadManager.isDowned(player.getUUID())) return;

        int fuse = overcooked ? 1 : Math.max(4, Math.min(defaultFuseTicks, remainingFuseTicks));
        player.getCooldowns().addCooldown(this, 14);
        triggerAnim(player, GeoItem.getOrAssignId(stack, level), "grenade_controller", "throw");

        if (!overcooked) {
            level.playSound(null, player.blockPosition(), ModSounds.KNIFE_SWING.get(),
                    SoundSource.PLAYERS, 0.70f, 0.82f);
        }

        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 spawnPos = eye.add(look.scale(0.55)).add(0, -0.10, 0);

        TacticalGrenadeEntity ent = new TacticalGrenadeEntity(level, player, grenadeType, fuse);
        ent.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
        if (!overcooked) {
            ent.shootFromRotation(player, player.getXRot() - 6.0f, player.getYRot(), 0.0f, 1.32f, 0.8f);
        } else {
            ent.setDeltaMovement(Vec3.ZERO);
        }
        level.addFreshEntity(ent);

        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "grenade_controller", 1,
                state -> state.setAndContinue(RawAnimation.begin().thenLoop("idle")))
                .triggerableAnim("pull_pin", RawAnimation.begin().thenPlay("pull_pin"))
                .triggerableAnim("throw", RawAnimation.begin().thenPlay("throw"))
                .triggerableAnim("inspect", RawAnimation.begin().thenPlay("inspect")));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            private BodycamGrenadeRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (this.renderer == null) {
                    this.renderer = new BodycamGrenadeRenderer();
                }
                return this.renderer;
            }
        });
    }
}
