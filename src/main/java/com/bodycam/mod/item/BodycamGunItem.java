package com.bodycam.mod.item;

import com.bodycam.mod.client.renderer.BodycamGunRenderer;
import com.bodycam.mod.coop.CoopSquadManager;
import com.bodycam.mod.entity.RpgRocketEntity;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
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

public class BodycamGunItem extends Item implements GeoItem {

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final String modelName;
    private final GunStats stats;

    private static final RawAnimation IDLE_ANIM = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation FIRE_ANIM = RawAnimation.begin().thenPlay("fire");
    private static final RawAnimation RELOAD_ANIM = RawAnimation.begin().thenPlay("reload");

    public record GunStats(
            float damage,
            int cooldownTicks,
            int magSize,
            int pellets,
            float spread,
            float recoilPitch,
            float recoilYaw,
            boolean fullAuto,
            boolean suppressed,
            boolean rpgLauncher,
            int reloadTicks,
            float adsX,
            float adsY
    ) {}

    public BodycamGunItem(String modelName, GunStats stats) {
        super(new Item.Properties().stacksTo(1));
        this.modelName = modelName;
        this.stats = stats;
        SingletonGeoAnimatable.registerSyncedAnimatable(this);
    }

    public String getModelName() {
        return modelName;
    }

    public GunStats getStats() {
        return stats;
    }

    public int getAmmo(ItemStack stack) {
        CompoundTag tag = stack.getOrCreateTag();
        if (!tag.contains("Ammo")) {
            tag.putInt("Ammo", stats.magSize());
        }
        return tag.getInt("Ammo");
    }

    public void setAmmo(ItemStack stack, int ammo) {
        stack.getOrCreateTag().putInt("Ammo", Math.max(0, Math.min(stats.magSize(), ammo)));
    }

    @Override
    public boolean onEntitySwing(ItemStack stack, LivingEntity entity) {
        return true;
    }

    public void tryReloadServer(ServerLevel level, Player player, ItemStack stack) {
        if (player.getCooldowns().isOnCooldown(this)) return;
        if (CoopSquadManager.isDowned(player.getUUID())) return;
        if (getAmmo(stack) >= stats.magSize()) return;

        setAmmo(stack, stats.magSize());
        player.getCooldowns().addCooldown(this, stats.reloadTicks());
        triggerAnim(player, GeoItem.getOrAssignId(stack, level), "gun_controller", "reload");

        level.playSound(null, player.blockPosition(), SoundEvents.IRON_DOOR_CLOSE,
                SoundSource.PLAYERS, 0.7f, 1.5f);
    }

