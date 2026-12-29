package com.bodycam.mod.entity.ai;

import com.bodycam.mod.entity.EnemyRole;
import com.bodycam.mod.entity.RpgRocketEntity;
import com.bodycam.mod.entity.TacticalEnemyEntity;
import com.bodycam.mod.entity.TacticalGrenadeEntity;
import com.bodycam.mod.network.ModNetwork;
import com.bodycam.mod.network.WeaponEffectPacket;
import com.bodycam.mod.registry.ModSounds;
import com.bodycam.mod.wounds.BodyZone;
import com.bodycam.mod.wounds.ServerWoundManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;
import org.joml.Vector3f;

import java.util.EnumSet;
import java.util.List;

/**
 * Intelligent Tactical Soldier AI:
 * - Never charges blindly across open ground!
 * - Actively locates solid wall/block cover via TacticalCoverFinder.
 * - Crouches behind blocks to reload, dodge suppression, or plan flank.
 * - Peeks out around wall corners / over half-walls to fire controlled bursts, then ducks back!
 * - Dodges incoming M67 Frag Grenades behind walls!
 * - Medics run behind cover to patch up & remove wounds from injured squadmates!
 * - Shotgunners bound aggressively from cover to cover to close distance!
 * - RPG-7 Rocketeers telegraph with a bright red laser sight before launching rockets from cover!
 */
public class TacticalCombatGoal extends Goal {

    private enum State {
        MOVE_TO_COVER,
        IN_COVER_CROUCH,
        PEEK_AND_FIRE,
        MEDIC_HEAL_ALLY,
        EVADE_GRENADE
    }

    private static final DustParticleOptions RPG_LASER = new DustParticleOptions(new Vector3f(1.0f, 0.08f, 0.08f), 0.72f);

    private final TacticalEnemyEntity soldier;
    private State state = State.MOVE_TO_COVER;
    private TacticalCoverFinder.CoverSpot activeCover = null;
    private TacticalEnemyEntity healTarget = null;

    private int stateTicks = 0;
    private int coverWaitTarget = 30;
    private int peekDurationTarget = 34;
    private int fireCooldown = 0;
    private int burstRemaining = 0;
    private int ammoInMag;
    private int reloadTimer = 0;
    private int grenadeCooldown = 140;
    private int rpgAimTicks = 0;
    private int reevaluateCoverTicks = 0;

    public TacticalCombatGoal(TacticalEnemyEntity soldier) {
        this.soldier = soldier;
        this.ammoInMag = soldier.getRole().magSize;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        LivingEntity target = soldier.getTarget();
        if (target != null && target.isAlive() && !target.isSpectator()) {
            return true;
        }
        // Medics can still heal injured squadmates even between firefights!
        if (soldier.getRole() == EnemyRole.MEDIC) {
            return findInjuredAlly() != null;
        }
        return false;
    }

    @Override
    public void start() {
        this.state = State.MOVE_TO_COVER;
        this.stateTicks = 0;
        this.activeCover = null;
        this.ammoInMag = soldier.getRole().magSize;
    }

    @Override
    public void stop() {
        soldier.setTacticalState(TacticalEnemyEntity.TACTIC_IDLE);
        soldier.getNavigation().stop();
        healTarget = null;
    }

