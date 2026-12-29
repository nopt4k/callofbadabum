package com.bodycam.mod.entity;

import com.bodycam.mod.network.ModNetwork;
import com.bodycam.mod.network.WeaponEffectPacket;
import com.bodycam.mod.registry.ModEntities;
import com.bodycam.mod.wounds.BodyZone;
import com.bodycam.mod.wounds.ServerWoundManager;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.network.PacketDistributor;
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
    private boolean griefBlocks = true;

    public RpgRocketEntity(EntityType<? extends ThrowableProjectile> type, Level level) {
        super(type, level);
    }

    public RpgRocketEntity(Level level, LivingEntity shooter) {
        super(ModEntities.RPG_ROCKET.get(), shooter, level);
    }

    public void setGriefBlocks(boolean griefBlocks) {
        this.griefBlocks = griefBlocks;
    }

    @Override
    protected void defineSynchedData() {}

    @Override
    protected float getGravity() {
        return 0.010f;
    }

    @Override
    public void tick() {
        super.tick();
        lifeTicks++;

        if (lifeTicks < 18) {
            Vec3 vel = this.getDeltaMovement();
            double speed = vel.length();
            if (speed > 0.05 && speed < 3.4) {
                this.setDeltaMovement(vel.scale(1.06));
            }
        }

        if (this.level().isClientSide) {
            Vec3 v = this.getDeltaMovement();
            for (int i = 0; i < 4; i++) {
                double f = i * 0.25;
                this.level().addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                        this.getX() - v.x * f, this.getY() - v.y * f, this.getZ() - v.z * f,
                        (this.random.nextDouble() - 0.5) * 0.025, 0.015, (this.random.nextDouble() - 0.5) * 0.025);
            }
            this.level().addParticle(ParticleTypes.FLAME,
                    this.getX() - v.x * 0.35, this.getY() - v.y * 0.35, this.getZ() - v.z * 0.35,
                    (this.random.nextDouble() - 0.5) * 0.05, (this.random.nextDouble() - 0.5) * 0.05,
                    (this.random.nextDouble() - 0.5) * 0.05);
        }

        if (lifeTicks > 160) {
            explode();
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!this.level().isClientSide) {
            explode();
        }
    }

    private void explode() {
        if (this.isRemoved()) return;
        Vec3 pos = this.position();
        if (this.level() instanceof ServerLevel serverLevel) {
            double blastR = griefBlocks ? 7.0 : 5.2;
            AABB box = new AABB(pos.x - blastR, pos.y - blastR, pos.z - blastR,
                    pos.x + blastR, pos.y + blastR, pos.z + blastR);
            for (LivingEntity target : serverLevel.getEntitiesOfClass(LivingEntity.class, box)) {
                double dist = target.position().distanceTo(pos);
                if (dist > blastR) continue;
                // Enemy rockets don't friendly-fire their own squadmates heavily
                if (!griefBlocks && target instanceof TacticalEnemyEntity) continue;
                Vec3 dir = target.position().add(0, 1.0, 0).subtract(pos);
                Vec3 impulse = (dir.lengthSqr() > 0.001 ? dir.normalize() : new Vec3(0, 1, 0))
                        .scale(1.85 * (1.0 - dist / (blastR + 1.0))).add(0, 0.72, 0);
                int detachMask = ServerWoundManager.rollExplosionDismemberMask(dist, blastR, serverLevel.random);
                ServerWoundManager.markExplosiveImpact(target.getId(), impulse, BodyZone.CHEST, detachMask);
                if (!griefBlocks) {
                    float dmg = (float) Math.max(4.0, 15.0 * (1.0 - dist / (blastR + 0.5)));
                    target.hurt(serverLevel.damageSources().explosion(this, this.getOwner()), dmg);
                }
            }

            serverLevel.explode(this, pos.x, pos.y, pos.z, griefBlocks ? 4.6f : 3.4f, true,
                    griefBlocks ? Level.ExplosionInteraction.TNT : Level.ExplosionInteraction.NONE);

            serverLevel.sendParticles(ParticleTypes.EXPLOSION_EMITTER, pos.x, pos.y + 0.4, pos.z, 3, 0.5, 0.5, 0.5, 0.0);
            serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE, pos.x, pos.y + 0.8, pos.z, 35, 1.4, 1.1, 1.4, 0.08);
            serverLevel.sendParticles(ParticleTypes.FLAME, pos.x, pos.y + 0.5, pos.z, 45, 1.2, 0.9, 1.2, 0.16);

            ModNetwork.CHANNEL.send(
                    PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(
                            pos.x, pos.y, pos.z, 96.0, serverLevel.dimension())),
                    new WeaponEffectPacket(
                            WeaponEffectPacket.TYPE_RPG_EXPLOSION,
                            this.getOwner() != null ? this.getOwner().getId() : -1,
                            pos.x, pos.y, pos.z, pos.x, pos.y, pos.z,
                            2.4f)
            );
        }
        this.discard();
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "rocket_ctrl", 0, state -> state.setAndContinue(FLY_ANIM)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
