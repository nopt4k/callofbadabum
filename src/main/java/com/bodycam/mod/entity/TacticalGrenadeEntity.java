package com.bodycam.mod.entity;

import com.bodycam.mod.coop.CoopSquadManager;
import com.bodycam.mod.network.HitmarkerPacket;
import com.bodycam.mod.network.ModNetwork;
import com.bodycam.mod.network.RagdollSpawnPacket;
import com.bodycam.mod.network.WeaponEffectPacket;
import com.bodycam.mod.registry.ModEntities;
import com.bodycam.mod.registry.ModSounds;
import com.bodycam.mod.wounds.BodyZone;
import com.bodycam.mod.wounds.ServerWoundManager;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.network.PacketDistributor;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.List;

/**
 * 3D Physics-Bouncing Tactical Grenade Entity:
 * - Type 0: M67 Frag Grenade (bounces off walls/floors -> concussive blast + explosive limb dismemberment!)
 * - Type 1: M84 Flashbang (blinds & deafens enemies/players with tinnitus ringing)
 * - Type 2: M18 Smoke Grenade (14-second dense tactical smoke screen)
 */
public class TacticalGrenadeEntity extends ThrowableProjectile implements GeoEntity {

    public static final int TYPE_FRAG = 0;
    public static final int TYPE_FLASHBANG = 1;
    public static final int TYPE_SMOKE = 2;

    private static final EntityDataAccessor<Integer> GRENADE_TYPE =
            SynchedEntityData.defineId(TacticalGrenadeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> SETTLED =
            SynchedEntityData.defineId(TacticalGrenadeEntity.class, EntityDataSerializers.BOOLEAN);

    private static final RawAnimation SPIN_ANIM = RawAnimation.begin().thenLoop("spin");
    private static final RawAnimation REST_ANIM = RawAnimation.begin().thenLoop("rest");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int fuseTicks = 60;
    private int smokeActiveTicks = 0;
    private boolean detonated = false;

    public TacticalGrenadeEntity(EntityType<? extends ThrowableProjectile> type, Level level) {
        super(type, level);
    }

    public TacticalGrenadeEntity(Level level, LivingEntity thrower, int grenadeType, int fuseTicks) {
        super(ModEntities.TACTICAL_GRENADE.get(), thrower, level);
        this.entityData.set(GRENADE_TYPE, grenadeType);
        this.fuseTicks = Math.max(1, fuseTicks);
    }

    public int getGrenadeType() {
        return this.entityData.get(GRENADE_TYPE);
    }

    public boolean isSettled() {
        return this.entityData.get(SETTLED);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(GRENADE_TYPE, TYPE_FRAG);
        this.entityData.define(SETTLED, false);
    }

    @Override
    protected float getGravity() {
        return isSettled() ? 0.0f : 0.045f;
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        if (isSettled()) return;
        Vec3 v = getDeltaMovement();
        Direction face = result.getDirection();

        double vx = v.x, vy = v.y, vz = v.z;
        switch (face.getAxis()) {
            case X -> vx = -vx * 0.48;
            case Y -> vy = -vy * 0.42;
            case Z -> vz = -vz * 0.48;
        }
        vx *= 0.78;
        vz *= 0.78;

        // Nudge slightly out of block face to prevent re-triggering inside block
        Vec3 hit = result.getLocation();
        setPos(hit.x + face.getStepX() * 0.08, hit.y + face.getStepY() * 0.08, hit.z + face.getStepZ() * 0.08);

        if (!level().isClientSide && v.lengthSqr() > 0.03) {
            level().playSound(null, blockPosition(), ModSounds.GRENADE_BOUNCE.get(),
                    SoundSource.PLAYERS, 0.75f, 0.92f + level().random.nextFloat() * 0.16f);
        }

        if (face == Direction.UP && (vx * vx + vy * vy + vz * vz) < 0.025) {
            setDeltaMovement(Vec3.ZERO);
            this.entityData.set(SETTLED, true);
        } else {
            setDeltaMovement(vx, vy, vz);
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        if (result.getEntity().equals(getOwner())) return;
        Vec3 v = getDeltaMovement();
        setDeltaMovement(-v.x * 0.35, 0.14, -v.z * 0.35);
        if (!level().isClientSide) {
            level().playSound(null, blockPosition(), ModSounds.GRENADE_BOUNCE.get(),
                    SoundSource.PLAYERS, 0.65f, 1.15f);
        }
    }

    @Override
    public void tick() {
        if (!isSettled()) {
            super.tick();
        } else {
            baseTick();
        }

        // Fuse spark trail while flying/cooking on floor
        if (level().isClientSide && !detonated) {
            if (tickCount % 2 == 0) {
                level().addParticle(ParticleTypes.SMOKE, getX(), getY() + 0.18, getZ(), 0, 0.02, 0);
            }
        }

        if (!level().isClientSide && level() instanceof ServerLevel sl) {
            if (!detonated) {
                fuseTicks--;
                if (fuseTicks <= 0) {
                    detonateServer(sl);
                }
            } else if (getGrenadeType() == TYPE_SMOKE) {
                // Active 14-second dense tactical smoke canister!
                smokeActiveTicks--;
                if (smokeActiveTicks <= 0) {
                    discard();
                    return;
                }
                if (smokeActiveTicks % 2 == 0) {
                    sl.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, getX(), getY() + 0.4, getZ(),
                            6, 1.6, 0.9, 1.6, 0.03);
                    sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.6, getZ(),
                            8, 2.2, 1.1, 2.2, 0.02);
                }
            }
        }
    }

