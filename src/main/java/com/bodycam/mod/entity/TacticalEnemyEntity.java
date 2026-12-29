package com.bodycam.mod.entity;

import com.bodycam.mod.entity.ai.TacticalCombatGoal;
import com.bodycam.mod.wounds.BodyZone;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

public class TacticalEnemyEntity extends PathfinderMob implements GeoEntity {

    public static final int TACTIC_IDLE = 0;
    public static final int TACTIC_WALK = 1;
    public static final int TACTIC_SPRINT = 2;
    public static final int TACTIC_CROUCH_COVER = 3;
    public static final int TACTIC_AIM_SHOOT = 4;
    public static final int TACTIC_PEEK_LEFT = 5;
    public static final int TACTIC_PEEK_RIGHT = 6;
    public static final int TACTIC_RELOAD = 7;
    public static final int TACTIC_HEAL_ALLY = 8;

    private static final EntityDataAccessor<Integer> ROLE_ID =
            SynchedEntityData.defineId(TacticalEnemyEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TACTIC_STATE =
            SynchedEntityData.defineId(TacticalEnemyEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> EXPOSED_BONES_MASK =
            SynchedEntityData.defineId(TacticalEnemyEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ARTERIAL_ZONES_MASK =
            SynchedEntityData.defineId(TacticalEnemyEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> WOUND_POSTURE =
            SynchedEntityData.defineId(TacticalEnemyEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> HIT_ZONE_ORDINAL =
            SynchedEntityData.defineId(TacticalEnemyEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> HIT_REACTION_TICKS =
            SynchedEntityData.defineId(TacticalEnemyEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> HIT_SEQ =
            SynchedEntityData.defineId(TacticalEnemyEntity.class, EntityDataSerializers.INT);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int lastPlayedHitSeq = 0;
    private int suppressedTicks = 0;
    private int blindedTicks = 0;
    private long lastCalloutMs = 0L;
    private boolean missionUnit = false;

    // Combat & movement animations
    private static final RawAnimation IDLE_ANIM = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK_ANIM = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation SPRINT_ANIM = RawAnimation.begin().thenLoop("sprint");
    private static final RawAnimation CROUCH_COVER_ANIM = RawAnimation.begin().thenLoop("crouch_cover");
    private static final RawAnimation AIM_SHOOT_ANIM = RawAnimation.begin().thenLoop("aim_shoot");
    private static final RawAnimation PEEK_LEFT_ANIM = RawAnimation.begin().thenLoop("peek_left");
    private static final RawAnimation PEEK_RIGHT_ANIM = RawAnimation.begin().thenLoop("peek_right");
    private static final RawAnimation RELOAD_ANIM = RawAnimation.begin().thenPlay("reload");
    private static final RawAnimation HEAL_ALLY_ANIM = RawAnimation.begin().thenLoop("heal_ally");

    // All 8 anatomical hit reactions (identical to BallisticTesterEntity!)
    private static final RawAnimation REACT_HEAD = RawAnimation.begin().thenPlay("react_head");
    private static final RawAnimation REACT_THROAT = RawAnimation.begin().thenPlay("react_throat");
    private static final RawAnimation REACT_CHEST = RawAnimation.begin().thenPlay("react_chest");
    private static final RawAnimation REACT_ABDOMEN = RawAnimation.begin().thenPlay("react_abdomen");
    private static final RawAnimation REACT_LEFT_ARM = RawAnimation.begin().thenPlay("react_left_arm");
    private static final RawAnimation REACT_RIGHT_ARM = RawAnimation.begin().thenPlay("react_right_arm");
    private static final RawAnimation REACT_LEFT_LEG = RawAnimation.begin().thenPlay("react_left_leg");
    private static final RawAnimation REACT_RIGHT_LEG = RawAnimation.begin().thenPlay("react_right_leg");

    // Persistent wounded postures
    private static final RawAnimation THROAT_CLUTCH = RawAnimation.begin().thenLoop("throat_clutch");
    private static final RawAnimation WOUND_CHEST_CLUTCH = RawAnimation.begin().thenLoop("wound_chest_clutch");
    private static final RawAnimation WOUND_GUT_CLUTCH = RawAnimation.begin().thenLoop("wound_gut_clutch");
    private static final RawAnimation WOUND_LARM_HOLD = RawAnimation.begin().thenLoop("wound_larm_hold");
    private static final RawAnimation WOUND_RARM_HOLD = RawAnimation.begin().thenLoop("wound_rarm_hold");
    private static final RawAnimation WOUND_LEG_LIMP = RawAnimation.begin().thenLoop("wound_leg_limp");

    public TacticalEnemyEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.xpReward = 15;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 38.0)
                .add(Attributes.MOVEMENT_SPEED, 0.30)
                .add(Attributes.FOLLOW_RANGE, 44.0)
                .add(Attributes.ARMOR, 4.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.25);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new TacticalCombatGoal(this));
        this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 24.0f));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, TacticalEnemyEntity.class));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(ROLE_ID, EnemyRole.ASSAULT.id);
        this.entityData.define(TACTIC_STATE, TACTIC_IDLE);
        this.entityData.define(EXPOSED_BONES_MASK, 0);
        this.entityData.define(ARTERIAL_ZONES_MASK, 0);
        this.entityData.define(WOUND_POSTURE, 0);
        this.entityData.define(HIT_ZONE_ORDINAL, BodyZone.CHEST.ordinal());
        this.entityData.define(HIT_REACTION_TICKS, 0);
        this.entityData.define(HIT_SEQ, 0);
    }

