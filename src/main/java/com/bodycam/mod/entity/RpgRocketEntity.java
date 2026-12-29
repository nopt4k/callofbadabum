package com.bodycam.mod.entity;

import com.bodycam.mod.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

public class RpgRocketEntity extends ThrowableProjectile implements GeoEntity {
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private static final RawAnimation FLY_ANIM = RawAnimation.begin().thenLoop("fly");
    private int lifeTicks = 0;

    public RpgRocketEntity(EntityType<? extends ThrowableProjectile> type, Level level) {
        super(type, level);
    }

    public RpgRocketEntity(Level level, LivingEntity shooter) {
        super(ModEntities.RPG_ROCKET.get(), shooter, level);
    }

    @Override
    protected void defineSynchedData() {}

    @Override
    protected float getGravity() {
        return 0.012f; // Subtle realistic ballistic drop
    }

    @Override
    public void tick() {
        super.tick();
        lifeTicks++;

        if (level().isClientSide) {
            Vec3 vel = getDeltaMovement();
            for (int i = 0; i < 3; i++) {
                double ox = (random.nextDouble() - 0.5) * 0.14;
                double oy = (random.nextDouble() - 0.5) * 0.14;
                double oz = (random.nextDouble() - 0.5) * 0.14;
                level().addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                        getX() - vel.x * 0.35 + ox, getY() - vel.y * 0.35 + oy, getZ() - vel.z * 0.35 + oz,
                        ox * 0.2, 0.03, oz * 0.2);
                level().addParticle(ParticleTypes.FLAME,
                        getX() - vel.x * 0.2, getY() - vel.y * 0.2, getZ() - vel.z * 0.2,
                        -vel.x * 0.1, -vel.y * 0.1, -vel.z * 0.1);
            }
        } else if (lifeTicks > 140) {
            detonate();
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!level().isClientSide) {
            detonate();
        }
    }

    private void detonate() {
        level().explode(this, getX(), getY(), getZ(), 4.8f, true, Level.ExplosionInteraction.TNT);
        discard();
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "fly_controller", 0,
                state -> state.setAndContinue(FLY_ANIM)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