    @Override
    public void tick() {
        stateTicks++;
        if (fireCooldown > 0) fireCooldown--;
        if (grenadeCooldown > 0) grenadeCooldown--;
        if (reevaluateCoverTicks > 0) reevaluateCoverTicks--;

        // Reload countdown (happens safely behind cover!)
        if (reloadTimer > 0) {
            reloadTimer--;
            soldier.setTacticalState(TacticalEnemyEntity.TACTIC_RELOAD);
            if (reloadTimer == 0) {
                ammoInMag = soldier.getRole().magSize;
                soldier.level().playSound(null, soldier.blockPosition(), SoundEvents.IRON_DOOR_CLOSE, SoundSource.HOSTILE, 0.7f, 1.0f);
            }
        }

        // Flashbang blindness check -> duck and cower!
        if (soldier.getBlindedTicks() > 0) {
            soldier.getNavigation().stop();
            soldier.setTacticalState(TacticalEnemyEntity.TACTIC_CROUCH_COVER);
            return;
        }

        // 1. HIGHEST PRIORITY: Evade live M67 Frag Grenades!
        TacticalGrenadeEntity dangerGrenade = findNearbyFragGrenade();
        if (dangerGrenade != null) {
            if (state != State.EVADE_GRENADE) {
                state = State.EVADE_GRENADE;
                stateTicks = 0;
                soldier.broadcastTacticalCallout("§c[РАЦИЯ // ВРАГ]: §f«ГРАНАТА! УХОДИМ В УКРЫТИЕ!»");
            }
            handleEvadeGrenade(dangerGrenade);
            return;
        } else if (state == State.EVADE_GRENADE) {
            state = State.MOVE_TO_COVER;
            activeCover = null;
            stateTicks = 0;
        }

        // 2. MEDIC PRIORITY: Patch up wounded squadmates!
        if (soldier.getRole() == EnemyRole.MEDIC && state != State.MEDIC_HEAL_ALLY && stateTicks % 15 == 0) {
            TacticalEnemyEntity wounded = findInjuredAlly();
            if (wounded != null) {
                healTarget = wounded;
                state = State.MEDIC_HEAL_ALLY;
                stateTicks = 0;
                soldier.broadcastTacticalCallout("§a[РАЦИЯ // МЕДИК]: §f«Держись, прикрой меня — бегу перевязывать!»");
            }
        }

        if (state == State.MEDIC_HEAL_ALLY) {
            handleMedicHeal();
            return;
        }

        LivingEntity target = soldier.getTarget();
        if (target == null || !target.isAlive() || target.isSpectator()) {
            soldier.setTacticalState(TacticalEnemyEntity.TACTIC_IDLE);
            return;
        }

        // Always keep head/body oriented toward threat when not sprinting away
        soldier.getLookControl().setLookAt(target, 35.0f, 35.0f);

        // If suppressed/shot while peeking in the open, duck IMMEDIATELY back behind wall!
        if (soldier.getSuppressedTicks() > 0 && state == State.PEEK_AND_FIRE && stateTicks > 6) {
            enterCoverCrouch();
            return;
        }

        switch (state) {
            case MOVE_TO_COVER -> handleMoveToCover(target);
            case IN_COVER_CROUCH -> handleInCoverCrouch(target);
            case PEEK_AND_FIRE -> handlePeekAndFire(target);
            default -> state = State.MOVE_TO_COVER;
        }
    }

    private void handleEvadeGrenade(TacticalGrenadeEntity g) {
        Vec3 away = soldier.position().subtract(g.position());
        Vec3 dir = new Vec3(away.x, 0, away.z);
        if (dir.lengthSqr() < 0.01) dir = new Vec3(1, 0, 0);
        dir = dir.normalize();
        BlockPos escape = TacticalCoverFinder.findWalkableY(soldier.level(),
                (int) Math.floor(soldier.getX() + dir.x * 7.5),
                soldier.blockPosition().getY(),
                (int) Math.floor(soldier.getZ() + dir.z * 7.5));
        if (escape != null) {
            soldier.getNavigation().moveTo(escape.getX() + 0.5, escape.getY(), escape.getZ() + 0.5, 1.38);
        }
        soldier.setTacticalState(TacticalEnemyEntity.TACTIC_SPRINT);
    }

