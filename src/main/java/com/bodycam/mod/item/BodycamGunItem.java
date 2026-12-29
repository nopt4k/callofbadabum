package com.bodycam.mod.item;

import com.bodycam.mod.client.renderer.BodycamGunRenderer;
import com.bodycam.mod.coop.CoopSquadManager;
import com.bodycam.mod.entity.RpgRocketEntity;
import com.bodycam.mod.network.HitmarkerPacket;
import com.bodycam.mod.network.ModNetwork;
import com.bodycam.mod.network.WallHolePacket;
import com.bodycam.mod.network.WeaponEffectPacket;
import com.bodycam.mod.wounds.ServerWoundManager;
import com.bodycam.mod.registry.ModSounds;
import com.bodycam.mod.wounds.WoundType;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.common.Tags;
import net.minecraftforge.network.PacketDistributor;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.SingletonGeoAnimatable;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;

public class BodycamGunItem extends Item implements GeoItem {

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final String modelName;
    private final GunStats stats;

    private static final RawAnimation IDLE_ANIM = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation FIRE_ANIM = RawAnimation.begin().thenPlay("fire");
    private static final RawAnimation RELOAD_ANIM = RawAnimation.begin().thenPlay("reload");
    private static final RawAnimation INSPECT_ANIM = RawAnimation.begin().thenPlay("inspect");

    private static final DustParticleOptions BLOOD_SPARK = new DustParticleOptions(new Vector3f(0.75f, 0.04f, 0.04f), 0.9f);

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
            float adsY,
            float effectIntensity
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

    public void tryInspectServer(ServerLevel level, Player player, ItemStack stack) {
        if (player.getCooldowns().isOnCooldown(this)) return;
        if (CoopSquadManager.isDowned(player.getUUID())) return;
        triggerAnim(player, GeoItem.getOrAssignId(stack, level), "gun_controller", "inspect");
        level.playSound(null, player.blockPosition(), ModSounds.GUN_INSPECT_CHECK.get(),
                SoundSource.PLAYERS, 0.85f, 0.96f + level.random.nextFloat() * 0.08f);
    }

    public void tryCycleAttachmentServer(ServerLevel level, ServerPlayer player, ItemStack stack, int slot) {
        if (player.getCooldowns().isOnCooldown(this)) return;
        if (CoopSquadManager.isDowned(player.getUUID())) return;

        int maxVal = AttachmentHelper.getMaxForSlot(modelName, slot);
        if (maxVal <= 0) {
            player.displayClientMessage(Component.literal("§c[ОБВЕСЫ] §7Этот слот недоступен для данного оружия."), true);
            return;
        }

        int current = AttachmentHelper.getSlot(stack, modelName, slot);
        int next = (current + 1) % (maxVal + 1);

        // Survival item check (only enforced if /bodycam freeattachments false and not in Creative)
        if (!AttachmentHelper.isFreeAttachmentsMode() && !player.getAbilities().instabuild) {
            Item prevItem = AttachmentHelper.getPhysicalItem(slot, current);
            Item nextItem = AttachmentHelper.getPhysicalItem(slot, next);
            if (nextItem != null) {
                int foundSlot = -1;
                for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                    if (player.getInventory().getItem(i).is(nextItem)) {
                        foundSlot = i;
                        break;
                    }
                }
                if (foundSlot < 0) {
                    // If missing the next item, allow detaching to 0!
                    if (current != 0) {
                        next = 0;
                    } else {
                        player.displayClientMessage(Component.literal(
                                "§c[ОБВЕСЫ] §fВ инвентаре нет: §e" + nextItem.getDescription().getString()), true);
                        return;
                    }
                } else {
                    player.getInventory().getItem(foundSlot).shrink(1);
                }
            }
            if (prevItem != null) {
                player.getInventory().add(new ItemStack(prevItem));
            }
        }

        AttachmentHelper.setSlot(stack, modelName, slot, next);
        player.getCooldowns().addCooldown(this, 18);

        String slotName = AttachmentHelper.slotKeyName(slot);
        String animName = (next == 0 ? "detach_" : "attach_") + slotName;
        triggerAnim(player, GeoItem.getOrAssignId(stack, level), "gun_controller", animName);

        var snd = (next == 0) ? ModSounds.ATT_DETACH.get()
                : (slot == AttachmentHelper.SLOT_MUZZLE ? ModSounds.ATT_EQUIP_MUZZLE.get()
                : (slot == AttachmentHelper.SLOT_OPTIC ? ModSounds.ATT_EQUIP_OPTIC.get()
                : ModSounds.ATT_EQUIP_GRIP.get()));
        level.playSound(null, player.blockPosition(), snd, SoundSource.PLAYERS, 0.85f, 0.96f + level.random.nextFloat() * 0.08f);