    public void configureRole(EnemyRole role) {
        this.entityData.set(ROLE_ID, role.id);
        AttributeInstance maxHp = this.getAttribute(Attributes.MAX_HEALTH);
        if (maxHp != null) {
            maxHp.setBaseValue(role.maxHealth);
            this.setHealth((float) role.maxHealth);
        }
        String color = switch (role) {
            case ASSAULT -> "§6";
            case MEDIC -> "§a";
            case SHOTGUNNER -> "§c";
            case RPG -> "§e";
        };
        this.setCustomName(Component.literal(color + "[" + role.displayNameRu + "]"));
        this.setCustomNameVisible(true);
    }

    public EnemyRole getRole() {
        return EnemyRole.byId(this.entityData.get(ROLE_ID));
    }

    public void setMissionUnit(boolean missionUnit) {
        this.missionUnit = missionUnit;
    }

    public boolean isMissionUnit() {
        return missionUnit;
    }

    public int getTacticalState() {
        return this.entityData.get(TACTIC_STATE);
    }

    public void setTacticalState(int state) {
        this.entityData.set(TACTIC_STATE, state);
    }

    public int getSuppressedTicks() { return suppressedTicks; }
    public void addSuppression(int ticks) { this.suppressedTicks = Math.max(this.suppressedTicks, ticks); }

    public int getBlindedTicks() { return blindedTicks; }
    public void setBlindedTicks(int ticks) { this.blindedTicks = Math.max(this.blindedTicks, ticks); }

    public int getExposedBonesMask() { return this.entityData.get(EXPOSED_BONES_MASK); }
    public boolean isBoneExposed(BodyZone zone) { return (getExposedBonesMask() & zone.mask()) != 0; }
    public void markBoneExposed(BodyZone zone) {
        this.entityData.set(EXPOSED_BONES_MASK, getExposedBonesMask() | zone.mask());
    }

    public int getArterialZonesMask() { return this.entityData.get(ARTERIAL_ZONES_MASK); }
    public boolean isZoneArterial(BodyZone zone) { return (getArterialZonesMask() & zone.mask()) != 0; }
    public void markZoneArterial(BodyZone zone) {
        this.entityData.set(ARTERIAL_ZONES_MASK, getArterialZonesMask() | zone.mask());
    }

    public void triggerZoneReaction(BodyZone zone, int severity, boolean arterial) {
        this.entityData.set(HIT_ZONE_ORDINAL, zone.ordinal());
        this.entityData.set(HIT_REACTION_TICKS, 18);
        this.entityData.set(HIT_SEQ, this.entityData.get(HIT_SEQ) + 1);
        addSuppression(22);

        int posture = switch (zone) {
            case THROAT -> 1;
            case CHEST -> 2;
            case ABDOMEN -> 3;
            case LEFT_ARM -> 4;
            case RIGHT_ARM -> 5;
            case LEFT_LEG, RIGHT_LEG -> 6;
            case HEAD -> (arterial ? 1 : 2);
        };
        if (arterial && zone == BodyZone.THROAT) {
            this.entityData.set(WOUND_POSTURE, 1);
        } else if (severity >= 2 && this.entityData.get(WOUND_POSTURE) != 1) {
            this.entityData.set(WOUND_POSTURE, posture);
        }
    }

    public void resetVisualWounds() {
        this.entityData.set(EXPOSED_BONES_MASK, 0);
        this.entityData.set(ARTERIAL_ZONES_MASK, 0);
        this.entityData.set(WOUND_POSTURE, 0);
        this.entityData.set(HIT_REACTION_TICKS, 0);
    }

    /**
     * When shot by a player, immediately alert the whole nearby squad so everyone takes cover & flanks!
     */
    public void onShotByPlayer(LivingEntity attacker) {
        addSuppression(28);
        if (attacker == null || attacker instanceof TacticalEnemyEntity) return;
        this.setTarget(attacker);
        if (this.level() instanceof ServerLevel sl) {
            AABB squadBox = this.getBoundingBox().inflate(28.0);
            for (TacticalEnemyEntity mate : sl.getEntitiesOfClass(TacticalEnemyEntity.class, squadBox,
                    e -> e != this && e.isAlive())) {
                if (mate.getTarget() == null) {
                    mate.setTarget(attacker);
                }
                mate.addSuppression(12);
            }
        }
    }