    private void detonateServer(ServerLevel sl) {
        detonated = true;
        double x = getX(), y = getY(), z = getZ();
        int gType = getGrenadeType();
        Entity owner = getOwner();

        if (gType == TYPE_SMOKE) {
            smokeActiveTicks = 280; // 14 seconds of smoke
            sl.playSound(null, blockPosition(), ModSounds.SMOKE_HISS.get(), SoundSource.PLAYERS, 1.2f, 1.0f);
            sl.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, x, y + 0.3, z, 24, 1.2, 0.6, 1.2, 0.05);
            return;
        }

        if (gType == TYPE_FLASHBANG) {
            sl.playSound(null, blockPosition(), ModSounds.FLASHBANG_BANG.get(), SoundSource.PLAYERS, 2.0f, 1.0f);
            sl.sendParticles(ParticleTypes.FLASH, x, y + 0.5, z, 3, 0.2, 0.2, 0.2, 0);
            sl.sendParticles(ParticleTypes.CLOUD, x, y + 0.3, z, 14, 0.6, 0.4, 0.6, 0.08);

            // Blind & stun nearby mobs!
            AABB area = new AABB(x - 12, y - 6, z - 12, x + 12, y + 6, z + 12);
            for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, area)) {
                double d = Math.sqrt(e.distanceToSqr(x, y, z));
                if (d > 12.0) continue;
                int dur = (int) (130 * (1.0 - d / 14.0));
                if (dur > 20 && !(e instanceof ServerPlayer)) {
                    e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, dur, 1, false, false));
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, dur, 3, false, false));
                    if (e instanceof TacticalEnemyEntity enemy) {
                        enemy.setBlindedTicks(dur);
                    }
                }
            }

            ModNetwork.CHANNEL.send(
                    PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(x, y, z, 32.0, sl.dimension())),
                    new WeaponEffectPacket(WeaponEffectPacket.TYPE_FLASHBANG_BLAST, owner != null ? owner.getId() : -1,
                            x, y, z, x, y, z, 1.0f)
            );
            discard();
            return;
        }

        // ==================== M67 FRAG GRENADE — EXPLOSIVE LIMB DISMEMBERMENT! ====================
        sl.playSound(null, blockPosition(), ModSounds.GRENADE_EXPLODE.get(), SoundSource.PLAYERS, 2.4f, 0.95f + sl.random.nextFloat() * 0.1f);
        sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, x, y + 0.3, z, 2, 0.4, 0.4, 0.4, 0.0);
        sl.sendParticles(ParticleTypes.FLASH, x, y + 0.4, z, 2, 0, 0, 0, 0);
        sl.sendParticles(ParticleTypes.FLAME, x, y + 0.3, z, 36, 1.4, 1.0, 1.4, 0.25);
        sl.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, x, y + 0.4, z, 16, 1.2, 0.8, 1.2, 0.08);

        double blastRadius = 7.5;
        AABB area = new AABB(x - blastRadius, y - 4, z - blastRadius, x + blastRadius, y + 5, z + blastRadius);
        List<LivingEntity> victims = sl.getEntitiesOfClass(LivingEntity.class, area);

        for (LivingEntity target : victims) {
            double dist = Math.sqrt(target.distanceToSqr(x, y, z));
            if (dist > blastRadius) continue;

            // Respect co-op Friendly-Fire safety for other players
            if (!CoopSquadManager.isFriendlyFireEnabled()
                    && owner instanceof ServerPlayer thrower
                    && target instanceof ServerPlayer victimPlayer
                    && !victimPlayer.getUUID().equals(thrower.getUUID())) {
                continue;
            }

            double falloff = Math.max(0.15, 1.0 - dist / blastRadius);
            float dmg = (float) (34.0 * falloff);
            Vec3 away = new Vec3(target.getX() - x, target.getY() + 0.9 - y, target.getZ() - z);
            if (away.lengthSqr() < 0.01) away = new Vec3(0, 1, 0);
            away = away.normalize();

            // Compute explosive dismemberment mask based on proximity to grenade!
            int detachMask = ServerWoundManager.rollExplosionDismemberMask(dist, blastRadius, sl.random);
            Vec3 blastImpulse = away.scale(1.15 * falloff).add(0, 0.48 * falloff, 0);

            // Register explosive impulse & limb-detachment BEFORE dealing damage so LivingDeathEvent uses it!
            ServerWoundManager.markExplosiveImpact(target.getId(), blastImpulse, BodyZone.CHEST, detachMask);

            // Also inflict heavy shrapnel wound
            ServerPlayer attackerSp = owner instanceof ServerPlayer sp ? sp : null;
            ServerWoundManager.inflictBulletWound(sl, target, attackerSp, "rpg7",
                    target.position().add(0, target.getBbHeight() * 0.5, 0), away, dist, true);

            boolean aliveBefore = target.isAlive();
            target.hurt(sl.damageSources().explosion(this, owner), dmg);
            target.push(blastImpulse.x * 0.65, blastImpulse.y * 0.55, blastImpulse.z * 0.65);

            // Special: if Ballistic Tester NPC is right next to a Frag Grenade (< 3.8m), blow it into a dismembered ragdoll!
            if (target instanceof BallisticTesterEntity tester && dist < 3.8 && target.isAlive()) {
                ServerWoundManager.broadcastRagdoll(sl, tester, blastImpulse, BodyZone.CHEST,
                        detachMask == 0 ? RagdollSpawnPacket.DETACH_ALL_LIMBS : detachMask);
                ServerWoundManager.clearAllWounds(tester);
                tester.discard();
                aliveBefore = true;
            }

            if (aliveBefore && !target.isAlive() && attackerSp != null) {
                String cs = CoopSquadManager.getCallsign(attackerSp.getUUID());
                ModNetwork.CHANNEL.send(PacketDistributor.ALL.noArg(),
                        new HitmarkerPacket(true, true, cs, target.getName().getString(), "M67 Frag"));
            }
        }

        // Broadcast shockwave + blast existing persistent corpses nearby!
        ModNetwork.CHANNEL.send(
                PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(x, y, z, 52.0, sl.dimension())),
                new WeaponEffectPacket(WeaponEffectPacket.TYPE_FRAG_EXPLOSION, owner != null ? owner.getId() : -1,
                        x, y, z, x, y, z, 2.2f)
        );

        // Mild visual terrain impact (does not destroy huge chunks like TNT, keeps tactical maps clean!)
        sl.explode(this, x, y, z, 2.6f, false, Level.ExplosionInteraction.NONE);
        discard();
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "thrown_grenade_ctrl", 1,
                state -> state.setAndContinue(isSettled() ? REST_ANIM : SPIN_ANIM)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
