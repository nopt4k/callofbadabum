package com.bodycam.mod.entity;

import com.bodycam.mod.item.MedkitItem;
import com.bodycam.mod.wounds.BodyZone;
import com.bodycam.mod.wounds.ServerWoundManager;
import com.bodycam.mod.wounds.WoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.List;

/**
 * 1000 HP Tactical Ballistic Tester NPC:
 * - Reacts to EVERY SINGLE SHOT by grabbing/clutching the exact shot body zone!
 * - Maintains realistic persistent wounded postures (throat clutch, chest hug, gut bend, arm hold, leg limp).
 * - Reveals true 3D inner bones on close-range shotgun blasts and enters 3D Ragdoll physics on death!
 */
public class BallisticTesterEntity extends PathfinderMob implements GeoEntity {

    private static final EntityDataAccessor<Integer> EXPOSED_BONES_MASK =
            SynchedEntityData.defineId(BallisticTesterEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ARTERIAL_MASK =
            SynchedEntityData.defineId(BallisticTesterEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> WOUND_COUNT =
            SynchedEntityData.defineId(BallisticTesterEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> WOUND_POSTURE =
            SynchedEntityData.defineId(BallisticTesterEntity.class, EntityDataSerializers.INT);

    private static final RawAnimation IDLE_ANIM = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation THROAT_CLUTCH = RawAnimation.begin().thenLoop("throat_clutch");
    private static final RawAnimation CHEST_CLUTCH = RawAnimation.begin().thenLoop("wound_chest_clutch");
    private static final RawAnimation GUT_CLUTCH = RawAnimation.begin().thenLoop("wound_gut_clutch");
    private static final RawAnimation LARM_HOLD = RawAnimation.begin().thenLoop("wound_larm_hold");
    private static final RawAnimation RARM_HOLD = RawAnimation.begin().thenLoop("wound_rarm_hold");
    private static final RawAnimation LEG_LIMP = RawAnimation.begin().thenLoop("wound_leg_limp");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public BallisticTesterEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.setCustomNameVisible(true);
        this.refreshStatusName();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 1000.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.88)
                .add(Attributes.MOVEMENT_SPEED, 0.0)
                .add(Attributes.ARMOR, 0.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(EXPOSED_BONES_MASK, 0);
        this.entityData.define(ARTERIAL_MASK, 0);
        this.entityData.define(WOUND_COUNT, 0);
        this.entityData.define(WOUND_POSTURE, 0);
    }

    @Override
    protected void registerGoals() {}

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    public int getExposedBonesMask() {
        return this.entityData.get(EXPOSED_BONES_MASK);
    }

    public boolean isBoneExposed(BodyZone zone) {
        return (this.entityData.get(EXPOSED_BONES_MASK) & zone.mask()) != 0;
    }

    public boolean isZoneArterial(BodyZone zone) {
        return (this.entityData.get(ARTERIAL_MASK) & zone.mask()) != 0;
    }

    public int getWoundCount() {
        return this.entityData.get(WOUND_COUNT);
    }

    public int getWoundPosture() {
        return this.entityData.get(WOUND_POSTURE);
    }

    public void markBoneExposed(BodyZone zone) {
        this.entityData.set(EXPOSED_BONES_MASK, this.entityData.get(EXPOSED_BONES_MASK) | zone.mask());
    }

    public void markZoneArterial(BodyZone zone) {
        this.entityData.set(ARTERIAL_MASK, this.entityData.get(ARTERIAL_MASK) | zone.mask());
    }

    public void setWoundCount(int count) {
        this.entityData.set(WOUND_COUNT, count);
        refreshStatusName();
    }

    /**
     * Triggers the EXACT anatomical hit-reaction animation (puts hand on shot zone!)
     * and updates persistent wounded posture.
     */
    public void triggerZoneReaction(BodyZone zone, int severity, boolean arterial) {
        String animKey = switch (zone) {
            case HEAD -> "react_head";
            case THROAT -> "react_throat";
            case CHEST -> "react_chest";
            case ABDOMEN -> "react_abdomen";
            case LEFT_ARM -> "react_left_arm";
            case RIGHT_ARM -> "react_right_arm";
            case LEFT_LEG -> "react_left_leg";
            case RIGHT_LEG -> "react_right_leg";
        };
        triggerAnim("tester_controller", animKey);

        // Update persistent wounded posture so NPC keeps clutching the wounded zone!
        if (arterial && zone == BodyZone.THROAT) {
            this.entityData.set(WOUND_POSTURE, 1);
        } else if (this.entityData.get(WOUND_POSTURE) != 1) {
            int newPosture = switch (zone) {
                case THROAT -> 1;
                case CHEST -> 2;
                case ABDOMEN -> 3;
                case LEFT_ARM -> 4;
                case RIGHT_ARM -> 5;
                case LEFT_LEG, RIGHT_LEG -> 6;
                case HEAD -> severity >= 3 ? 2 : this.entityData.get(WOUND_POSTURE);
            };
            this.entityData.set(WOUND_POSTURE, newPosture);
        }
    }

    public void resetTester() {
        this.setHealth(this.getMaxHealth());
        this.entityData.set(EXPOSED_BONES_MASK, 0);
        this.entityData.set(ARTERIAL_MASK, 0);
        this.entityData.set(WOUND_COUNT, 0);
        this.entityData.set(WOUND_POSTURE, 0);
        ServerWoundManager.clearAllWounds(this);
        refreshStatusName();
    }

    public void refreshStatusName() {
        int hp = Math.max(0, Math.round(this.getHealth()));
        int max = Math.round(this.getMaxHealth());
        int w = getWoundCount();
        String extra = "";
        if (isZoneArterial(BodyZone.THROAT)) extra += " §c[АРТЕРИЯ]";
        if (this.entityData.get(EXPOSED_BONES_MASK) != 0) extra += " §f[КОСТИ]";
        this.setCustomName(Component.literal("§eТЕСТЕР §f" + hp + "/" + max + " HP §7| Ранений: §c" + w + extra));
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!level().isClientSide) {
            ItemStack stack = player.getItemInHand(hand);
            if (player.isShiftKeyDown() || stack.getItem() instanceof MedkitItem) {
                resetTester();
                level().playSound(null, blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7f, 1.4f);
                player.sendSystemMessage(Component.literal("§a[ТЕСТЕР] §fПолностью восстановлен (1000 HP, дырки и ранения очищены)!"));
            } else {
                List<WoundInstance> list = ServerWoundManager.getWounds(this);
                player.sendSystemMessage(Component.literal("§e=== ОТЧЁТ ПО НПС-ТЕСТЕРУ (" + list.size() + " ранений) ==="));
                if (list.isEmpty()) {
                    player.sendSystemMessage(Component.literal("§7Повреждений нет. Стреляйте по разным зонам (горло, грудь, руки, ноги, голова)."));
                } else {
                    int idx = 1;
                    for (WoundInstance wi : list) {
                        String flags = (wi.type().arterialJet ? " §c[СТРУЯ]" : "") + (wi.type().exposesBones ? " §f[КОСТИ]" : "");
                        player.sendSystemMessage(Component.literal("§7" + idx++ + ". §e[" + wi.type().zone.labelRu + "] §f" + wi.type().displayNameRu + flags));
                    }
                }
                player.sendSystemMessage(Component.literal("§8Подсказка: Shift+ПКМ — вылечить | /bodycam ragdoll — тест регдолла."));
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && this.tickCount % 20 == 0) {
            refreshStatusName();
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "tester_controller", 2, state -> {
            return switch (this.getWoundPosture()) {
                case 1 -> state.setAndContinue(THROAT_CLUTCH);
                case 2 -> state.setAndContinue(CHEST_CLUTCH);
                case 3 -> state.setAndContinue(GUT_CLUTCH);
                case 4 -> state.setAndContinue(LARM_HOLD);
                case 5 -> state.setAndContinue(RARM_HOLD);
                case 6 -> state.setAndContinue(LEG_LIMP);
                default -> state.setAndContinue(IDLE_ANIM);
            };
        })
                .triggerableAnim("react_head", RawAnimation.begin().thenPlay("react_head"))
                .triggerableAnim("react_throat", RawAnimation.begin().thenPlay("react_throat"))
                .triggerableAnim("react_chest", RawAnimation.begin().thenPlay("react_chest"))
                .triggerableAnim("react_abdomen", RawAnimation.begin().thenPlay("react_abdomen"))
                .triggerableAnim("react_left_arm", RawAnimation.begin().thenPlay("react_left_arm"))
                .triggerableAnim("react_right_arm", RawAnimation.begin().thenPlay("react_right_arm"))
                .triggerableAnim("react_left_leg", RawAnimation.begin().thenPlay("react_left_leg"))
                .triggerableAnim("react_right_leg", RawAnimation.begin().thenPlay("react_right_leg")));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