        boolean isPistol = modelName.equals("glock19") || modelName.equals("m1911") || modelName.equals("deagle");
        String label = AttachmentHelper.getSlotLabelRu(slot, next, isPistol);
        player.displayClientMessage(Component.literal(
                (next == 0 ? "§e[СНЯТ ОБВЕС] §7" : "§a[УСТАНОВЛЕН ОБВЕС] §f") + label), true);
    }

    public void tryReloadServer(ServerLevel level, Player player, ItemStack stack) {
        if (player.getCooldowns().isOnCooldown(this)) return;
        if (CoopSquadManager.isDowned(player.getUUID())) return;
        if (getAmmo(stack) >= stats.magSize()) return;

        setAmmo(stack, stats.magSize());
        player.getCooldowns().addCooldown(this, stats.reloadTicks());
        triggerAnim(player, GeoItem.getOrAssignId(stack, level), "gun_controller", "reload");

        level.playSound(null, player.blockPosition(), SoundEvents.IRON_DOOR_CLOSE,
                SoundSource.PLAYERS, 0.7f, 1.55f);
        level.playSound(null, player.blockPosition(), SoundEvents.IRON_TRAPDOOR_OPEN,
                SoundSource.PLAYERS, 0.55f, 1.85f);
    }

    public void tryFireServer(ServerLevel level, ServerPlayer player, ItemStack stack, boolean aiming) {
        if (player.getCooldowns().isOnCooldown(this)) return;
        if (CoopSquadManager.isDowned(player.getUUID())) return;

        int ammo = getAmmo(stack);
        if (ammo <= 0) {
            level.playSound(null, player.blockPosition(), SoundEvents.DISPENSER_FAIL,
                    SoundSource.PLAYERS, 0.65f, 1.9f);
            tryReloadServer(level, player, stack);
            return;
        }

        setAmmo(stack, ammo - 1);
        player.getCooldowns().addCooldown(this, stats.cooldownTicks());
        triggerAnim(player, GeoItem.getOrAssignId(stack, level), "gun_controller", "fire");

        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 muzzle = eye.add(look.scale(0.85)).add(0, -0.10, 0);

        // === RPG-7 LAUNCH ===
        if (stats.rpgLauncher()) {
            RpgRocketEntity rocket = new RpgRocketEntity(level, player);
            rocket.setPos(muzzle.x, muzzle.y, muzzle.z);
            rocket.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0f, 2.3f, 0.35f);
            level.addFreshEntity(rocket);

            Vec3 back = eye.subtract(look.scale(1.1)).add(0, -0.05, 0);
            level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, back.x, back.y, back.z, 10, 0.25, 0.25, 0.25, 0.12);
            level.sendParticles(ParticleTypes.FLAME, back.x, back.y, back.z, 14, 0.2, 0.2, 0.2, 0.18);
            level.sendParticles(ParticleTypes.FLASH, muzzle.x, muzzle.y, muzzle.z, 1, 0, 0, 0, 0);

            level.playSound(null, player.blockPosition(), SoundEvents.FIREWORK_ROCKET_LAUNCH,
                    SoundSource.PLAYERS, 1.8f, 0.55f);
            level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE,
                    SoundSource.PLAYERS, 0.9f, 1.25f);

            ModNetwork.CHANNEL.send(
                    PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(muzzle.x, muzzle.y, muzzle.z, 64.0, level.dimension())),
                    new WeaponEffectPacket(WeaponEffectPacket.TYPE_RPG_LAUNCH, player.getId(),
                            muzzle.x, muzzle.y, muzzle.z, muzzle.x + look.x * 12, muzzle.y + look.y * 12, muzzle.z + look.z * 12, stats.effectIntensity())
            );
            return;
        }

        // === LAYERED GUNSHOT AUDIO ===
        boolean effectiveSuppressed = stats.suppressed() || AttachmentHelper.isSuppressed(stack, modelName);
        if (effectiveSuppressed) {
            level.playSound(null, player.blockPosition(), SoundEvents.CROSSBOW_SHOOT,
                    SoundSource.PLAYERS, 0.7f, 1.75f);
            level.playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH,
                    SoundSource.PLAYERS, 0.4f, 1.95f);
        } else if (stats.pellets() > 1) {
            level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE,
                    SoundSource.PLAYERS, 1.05f, 0.88f);
            level.playSound(null, player.blockPosition(), SoundEvents.FIREWORK_ROCKET_BLAST,
                    SoundSource.PLAYERS, 1.2f, 0.75f);
            level.playSound(null, player.blockPosition(), SoundEvents.CHAIN_BREAK,
                    SoundSource.PLAYERS, 0.75f, 1.6f);
        } else {
            float pitch = stats.damage() >= 10.5f ? 1.12f : 1.72f;
            level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE,
                    SoundSource.PLAYERS, 0.62f, pitch);
            level.playSound(null, player.blockPosition(), SoundEvents.FIREWORK_ROCKET_BLAST,
                    SoundSource.PLAYERS, 0.95f, pitch + 0.25f);
            level.playSound(null, player.blockPosition(), SoundEvents.CHAIN_BREAK,
                    SoundSource.PLAYERS, 0.55f, 1.9f);
        }

        performBallisticShot(level, player, stack, aiming, muzzle);
    }

    private void performBallisticShot(ServerLevel level, ServerPlayer player, ItemStack stack, boolean aiming, Vec3 muzzle) {
        Vec3 eyePos = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        double range = stats.pellets() > 1 ? 52.0 : 150.0;
        float spreadMult = aiming ? 0.28f : 1.0f;
        float actualSpread = stats.spread() * spreadMult * AttachmentHelper.getSpreadMultiplier(stack, modelName);

        level.sendParticles(ParticleTypes.SMOKE, muzzle.x, muzzle.y, muzzle.z,
                stats.pellets() > 1 ? 6 : 3, 0.05, 0.05, 0.05, 0.03);
        boolean effectiveSuppressed = stats.suppressed() || AttachmentHelper.isSuppressed(stack, modelName);
        if (!effectiveSuppressed) {
            level.sendParticles(ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z,
                    stats.pellets() > 1 ? 5 : 2, 0.04, 0.04, 0.04, 0.05);
        }

        boolean anyHit = false;
        boolean anyHeadshot = false;
        boolean anyKill = false;
        String lastVictimName = "";
        Set<Integer> woundedThisShot = new HashSet<>();

        int effectType = effectiveSuppressed ? WeaponEffectPacket.TYPE_SUPPRESSED_SHOT
                : (stats.pellets() > 1 ? WeaponEffectPacket.TYPE_SHOTGUN_BLAST : WeaponEffectPacket.TYPE_RIFLE_SHOT);

        for (int i = 0; i < stats.pellets(); i++) {
            Vec3 dir = look.add(
                    (level.random.nextDouble() - 0.5) * actualSpread,
                    (level.random.nextDouble() - 0.5) * actualSpread,
                    (level.random.nextDouble() - 0.5) * actualSpread
            ).normalize();
            Vec3 endPos = eyePos.add(dir.scale(range));

            BlockHitResult blockHit = level.clip(new ClipContext(
                    eyePos, endPos, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            Vec3 impactPos = blockHit.getLocation();

            AABB box = player.getBoundingBox().expandTowards(dir.scale(range)).inflate(1.0);
            EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
                    player, eyePos, impactPos, box,
                    e -> !e.isSpectator() && e.isPickable() && e instanceof LivingEntity,
                    eyePos.distanceToSqr(impactPos)
            );

            Vec3 finalPos = entityHit != null ? entityHit.getLocation() : impactPos;

            if (i < 3) {
                ModNetwork.CHANNEL.send(
                        PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(muzzle.x, muzzle.y, muzzle.z, 72.0, level.dimension())),
                        new WeaponEffectPacket(effectType, i == 0 ? player.getId() : -1,
                                muzzle.x, muzzle.y, muzzle.z, finalPos.x, finalPos.y, finalPos.z, stats.effectIntensity())
                );
            }

            if (entityHit != null && entityHit.getEntity() instanceof LivingEntity target) {
                if (!CoopSquadManager.isFriendlyFireEnabled()
                        && target instanceof ServerPlayer other
                        && !other.getUUID().equals(player.getUUID())) {
                    continue;
                }

                Vec3 hitLoc = entityHit.getLocation();
                double dist = eyePos.distanceTo(hitLoc);
                boolean headshot = hitLoc.y > target.getY() + target.getBbHeight() * 0.78;
                boolean throatHit = hitLoc.y > target.getY() + target.getBbHeight() * 0.69 && !headshot;
                float dmg = headshot ? stats.damage() * 1.75f : (throatHit ? stats.damage() * 1.45f : stats.damage());

                boolean aliveBefore = target.isAlive();
                target.hurt(level.damageSources().playerAttack(player), dmg);
                target.invulnerableTime = 0;

                // Inflict 1 realistic anatomical wound + 3D bullet hole per shot per target!
                if (woundedThisShot.add(target.getId())) {
                    WoundType w = ServerWoundManager.inflictBulletWound(
                            level, target, player, modelName, hitLoc, dir, dist, false);
                    if (w.arterialJet) {
                        anyHeadshot = true; // highlight arterial crit on hitmarker!
                    }
                }

                double kb = stats.pellets() > 1 ? 0.14 : (stats.damage() >= 10f ? 0.25 : 0.08);
                target.push(dir.x * kb, 0.04, dir.z * kb);

                level.sendParticles(BLOOD_SPARK, hitLoc.x, hitLoc.y, hitLoc.z,
                        headshot ? 12 : 5, 0.12, 0.12, 0.12, 0.06);
                if (headshot) {
                    level.sendParticles(ParticleTypes.CRIT, hitLoc.x, hitLoc.y, hitLoc.z,
                            10, 0.1, 0.1, 0.1, 0.2);
                }

                anyHit = true;
                if (headshot) anyHeadshot = true;
                if (aliveBefore && !target.isAlive()) {
                    anyKill = true;
                    lastVictimName = target.getName().getString();
                }
            } else if (blockHit.getType() == HitResult.Type.BLOCK) {
                BlockPos bpos = blockHit.getBlockPos();
                BlockState state = level.getBlockState(bpos);

                if (state.is(Tags.Blocks.GLASS) || state.is(Tags.Blocks.GLASS_PANES)) {
                    level.destroyBlock(bpos, false, player);
                    level.playSound(null, bpos, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 0.9f, 1.15f);
                } else {
                    // Broadcast persistent 3D bullet hole on walls/blocks!
                    if (i < 4) {
                        float holeSz = stats.damage() >= 10.5f ? 0.22f : (stats.pellets() > 1 ? 0.14f : 0.16f);
                        ModNetwork.CHANNEL.send(
                                PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(impactPos.x, impactPos.y, impactPos.z, 64.0, level.dimension())),
                                new WallHolePacket(impactPos.x, impactPos.y, impactPos.z, blockHit.getDirection().get3DDataValue(), holeSz)
                        );
                    }
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                            impactPos.x, impactPos.y, impactPos.z,
                            stats.pellets() > 1 ? 4 : 9, 0.08, 0.08, 0.08, 0.18);
                    level.sendParticles(ParticleTypes.CRIT, impactPos.x, impactPos.y, impactPos.z,
                            2, 0.05, 0.05, 0.05, 0.14);
                    level.sendParticles(ParticleTypes.SMOKE, impactPos.x, impactPos.y, impactPos.z,
                            2, 0.04, 0.04, 0.04, 0.02);
                    if (i == 0) {
                        level.playSound(null, bpos, SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 0.35f, 1.7f);
                    }
                }
            }
        }

        if (anyHit) {
            String cs = CoopSquadManager.getCallsign(player.getUUID());
            String wName = stack.getHoverName().getString();
            if (wName.length() > 18) wName = wName.substring(0, 18);

            HitmarkerPacket pkt = new HitmarkerPacket(anyHeadshot, anyKill, cs, lastVictimName, wName);
            if (anyKill) {
                ModNetwork.CHANNEL.send(PacketDistributor.ALL.noArg(), pkt);
            } else {
                ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), pkt);
            }
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "gun_controller", 1,
                state -> state.setAndContinue(IDLE_ANIM))
                .triggerableAnim("fire", FIRE_ANIM)
                .triggerableAnim("reload", RELOAD_ANIM)
                .triggerableAnim("inspect", INSPECT_ANIM)
                .triggerableAnim("attach_optic", RawAnimation.begin().thenPlay("attach_optic"))
                .triggerableAnim("detach_optic", RawAnimation.begin().thenPlay("detach_optic"))
                .triggerableAnim("attach_muzzle", RawAnimation.begin().thenPlay("attach_muzzle"))
                .triggerableAnim("detach_muzzle", RawAnimation.begin().thenPlay("detach_muzzle"))
                .triggerableAnim("attach_grip", RawAnimation.begin().thenPlay("attach_grip"))
                .triggerableAnim("detach_grip", RawAnimation.begin().thenPlay("detach_grip"))
                .triggerableAnim("attach_side", RawAnimation.begin().thenPlay("attach_side"))
                .triggerableAnim("detach_side", RawAnimation.begin().thenPlay("detach_side")));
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