    public void tryFireServer(ServerLevel level, Player player, ItemStack stack, boolean aiming) {
        if (player.getCooldowns().isOnCooldown(this)) return;
        if (CoopSquadManager.isDowned(player.getUUID())) return;

        int ammo = getAmmo(stack);
        if (ammo <= 0) {
            level.playSound(null, player.blockPosition(), SoundEvents.DISPENSER_FAIL,
                    SoundSource.PLAYERS, 0.6f, 1.8f);
            tryReloadServer(level, player, stack);
            return;
        }

        setAmmo(stack, ammo - 1);
        player.getCooldowns().addCooldown(this, stats.cooldownTicks());
        triggerAnim(player, GeoItem.getOrAssignId(stack, level), "gun_controller", "fire");

        if (stats.rpgLauncher()) {
            RpgRocketEntity rocket = new RpgRocketEntity(level, player);
            Vec3 eye = player.getEyePosition();
            Vec3 look = player.getLookAngle();
            rocket.setPos(eye.x + look.x * 0.9, eye.y + look.y * 0.9 - 0.1, eye.z + look.z * 0.9);
            rocket.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0f, 2.35f, 0.4f);
            level.addFreshEntity(rocket);

            level.playSound(null, player.blockPosition(), SoundEvents.FIREWORK_ROCKET_LAUNCH,
                    SoundSource.PLAYERS, 1.6f, 0.55f);
            level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE,
                    SoundSource.PLAYERS, 0.8f, 1.3f);
            return;
        }

        if (stats.suppressed()) {
            level.playSound(null, player.blockPosition(), SoundEvents.CROSSBOW_SHOOT,
                    SoundSource.PLAYERS, 0.65f, 1.65f);
            level.playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH,
                    SoundSource.PLAYERS, 0.35f, 1.9f);
        } else {
            float pitch = stats.pellets() > 1 ? 0.95f : (stats.damage() >= 10f ? 1.15f : 1.75f);
            level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE,
                    SoundSource.PLAYERS, stats.pellets() > 1 ? 0.85f : 0.55f, pitch);
            level.playSound(null, player.blockPosition(), SoundEvents.CHAIN_BREAK,
                    SoundSource.PLAYERS, 0.6f, 1.8f);
        }

        performBallisticShot(level, player, aiming);
    }

    private void performBallisticShot(ServerLevel level, Player player, boolean aiming) {
        Vec3 eyePos = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        double range = stats.pellets() > 1 ? 48.0 : 140.0;
        float spreadMult = aiming ? 0.32f : 1.0f;
        float actualSpread = stats.spread() * spreadMult;

        Vec3 muzzle = eyePos.add(look.scale(0.85)).add(0, -0.12, 0);
        level.sendParticles(ParticleTypes.SMOKE, muzzle.x, muzzle.y, muzzle.z, 2, 0.04, 0.04, 0.04, 0.02);

        for (int i = 0; i < stats.pellets(); i++) {
            Vec3 dir = look.add(
                    (level.random.nextDouble() - 0.5) * actualSpread,
                    (level.random.nextDouble() - 0.5) * actualSpread,
                    (level.random.nextDouble() - 0.5) * actualSpread
            ).normalize();
            Vec3 endPos = eyePos.add(dir.scale(range));

            HitResult blockHit = level.clip(new ClipContext(
                    eyePos, endPos, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            Vec3 impactPos = blockHit.getLocation();

            AABB box = player.getBoundingBox().expandTowards(dir.scale(range)).inflate(1.0);
            EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
                    player, eyePos, impactPos, box,
                    e -> !e.isSpectator() && e.isPickable() && e instanceof LivingEntity,
                    eyePos.distanceToSqr(impactPos)
            );

            Vec3 tracerEnd = entityHit != null ? entityHit.getLocation() : impactPos;
            // Visible tracer particles for co-op teammates (first pellet only for shotguns)
            if (i == 0) {
                double dist = Math.min(muzzle.distanceTo(tracerEnd), 48.0);
                for (double d = 3.0; d < dist; d += 4.5) {
                    Vec3 p = muzzle.add(dir.scale(d));
                    level.sendParticles(ParticleTypes.SMALL_FLAME, p.x, p.y, p.z, 1, 0, 0, 0, 0);
                }
            }

            if (entityHit != null) {
                Entity target = entityHit.getEntity();
                Vec3 hitLoc = entityHit.getLocation();
                boolean headshot = hitLoc.y > target.getY() + target.getBbHeight() * 0.76;
                float dmg = headshot ? stats.damage() * 1.65f : stats.damage();
                target.hurt(level.damageSources().playerAttack(player), dmg);
                target.invulnerableTime = 0;
                level.sendParticles(ParticleTypes.CRIT, hitLoc.x, hitLoc.y, hitLoc.z,
                        headshot ? 8 : 3, 0.08, 0.08, 0.08, 0.15);
            } else if (blockHit.getType() == HitResult.Type.BLOCK) {
                level.sendParticles(ParticleTypes.POOF, impactPos.x, impactPos.y, impactPos.z,
                        2, 0.05, 0.05, 0.05, 0.03);
            }
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "gun_controller", 1,
                state -> state.setAndContinue(IDLE_ANIM))
                .triggerableAnim("fire", FIRE_ANIM)
                .triggerableAnim("reload", RELOAD_ANIM));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            private BodycamGunRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (this.renderer == null) {
                    this.renderer = new BodycamGunRenderer();
                }
                return this.renderer;
            }
        });
    }
}