    public void broadcastTacticalCallout(String msg) {
        long now = System.currentTimeMillis();
        if (now - lastCalloutMs < 8500L) return;
        lastCalloutMs = now;
        if (this.level() instanceof ServerLevel sl) {
            for (ServerPlayer sp : sl.players()) {
                if (sp.distanceToSqr(this) <= 46.0 * 46.0) {
                    sp.sendSystemMessage(Component.literal(msg));
                }
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // Prevent squadmates from killing each other with friendly fire
        if (source.getEntity() instanceof TacticalEnemyEntity) {
            return false;
        }
        boolean ok = super.hurt(source, amount);
        if (ok && !this.level().isClientSide) {
            if (source.getEntity() instanceof LivingEntity attacker && !(attacker instanceof TacticalEnemyEntity)) {
                onShotByPlayer(attacker);
            }
        }
        return ok;
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide) {
            if (suppressedTicks > 0) suppressedTicks--;
            if (blindedTicks > 0) blindedTicks--;
            int rt = this.entityData.get(HIT_REACTION_TICKS);
            if (rt > 0) this.entityData.set(HIT_REACTION_TICKS, rt - 1);
            // Smoothly clear limp posture when Medic heals them to near full HP
            if (this.getHealth() >= this.getMaxHealth() * 0.85f && this.entityData.get(WOUND_POSTURE) != 0) {
                this.entityData.set(WOUND_POSTURE, 0);
            }
        }
    }

    @Override
    public boolean removeWhenFarAway(double dist) {
        return !missionUnit;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("EnemyRole", this.entityData.get(ROLE_ID));
        tag.putBoolean("MissionUnit", this.missionUnit);
        tag.putInt("ExposedBones", this.entityData.get(EXPOSED_BONES_MASK));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("EnemyRole")) {
            configureRole(EnemyRole.byId(tag.getInt("EnemyRole")));
        }
        this.missionUnit = tag.getBoolean("MissionUnit");
        if (tag.contains("ExposedBones")) {
            this.entityData.set(EXPOSED_BONES_MASK, tag.getInt("ExposedBones"));
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "tactical_enemy_ctrl", 2, state -> {
            int rt = this.entityData.get(HIT_REACTION_TICKS);
            int seq = this.entityData.get(HIT_SEQ);
            if (rt > 0) {
                if (seq != lastPlayedHitSeq) {
                    lastPlayedHitSeq = seq;
                    state.getController().forceAnimationReset();
                }
                int ord = this.entityData.get(HIT_ZONE_ORDINAL);
                BodyZone[] zones = BodyZone.values();
                BodyZone z = (ord >= 0 && ord < zones.length) ? zones[ord] : BodyZone.CHEST;
                RawAnimation react = switch (z) {
                    case HEAD -> REACT_HEAD;
                    case THROAT -> REACT_THROAT;
                    case CHEST -> REACT_CHEST;
                    case ABDOMEN -> REACT_ABDOMEN;
                    case LEFT_ARM -> REACT_LEFT_ARM;
                    case RIGHT_ARM -> REACT_RIGHT_ARM;
                    case LEFT_LEG -> REACT_LEFT_LEG;
                    case RIGHT_LEG -> REACT_RIGHT_LEG;
                };
                return state.setAndContinue(react);
            }

            // Critical arterial throat wound overrides combat stance!
            int posture = this.entityData.get(WOUND_POSTURE);
            if (posture == 1) {
                return state.setAndContinue(THROAT_CLUTCH);
            }

            int ts = this.entityData.get(TACTIC_STATE);
            if (ts == TACTIC_CROUCH_COVER) return state.setAndContinue(CROUCH_COVER_ANIM);
            if (ts == TACTIC_RELOAD) return state.setAndContinue(RELOAD_ANIM);
            if (ts == TACTIC_HEAL_ALLY) return state.setAndContinue(HEAL_ALLY_ANIM);
            if (ts == TACTIC_PEEK_LEFT) return state.setAndContinue(PEEK_LEFT_ANIM);
            if (ts == TACTIC_PEEK_RIGHT) return state.setAndContinue(PEEK_RIGHT_ANIM);
            if (ts == TACTIC_AIM_SHOOT) return state.setAndContinue(AIM_SHOOT_ANIM);

            double horizSpeed = this.getDeltaMovement().horizontalDistanceSqr();
            if (ts == TACTIC_SPRINT || horizSpeed > 0.018) {
                return state.setAndContinue(posture == 6 ? WOUND_LEG_LIMP : SPRINT_ANIM);
            }
            if (horizSpeed > 0.0015) {
                return state.setAndContinue(posture == 6 ? WOUND_LEG_LIMP : WALK_ANIM);
            }

            if (posture > 0) {
                return state.setAndContinue(switch (posture) {
                    case 2 -> WOUND_CHEST_CLUTCH;
                    case 3 -> WOUND_GUT_CLUTCH;
                    case 4 -> WOUND_LARM_HOLD;
                    case 5 -> WOUND_RARM_HOLD;
                    default -> WOUND_LEG_LIMP;
                });
            }
            return state.setAndContinue(IDLE_ANIM);
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