    private void handleMedicHeal() {
        if (healTarget == null || !healTarget.isAlive()
                || (healTarget.getHealth() >= healTarget.getMaxHealth() - 1.0f && ServerWoundManager.getWounds(healTarget).isEmpty())) {
            healTarget = null;
            state = State.MOVE_TO_COVER;
            stateTicks = 0;
            return;
        }

        double dist = soldier.distanceTo(healTarget);
        if (dist > 2.3) {
            soldier.getNavigation().moveTo(healTarget, 1.28);
            soldier.setTacticalState(TacticalEnemyEntity.TACTIC_SPRINT);
            if (stateTicks > 120) {
                healTarget = null;
                state = State.MOVE_TO_COVER;
            }
            return;
        }

        // Reached wounded ally -> kneel and apply IFAK bandage!
        soldier.getNavigation().stop();
        soldier.getLookControl().setLookAt(healTarget, 30.0f, 30.0f);
        soldier.setTacticalState(TacticalEnemyEntity.TACTIC_HEAL_ALLY);

        if (stateTicks % 18 == 0 && soldier.level() instanceof ServerLevel sl) {
            healTarget.heal(10.0f);
            ServerWoundManager.healWounds(healTarget, 4, true);
            sl.sendParticles(ParticleTypes.HEART, healTarget.getX(), healTarget.getY() + 1.4, healTarget.getZ(), 5, 0.3, 0.3, 0.3, 0.02);
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, healTarget.getX(), healTarget.getY() + 1.1, healTarget.getZ(), 6, 0.35, 0.3, 0.35, 0.02);
            sl.playSound(null, healTarget.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER, SoundSource.HOSTILE, 0.85f, 1.05f);

            if (healTarget.getHealth() >= healTarget.getMaxHealth() - 1.0f) {
                soldier.broadcastTacticalCallout("§a[РАЦИЯ // МЕДИК]: §f«Боец перевязан, возвращаемся в бой!»");
                healTarget = null;
                state = State.MOVE_TO_COVER;
                stateTicks = 0;
            }
        }
    }

    private void handleMoveToCover(LivingEntity target) {
        EnemyRole role = soldier.getRole();
        double distToTarget = soldier.distanceTo(target);
        boolean preferAdvance = (role == EnemyRole.SHOTGUNNER && distToTarget > 8.5)
                || (role == EnemyRole.ASSAULT && distToTarget > 20.0);

        if (activeCover == null || reevaluateCoverTicks == 0) {
            activeCover = TacticalCoverFinder.findBestCover(soldier, target, 14, preferAdvance);
            reevaluateCoverTicks = 35;
        }

        if (activeCover != null) {
            BlockPos dest = activeCover.coverPos();
            double distToCover = soldier.position().distanceTo(Vec3.atBottomCenterOf(dest));
            if (distToCover <= 1.25) {
                // Arrived safely behind wall/block cover!
                soldier.getNavigation().stop();
                enterCoverCrouch();
                return;
            }
            // Sprint briskly to cover!
            if (soldier.getNavigation().isDone() || stateTicks % 12 == 0) {
                soldier.getNavigation().moveTo(dest.getX() + 0.5, dest.getY(), dest.getZ() + 0.5, 1.28);
            }
            soldier.setTacticalState(TacticalEnemyEntity.TACTIC_SPRINT);

            // Opportunistic suppressive fire while bounding if Shotgunner is very close
            if (role == EnemyRole.SHOTGUNNER && distToTarget < 7.5 && fireCooldown == 0 && reloadTimer == 0 && hasClearLOS(target)) {
                fireWeaponAt(target);
            }
            if (stateTicks > 90) {
                // Timed out trying to reach cover -> pick fresh cover or engage
                activeCover = null;
                enterCoverCrouch();
            }
        } else {
            // No wall nearby (completely flat open field): strafe laterally & maintain role range instead of running straight!
            Vec3 toT = target.position().subtract(soldier.position());
            Vec3 flat = new Vec3(toT.x, 0, toT.z);
            if (flat.lengthSqr() > 0.01) flat = flat.normalize();
            Vec3 strafe = new Vec3(-flat.z, 0, flat.x).scale((soldier.getId() % 2 == 0 ? 1 : -1) * 4.0);
            Vec3 goalPos;
            if (distToTarget < role.minPreferredRange) {
                goalPos = soldier.position().subtract(flat.scale(5.0)).add(strafe);
            } else if (distToTarget > role.maxPreferredRange) {
                goalPos = soldier.position().add(flat.scale(5.0)).add(strafe);
            } else {
                goalPos = soldier.position().add(strafe);
            }
            if (stateTicks % 16 == 0) {
                soldier.getNavigation().moveTo(goalPos.x, soldier.getY(), goalPos.z, 1.18);
            }
            soldier.setTacticalState(TacticalEnemyEntity.TACTIC_AIM_SHOOT);
            if (fireCooldown == 0 && reloadTimer == 0 && hasClearLOS(target)) {
                fireWeaponAt(target);
            }
        }
    }

    private void enterCoverCrouch() {
        state = State.IN_COVER_CROUCH;
        stateTicks = 0;
        rpgAimTicks = 0;
        coverWaitTarget = 20 + soldier.getRandom().nextInt(26);
        soldier.getNavigation().stop();
        if (ammoInMag <= 0 && reloadTimer == 0) {
            reloadTimer = soldier.getRole().reloadTicks;
            soldier.level().playSound(null, soldier.blockPosition(), SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.HOSTILE, 0.65f, 1.0f);
        }
    }

    private void handleInCoverCrouch(LivingEntity target) {
        // Stay tucked safely behind cover block
        if (activeCover != null) {
            Vec3 cp = Vec3.atBottomCenterOf(activeCover.coverPos());
            if (soldier.position().distanceToSqr(cp) > 1.44) {
                soldier.getNavigation().moveTo(cp.x, cp.y, cp.z, 1.2);
            } else {
                soldier.getNavigation().stop();
            }
        }
        if (reloadTimer == 0) {
            soldier.setTacticalState(TacticalEnemyEntity.TACTIC_CROUCH_COVER);
        }

        // Self-heal in cover if Medic is injured!
        if (soldier.getRole() == EnemyRole.MEDIC && soldier.getHealth() < soldier.getMaxHealth() * 0.65f
                && stateTicks == 15 && soldier.level() instanceof ServerLevel sl) {
            soldier.heal(8.0f);
            ServerWoundManager.healWounds(soldier, 3, true);
            sl.sendParticles(ParticleTypes.HEART, soldier.getX(), soldier.getY() + 1.4, soldier.getZ(), 4, 0.25, 0.25, 0.25, 0.02);
            sl.playSound(null, soldier.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER, SoundSource.HOSTILE, 0.75f, 1.0f);
        }

        // If player flanked around our wall and now has clear LOS to our crouch spot -> immediately relocate to new cover!
        if (stateTicks > 10 && stateTicks % 10 == 0) {
            boolean stillSafe = TacticalCoverFinder.isSightBlocked(soldier.level(),
                    soldier.position().add(0, 0.95, 0), target.getEyePosition());
            if (!stillSafe) {
                activeCover = null;
                state = State.MOVE_TO_COVER;
                stateTicks = 0;
                return;
            }
        }

        // Wait until reload & suppression finish
        if (reloadTimer > 0 || soldier.getSuppressedTicks() > 0) return;

        if (stateTicks >= coverWaitTarget) {
            double dist = soldier.distanceTo(target);
            EnemyRole role = soldier.getRole();

            // Assault & Shotgunner: if player is camping in cover (no LOS even from peek) and grenade is ready -> flush them out!
            if ((role == EnemyRole.ASSAULT || role == EnemyRole.SHOTGUNNER)
                    && grenadeCooldown == 0 && dist >= 7.0 && dist <= 22.0 && soldier.getRandom().nextFloat() < 0.35f) {
                throwTacticalGrenadeAt(target);
                grenadeCooldown = 260 + soldier.getRandom().nextInt(120);
            }

            // Shotgunner bounds closer from cover to cover if still too far!
            if (role == EnemyRole.SHOTGUNNER && dist > role.maxPreferredRange + 2.0) {
                activeCover = null;
                state = State.MOVE_TO_COVER;
                stateTicks = 0;
                return;
            }

            // RPG retreats to farther cover if player got too close (< 11m)!
            if (role == EnemyRole.RPG && dist < 11.0) {
                activeCover = null;
                state = State.MOVE_TO_COVER;
                stateTicks = 0;
                return;
            }

            // Otherwise: PEEK OUT around the corner / over the half-wall and engage!
            state = State.PEEK_AND_FIRE;
            stateTicks = 0;
            rpgAimTicks = 0;
            burstRemaining = role.burstCount;
            peekDurationTarget = (role == EnemyRole.RPG) ? 46 : (26 + soldier.getRandom().nextInt(22));
        }
    }

    private void handlePeekAndFire(LivingEntity target) {
        EnemyRole role = soldier.getRole();

        // Step out to peek corner if behind a full wall
        if (activeCover != null && !activeCover.isHalfWall() && activeCover.peekSide() != 0) {
            Vec3 peek = Vec3.atBottomCenterOf(activeCover.peekPos());
            if (soldier.position().distanceToSqr(peek) > 0.65) {
                soldier.getNavigation().moveTo(peek.x, peek.y, peek.z, 1.18);
            } else {
                soldier.getNavigation().stop();
            }
            soldier.setTacticalState(activeCover.peekSide() < 0
                    ? TacticalEnemyEntity.TACTIC_PEEK_LEFT
                    : TacticalEnemyEntity.TACTIC_PEEK_RIGHT);
        } else {
            soldier.getNavigation().stop();
            soldier.setTacticalState(TacticalEnemyEntity.TACTIC_AIM_SHOOT);
        }

        // Special RPG-7 aiming telegraph: 20 ticks (1.0s) of visible red laser sight so the player can dive into cover!
        if (role == EnemyRole.RPG) {
            if (hasClearLOS(target)) {
                rpgAimTicks++;
                if (soldier.level() instanceof ServerLevel sl && rpgAimTicks % 2 == 0) {
                    Vec3 from = soldier.getEyePosition();
                    Vec3 to = target.getEyePosition().subtract(0, 0.35, 0);
                    Vec3 diff = to.subtract(from);
                    double len = Math.min(diff.length(), 36.0);
                    Vec3 dir = diff.normalize();
                    for (double d = 1.2; d < len; d += 1.4) {
                        Vec3 pt = from.add(dir.scale(d));
                        sl.sendParticles(RPG_LASER, pt.x, pt.y, pt.z, 1, 0, 0, 0, 0);
                    }
                }
                if (rpgAimTicks == 1) {
                    soldier.broadcastTacticalCallout("§c[РАЦИЯ // РПГ-7]: §f«Цель захвачена — ВЫСТРЕЛ! В укрытие!»");
                    soldier.level().playSound(null, soldier.blockPosition(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.HOSTILE, 0.8f, 1.8f);
                }
                if (rpgAimTicks >= 22 && ammoInMag > 0) {
                    fireRpgAt(target);
                    ammoInMag = 0;
                    enterCoverCrouch();
                    return;
                }
            }
            if (stateTicks >= peekDurationTarget + 16) {
                // Couldn't get clean shot -> reposition to better firing lane!
                activeCover = null;
                state = State.MOVE_TO_COVER;
                stateTicks = 0;
            }
            return;
        }

        // Standard firearms (Assault Rifle / Medic SMG / Breacher Shotgun)
        if (fireCooldown == 0 && burstRemaining > 0 && ammoInMag > 0 && hasClearLOS(target)) {
            fireWeaponAt(target);
            burstRemaining--;
        }

        // Finished burst, empty mag, or peek timeout -> duck back into cover OR flank!
        if (ammoInMag <= 0 || stateTicks >= peekDurationTarget || (burstRemaining <= 0 && stateTicks > 14)) {
            if (soldier.getRandom().nextFloat() < 0.32f) {
                // 32% chance to dynamically flank to a DIFFERENT cover block so enemies stay unpredictable!
                activeCover = null;
                state = State.MOVE_TO_COVER;
                stateTicks = 0;
            } else {
                enterCoverCrouch();
            }
        }
    }

    private void fireWeaponAt(LivingEntity target) {
        if (!(soldier.level() instanceof ServerLevel sl)) return;
        EnemyRole role = soldier.getRole();
        ammoInMag = Math.max(0, ammoInMag - 1);

        Vec3 eye = soldier.getEyePosition();
        Vec3 aimPoint = target.position().add(0, target.getBbHeight() * 0.65, 0);
        Vec3 baseDir = aimPoint.subtract(eye).normalize();

        int pellets = (role == EnemyRole.SHOTGUNNER) ? 6 : 1;
        double spread = switch (role) {
            case SHOTGUNNER -> 0.14;
            case ASSAULT -> 0.068;
            case MEDIC -> 0.062;
            case RPG -> 0.04;
        };

        // Weapon sound + effect packet
        if (role == EnemyRole.SHOTGUNNER) {
            sl.playSound(null, soldier.blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 1.3f, 0.96f);
            fireCooldown = 20;
        } else if (role == EnemyRole.MEDIC) {
            sl.playSound(null, soldier.blockPosition(), SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.HOSTILE, 1.0f, 1.12f);
            fireCooldown = 6;
        } else {
            sl.playSound(null, soldier.blockPosition(), SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.HOSTILE, 1.2f, 0.98f);
            fireCooldown = 4;
        }

        double maxRange = (role == EnemyRole.SHOTGUNNER) ? 18.0 : 48.0;
        Vec3 lastEnd = eye.add(baseDir.scale(20.0));

        for (int p = 0; p < pellets; p++) {
            Vec3 dir = baseDir.add(
                    (soldier.getRandom().nextDouble() - 0.5) * spread,
                    (soldier.getRandom().nextDouble() - 0.5) * spread,
                    (soldier.getRandom().nextDouble() - 0.5) * spread
            ).normalize();
            Vec3 end = eye.add(dir.scale(maxRange));

            BlockHitResult blockHit = sl.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, soldier));
            Vec3 traceEnd = blockHit.getType() != HitResult.Type.MISS ? blockHit.getLocation() : end;
            lastEnd = traceEnd;

            // Check hit against target (or any living entity in line of fire except fellow tactical enemies)
            AABB search = new AABB(eye, traceEnd).inflate(0.5);
            LivingEntity hitEntity = null;
            Vec3 hitPos = null;
            double bestDist = eye.distanceToSqr(traceEnd);

            for (LivingEntity cand : sl.getEntitiesOfClass(LivingEntity.class, search,
                    e -> e != soldier && !(e instanceof TacticalEnemyEntity) && e.isAlive() && !e.isSpectator())) {
                var opt = cand.getBoundingBox().inflate(0.18).clip(eye, traceEnd);
                if (opt.isPresent()) {
                    double d2 = eye.distanceToSqr(opt.get());
                    if (d2 < bestDist) {
                        bestDist = d2;
                        hitEntity = cand;
                        hitPos = opt.get();
                    }
                }
            }

            if (hitEntity != null && hitPos != null) {
                lastEnd = hitPos;
                float dmg = role.bulletDamage;
                hitEntity.invulnerableTime = 0;
                hitEntity.hurt(sl.damageSources().mobAttack(soldier), dmg);

                // Inflict real 3D volumetric wounds on players/mobs too!
                if (p == 0 || (role == EnemyRole.SHOTGUNNER && p == 2)) {
                    String wid = switch (role) {
                        case SHOTGUNNER -> "m870";
                        case MEDIC -> "glock19";
                        default -> "ak12";
                    };
                    double hitDist = eye.distanceTo(hitPos);
                    BodyZone zone = BodyZone.detectZone(hitEntity, hitPos);
                    ServerWoundManager.inflictSpecificZoneWound(sl, hitEntity, zone, wid, hitDist);
                }
            }
        }

        // Send golden tracer + muzzle flash + 3D shell casing visual packet to nearby players!
        int effType = (role == EnemyRole.SHOTGUNNER) ? WeaponEffectPacket.TYPE_SHOTGUN_BLAST : WeaponEffectPacket.TYPE_RIFLE_SHOT;
        ModNetwork.CHANNEL.send(
                PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(
                        eye.x, eye.y, eye.z, 72.0, sl.dimension())),
                new WeaponEffectPacket(effType, soldier.getId(), eye.x, eye.y, eye.z, lastEnd.x, lastEnd.y, lastEnd.z, role == EnemyRole.SHOTGUNNER ? 1.55f : 0.95f)
        );
    }

    private void fireRpgAt(LivingEntity target) {
        if (!(soldier.level() instanceof ServerLevel sl)) return;
        Vec3 eye = soldier.getEyePosition();
        Vec3 aim = target.position().add(0, 0.7, 0);
        Vec3 dir = aim.subtract(eye).normalize();

        RpgRocketEntity rocket = new RpgRocketEntity(sl, soldier);
        rocket.setGriefBlocks(false); // Preserves arena/base walls while delivering full blast + dismemberment!
        rocket.setPos(eye.x + dir.x * 1.1, eye.y + dir.y * 1.1, eye.z + dir.z * 1.1);
        rocket.shoot(dir.x, dir.y + 0.02, dir.z, 1.85f, 1.8f);
        sl.addFreshEntity(rocket);

        sl.playSound(null, soldier.blockPosition(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.HOSTILE, 2.0f, 1.0f);
        ModNetwork.CHANNEL.send(
                PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(
                        eye.x, eye.y, eye.z, 96.0, sl.dimension())),
                new WeaponEffectPacket(WeaponEffectPacket.TYPE_RPG_LAUNCH, soldier.getId(), eye.x, eye.y, eye.z, aim.x, aim.y, aim.z, 2.2f)
        );
    }

    private void throwTacticalGrenadeAt(LivingEntity target) {
        if (!(soldier.level() instanceof ServerLevel sl)) return;
        int gType = (soldier.getRandom().nextFloat() < 0.65f)
                ? TacticalGrenadeEntity.TYPE_FRAG
                : TacticalGrenadeEntity.TYPE_SMOKE;
        TacticalGrenadeEntity g = new TacticalGrenadeEntity(sl, soldier, gType, 55);
        Vec3 eye = soldier.getEyePosition();
        Vec3 to = target.position().subtract(eye);
        Vec3 throwDir = new Vec3(to.x, to.y + Math.min(4.5, to.length() * 0.25), to.z).normalize();
        g.setPos(eye.x + throwDir.x * 0.6, eye.y, eye.z + throwDir.z * 0.6);
        g.setDeltaMovement(throwDir.scale(Math.min(1.15, 0.55 + to.length() * 0.032)));
        sl.addFreshEntity(g);
        sl.playSound(null, soldier.blockPosition(), ModSounds.GRENADE_PIN.get(), SoundSource.HOSTILE, 1.0f, 1.0f);
        soldier.broadcastTacticalCallout(gType == TacticalGrenadeEntity.TYPE_FRAG
                ? "§c[РАЦИЯ // ШТУРМОВИК]: §f«Кидаю осколочную — выкуриваем его из укрытия!»"
                : "§7[РАЦИЯ // ШТУРМОВИК]: §f«Ставлю дымовую завесу!»");
    }

    private boolean hasClearLOS(LivingEntity target) {
        return !TacticalCoverFinder.isSightBlocked(soldier.level(),
                soldier.getEyePosition(), target.getEyePosition().subtract(0, 0.25, 0));
    }

    private TacticalGrenadeEntity findNearbyFragGrenade() {
        AABB box = soldier.getBoundingBox().inflate(6.8);
        List<TacticalGrenadeEntity> list = soldier.level().getEntitiesOfClass(TacticalGrenadeEntity.class, box,
                g -> g.getGrenadeType() == TacticalGrenadeEntity.TYPE_FRAG);
        return list.isEmpty() ? null : list.get(0);
    }

    private TacticalEnemyEntity findInjuredAlly() {
        AABB box = soldier.getBoundingBox().inflate(24.0);
        TacticalEnemyEntity best = null;
        float lowestRatio = 0.78f;
        for (TacticalEnemyEntity mate : soldier.level().getEntitiesOfClass(TacticalEnemyEntity.class, box,
                e -> e != soldier && e.isAlive())) {
            float ratio = mate.getHealth() / mate.getMaxHealth();
            boolean hasWounds = !ServerWoundManager.getWounds(mate).isEmpty();
            if (ratio < lowestRatio || (hasWounds && ratio < 0.92f)) {
                lowestRatio = ratio;
                best = mate;
            }
        }
        return best;
    }
}
