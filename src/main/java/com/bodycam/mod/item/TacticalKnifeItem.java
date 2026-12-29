package com.bodycam.mod.item;

import com.bodycam.mod.client.renderer.BodycamKnifeRenderer;
import com.bodycam.mod.coop.CoopSquadManager;
import com.bodycam.mod.network.HitmarkerPacket;
import com.bodycam.mod.network.ModNetwork;
import com.bodycam.mod.registry.ModSounds;
import com.bodycam.mod.wounds.BodyZone;
import com.bodycam.mod.wounds.ServerWoundManager;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.network.PacketDistributor;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.SingletonGeoAnimatable;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.function.Consumer;

/**
 * 3D GeckoLib Tactical Tanto Combat Knife with:
 * - Left-Click: Fast tactical slash (6.5 dmg)
 * - Right-Click: Heavy tactical stab / Backstab / Throat arterial cut (13.5 - 26.0 dmg!)
 * - H Key: CS/Bodycam-style 3D blade spin & edge inspect!
 */
public class TacticalKnifeItem extends Item implements GeoItem {

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    private static final RawAnimation IDLE_ANIM = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation SLASH_ANIM = RawAnimation.begin().thenPlay("slash");
    private static final RawAnimation STAB_ANIM = RawAnimation.begin().thenPlay("stab");
    private static final RawAnimation INSPECT_ANIM = RawAnimation.begin().thenPlay("inspect");

    private static final BlockParticleOption BLOOD_BURST =
            new BlockParticleOption(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.defaultBlockState());

    public TacticalKnifeItem() {
        super(new Item.Properties().stacksTo(1));
        SingletonGeoAnimatable.registerSyncedAnimatable(this);
    }

    @Override
    public boolean onEntitySwing(ItemStack stack, LivingEntity entity) {
        return true; // Disable blocky vanilla swing — GeckoLib handles smooth 3D slash/stab!
    }

    public void tryInspectServer(ServerLevel level, ServerPlayer player, ItemStack stack) {
        if (player.getCooldowns().isOnCooldown(this)) return;
        if (CoopSquadManager.isDowned(player.getUUID())) return;
        triggerAnim(player, GeoItem.getOrAssignId(stack, level), "knife_controller", "inspect");
        level.playSound(null, player.blockPosition(), ModSounds.KNIFE_INSPECT.get(),
                SoundSource.PLAYERS, 0.75f, 0.96f + level.random.nextFloat() * 0.08f);
    }

    public void tryAttackServer(ServerLevel level, ServerPlayer player, ItemStack stack, boolean heavyStab) {
        if (player.getCooldowns().isOnCooldown(this)) return;
        if (CoopSquadManager.isDowned(player.getUUID())) return;

        player.getCooldowns().addCooldown(this, heavyStab ? 13 : 7);
        triggerAnim(player, GeoItem.getOrAssignId(stack, level), "knife_controller", heavyStab ? "stab" : "slash");

        level.playSound(null, player.blockPosition(), ModSounds.KNIFE_SWING.get(),
                SoundSource.PLAYERS, 0.75f, heavyStab ? 0.85f : 1.15f);

        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        double reach = heavyStab ? 3.4 : 3.1;
        Vec3 end = eye.add(look.scale(reach));

        HitResult blockHit = level.clip(new ClipContext(
                eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 finalEnd = blockHit.getLocation();

        AABB box = player.getBoundingBox().expandTowards(look.scale(reach)).inflate(0.5);
        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
                player, eye, finalEnd, box,
                e -> !e.isSpectator() && e.isPickable() && e instanceof LivingEntity && !e.equals(player),
                eye.distanceToSqr(finalEnd)
        );

        if (entityHit != null && entityHit.getEntity() instanceof LivingEntity target) {
            if (!CoopSquadManager.isFriendlyFireEnabled()
                    && target instanceof ServerPlayer other
                    && !other.getUUID().equals(player.getUUID())) {
                return;
            }

            Vec3 hitLoc = entityHit.getLocation();
            BodyZone zone = BodyZone.detectZone(target, hitLoc);
            boolean throatCut = zone == BodyZone.THROAT;
            boolean headHit = zone == BodyZone.HEAD;

            // Check for tactical backstab (attacking from behind target's facing direction)
            Vec3 targetFwd = Vec3.directionFromRotation(0, target.yBodyRot).normalize();
            boolean backstab = heavyStab && look.dot(targetFwd) > 0.52;

            float damage = heavyStab ? 13.5f : 6.5f;
            if (backstab || (heavyStab && throatCut)) {
                damage = 26.0f;
            } else if (headHit || throatCut) {
                damage *= 1.5f;
            }

            boolean aliveBefore = target.isAlive();
            target.hurt(level.damageSources().playerAttack(player), damage);
            target.invulnerableTime = 0;

            // Inflict realistic anatomical wound (throat cut triggers arterial blood jet!)
            String simCaliber = heavyStab ? "scar_h" : "glock19";
            ServerWoundManager.inflictBulletWound(level, target, player, simCaliber, hitLoc, look, 2.0, false);

            level.playSound(null, target.blockPosition(),
                    throatCut ? ModSounds.KNIFE_STAB_THROAT.get() : ModSounds.KNIFE_STAB_FLESH.get(),
                    SoundSource.PLAYERS, 1.0f, 0.92f + level.random.nextFloat() * 0.16f);

            level.sendParticles(BLOOD_BURST, hitLoc.x, hitLoc.y, hitLoc.z,
                    heavyStab ? 16 : 9, 0.14, 0.14, 0.14, 0.20);

            boolean killed = aliveBefore && !target.isAlive();
            String cs = CoopSquadManager.getCallsign(player.getUUID());
            HitmarkerPacket hm = new HitmarkerPacket(headHit || throatCut || backstab, killed, cs,
                    target.getName().getString(), "Tactical Knife");
            if (killed) {
                ModNetwork.CHANNEL.send(PacketDistributor.ALL.noArg(), hm);
            } else {
                ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), hm);
            }
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "knife_controller", 1,
                state -> state.setAndContinue(IDLE_ANIM))
                .triggerableAnim("slash", SLASH_ANIM)
                .triggerableAnim("stab", STAB_ANIM)
                .triggerableAnim("inspect", INSPECT_ANIM));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            private BodycamKnifeRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (this.renderer == null) {
                    this.renderer = new BodycamKnifeRenderer();
                }
                return this.renderer;
            }
        });
    }
}
