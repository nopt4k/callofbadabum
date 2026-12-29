package com.bodycam.mod.wounds;

import com.bodycam.mod.BodycamMod;
import com.bodycam.mod.entity.BallisticTesterEntity;
import com.bodycam.mod.entity.TacticalEnemyEntity;
import com.bodycam.mod.network.ModNetwork;
import com.bodycam.mod.network.RagdollSpawnPacket;
import com.bodycam.mod.network.WoundSyncPacket;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import com.bodycam.mod.registry.ModSounds;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.server.ServerLifecycleHooks;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Mod.EventBusSubscriber(modid = BodycamMod.MOD_ID)
public class ServerWoundManager {

    private static final int MAX_WOUNDS_PER_ENTITY = 28;
    private record LastHitMeta(Vec3 impulse, BodyZone zone, int detachedMask) {}
    private static final Map<Integer, List<WoundInstance>> ENTITY_WOUNDS = new ConcurrentHashMap<>();
    private static final Map<Integer, LastHitMeta> LAST_HITS = new ConcurrentHashMap<>();
    private static int bleedTickCounter = 0;

    private static final DustParticleOptions ARTERIAL_CRIMSON = new DustParticleOptions(new Vector3f(0.92f, 0.03f, 0.05f), 1.0f);
    private static final BlockParticleOption BONE_SPLINTERS = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState());
    private static final BlockParticleOption FLESH_GORE = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.NETHER_WART_BLOCK.defaultBlockState());
    private static final BlockParticleOption BLOOD_DROPS = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.defaultBlockState());

    public static List<WoundInstance> getWounds(LivingEntity entity) {
        return ENTITY_WOUNDS.getOrDefault(entity.getId(), List.of());
    }

    public static void clearAllWounds(LivingEntity entity) {
        ENTITY_WOUNDS.remove(entity.getId());
        syncWounds(entity);
    }

    public static int healWounds(LivingEntity entity, int maxCount, boolean stopAllArterial) {
        List<WoundInstance> list = ENTITY_WOUNDS.get(entity.getId());
        if (list == null || list.isEmpty()) return 0;

        int removed = 0;
        if (stopAllArterial) {
            Iterator<WoundInstance> it = list.iterator();
            while (it.hasNext()) {
                if (it.next().type().arterialJet) {
                    it.remove();
                    removed++;
                }
            }
        }
        while (!list.isEmpty() && removed < maxCount) {
            list.remove(list.size() - 1);
            removed++;
        }
        if (list.isEmpty()) {
            ENTITY_WOUNDS.remove(entity.getId());
        }
        if (entity instanceof BallisticTesterEntity tester) {
            tester.setWoundCount(list.size());
        } else if (entity instanceof TacticalEnemyEntity enemy && list.isEmpty()) {
            enemy.resetVisualWounds();
        }
        syncWounds(entity);
        return removed;
    }

    /**
     * Inflicts one of the 58 realistic bullet wounds on ANY target (NPC Tester, mob, or player!),
     * computes exact 3D body-local bullet hole coordinates, triggers exposed bones / throat jet,
     * and syncs to all 4+ co-op clients.
     */
    public static WoundType inflictBulletWound(ServerLevel level, LivingEntity target, ServerPlayer attacker,
                                               String weaponId, Vec3 hitPos, Vec3 shotDir,
                                               double distance, boolean explosive) {
        BodyZone zone = BodyZone.detectZone(target, hitPos);
        WoundType wound = WoundType.pickWound(zone, weaponId, distance, explosive, level.random);
        applyWoundInternal(level, target, attacker, wound, hitPos, shotDir);
        return wound;
    }

    public static void inflictSpecificZoneWound(ServerLevel level, LivingEntity target, BodyZone zone, String weaponId, double distance) {
        double h = target.getBbHeight();
        double yFrac = switch (zone) {
            case HEAD -> 0.88;
            case THROAT -> 0.74;
            case CHEST -> 0.62;
            case ABDOMEN -> 0.48;
            case LEFT_ARM, RIGHT_ARM -> 0.58;
            case LEFT_LEG, RIGHT_LEG -> 0.28;
        };
        double yawRad = Math.toRadians(target.yBodyRot);
        double fwdX = -Math.sin(yawRad);
        double fwdZ = Math.cos(yawRad);
        double rightX = -Math.cos(yawRad);
        double rightZ = -Math.sin(yawRad);
        double side = switch (zone) {
            case LEFT_ARM -> -0.30;
            case RIGHT_ARM -> 0.30;
            case LEFT_LEG -> -0.14;
            case RIGHT_LEG -> 0.14;
            default -> 0.0;
        };
        Vec3 hitPos = new Vec3(
                target.getX() + fwdX * 0.22 + rightX * side,
                target.getY() + h * yFrac,
                target.getZ() + fwdZ * 0.22 + rightZ * side
        );
        Vec3 shotDir = new Vec3(-fwdX, 0, -fwdZ);
        WoundType wound = WoundType.pickWound(zone, weaponId, distance, false, level.random);
        applyWoundInternal(level, target, null, wound, hitPos, shotDir);
    }

    private static void applyWoundInternal(ServerLevel level, LivingEntity target, ServerPlayer attacker,
                                           WoundType wound, Vec3 hitPos, Vec3 shotDir) {
        // Compute entity-local coordinates so bullet hole rotates smoothly with the entity!
        double dx = hitPos.x - target.getX();
        double dy = Mth.clamp(hitPos.y - target.getY(), 0.12, target.getBbHeight() - 0.08);
        double dz = hitPos.z - target.getZ();

        double yawRad = Math.toRadians(target.yBodyRot);
        double cos = Math.cos(yawRad);
        double sin = Math.sin(yawRad);

        // Rotate world (dx, dz) into entity body-local frame (localZ = forward, localX = left)
        double localX = dx * cos + dz * sin;
        double localZ = -dx * sin + dz * cos;

        // Clamp decal onto the surface radius of the body zone so it's clearly visible on the skin!
        double surfRadius = switch (wound.zone) {
            case HEAD -> 0.255;
            case THROAT -> 0.135;
            case CHEST, ABDOMEN -> 0.155;
            case LEFT_ARM, RIGHT_ARM -> 0.38;
            case LEFT_LEG, RIGHT_LEG -> 0.18;
        };

        // Compute outward surface normal from shot direction (opposite of incoming bullet!)
        double inX = -shotDir.x;
        double inZ = -shotDir.z;
        double normLocalX = inX * cos + inZ * sin;
        double normLocalZ = -inX * sin + inZ * cos;
        double nLen = Math.hypot(normLocalX, normLocalZ);
        if (nLen < 0.001) {
            normLocalX = 0;
            normLocalZ = 1;
        } else {
            normLocalX /= nLen;
            normLocalZ /= nLen;
        }

        // Snap bullet hole flush to outer body silhouette
        float clampedX = (float) Mth.clamp(localX, -0.36, 0.36);
        float clampedZ = (float) (normLocalZ * surfRadius);
        if (Math.abs(normLocalX) > Math.abs(normLocalZ)) {
            clampedX = (float) (Math.signum(normLocalX) * Math.max(0.24, surfRadius));
            clampedZ = (float) Mth.clamp(localZ, -0.14, 0.14);
        }

        WoundInstance inst = new WoundInstance(
                wound,
                clampedX,
                (float) dy,
                clampedZ,
                (float) normLocalX,
                (float) normLocalZ,
                level.random.nextFloat() * 360.0f
        );

        List<WoundInstance> list = ENTITY_WOUNDS.computeIfAbsent(target.getId(), k -> new ArrayList<>());
        list.add(inst);
        while (list.size() > MAX_WOUNDS_PER_ENTITY) {
            list.remove(0);
        }

        // Update Ballistic Tester NPC 3D skeleton visibility & animations!
        if (target instanceof BallisticTesterEntity tester) {
            if (wound.exposesBones) {
                tester.markBoneExposed(wound.zone);
            }
            if (wound.arterialJet) {
                tester.markZoneArterial(wound.zone);
            }
            tester.setWoundCount(list.size());
            tester.triggerZoneReaction(wound.zone, wound.severity, wound.arterialJet);
            if (attacker != null) {
                String tag = (wound.arterialJet ? " §c[СТРУЯ КРОВИ]" : "") + (wound.exposesBones ? " §f[ВИДНЫ КОСТИ]" : "");
                attacker.displayClientMessage(Component.literal(
                        "§e[" + wound.zone.labelRu + "] §f" + wound.displayNameRu + tag), true);
            }
        } else if (target instanceof TacticalEnemyEntity enemy) {
            if (wound.exposesBones) {
                enemy.markBoneExposed(wound.zone);
            }
            if (wound.arterialJet) {
                enemy.markZoneArterial(wound.zone);
            }
            enemy.triggerZoneReaction(wound.zone, wound.severity, wound.arterialJet);
            if (attacker != null) {
                enemy.onShotByPlayer(attacker);
            }
        }

        // Notify player if THEY got wounded!
        if (target instanceof ServerPlayer victimPlayer) {
            String tag = (wound.arterialJet ? " §c[АРТЕРИАЛЬНАЯ СТРУЯ!]" : "")
                    + (wound.exposesBones ? " §f[ОТКРЫТЫЙ ПЕРЕЛОМ/КОСТИ!]" : "")
                    + (wound.fracture && !wound.exposesBones ? " §6[ПЕРЕЛОМ]" : "");
            victimPlayer.displayClientMessage(Component.literal(
                    "§cРАНЕНИЕ [" + wound.zone.labelRu + "]: §f" + wound.displayNameRu + tag), true);
        }

        // REALISTIC LAYERED IMPACT, TRAUMA & VOCAL PAIN SOUNDS!
        float pVar = 0.92f + level.random.nextFloat() * 0.16f;
        if (wound.exposesBones) {
            level.sendParticles(BONE_SPLINTERS, hitPos.x, hitPos.y, hitPos.z, 24, 0.18, 0.18, 0.18, 0.26);
            level.sendParticles(FLESH_GORE, hitPos.x, hitPos.y, hitPos.z, 26, 0.22, 0.22, 0.22, 0.24);
            level.sendParticles(BLOOD_DROPS, hitPos.x, hitPos.y, hitPos.z, 20, 0.20, 0.18, 0.20, 0.28);
            level.playSound(null, target.blockPosition(), ModSounds.HIT_BONE_SHATTER.get(), SoundSource.PLAYERS, 1.25f, pVar);
            level.playSound(null, target.blockPosition(), ModSounds.HIT_FLESH.get(), SoundSource.PLAYERS, 1.0f, 0.85f);
            level.playSound(null, target.blockPosition(), ModSounds.NPC_PAIN_HEAVY.get(), SoundSource.HOSTILE, 0.95f, pVar);
        } else if (wound.arterialJet) {
            level.sendParticles(ARTERIAL_CRIMSON, hitPos.x, hitPos.y, hitPos.z, 26, 0.12, 0.12, 0.12, 0.14);
            level.sendParticles(BLOOD_DROPS, hitPos.x, hitPos.y, hitPos.z, 18, 0.12, 0.12, 0.12, 0.22);
            level.playSound(null, target.blockPosition(), ModSounds.HIT_THROAT.get(), SoundSource.PLAYERS, 1.20f, pVar);
            level.playSound(null, target.blockPosition(), ModSounds.HIT_FLESH.get(), SoundSource.PLAYERS, 0.85f, pVar);
            level.playSound(null, target.blockPosition(), ModSounds.NPC_PAIN_HEAVY.get(), SoundSource.HOSTILE, 0.90f, 0.82f);
        } else if (wound.zone == BodyZone.HEAD) {
            level.sendParticles(BLOOD_DROPS, hitPos.x, hitPos.y, hitPos.z, 14, 0.12, 0.12, 0.12, 0.18);
            level.playSound(null, target.blockPosition(), ModSounds.HIT_HEADSHOT.get(), SoundSource.PLAYERS, 1.20f, pVar);
            level.playSound(null, target.blockPosition(), ModSounds.NPC_PAIN_HEAVY.get(), SoundSource.HOSTILE, 0.80f, pVar);
        } else {
            level.sendParticles(BLOOD_DROPS, hitPos.x, hitPos.y, hitPos.z, 10, 0.10, 0.10, 0.10, 0.15);
            level.playSound(null, target.blockPosition(), ModSounds.HIT_FLESH.get(), SoundSource.PLAYERS, 1.05f, pVar);
            level.playSound(null, target.blockPosition(),
                    wound.severity >= 3 ? ModSounds.NPC_PAIN_HEAVY.get() : ModSounds.NPC_PAIN_LIGHT.get(),
                    SoundSource.HOSTILE, 0.85f, pVar);
        }

        // Record killing-shot kinetic vector for 3D Ragdoll physics!
        double impPower = wound.exposesBones ? 0.72 : (wound.severity >= 3 ? 0.42 : 0.25);
        int detachMask = 0;
        if (wound.exposesBones) {
            // Point-blank shotgun blast can tear off the hit limb or head!
            detachMask = switch (wound.zone) {
                case HEAD -> RagdollSpawnPacket.DETACH_HEAD;
                case LEFT_ARM -> RagdollSpawnPacket.DETACH_LEFT_ARM;
                case RIGHT_ARM -> RagdollSpawnPacket.DETACH_RIGHT_ARM;
                case LEFT_LEG -> RagdollSpawnPacket.DETACH_LEFT_LEG;
                case RIGHT_LEG -> RagdollSpawnPacket.DETACH_RIGHT_LEG;
                default -> 0;
            };
        }
        LAST_HITS.put(target.getId(), new LastHitMeta(
                new Vec3(shotDir.x * impPower, 0.16, shotDir.z * impPower), wound.zone, detachMask));

        // Realistic physical hit-zone reaction on ALL enemies (head snap, shoulder twist, leg stumble!)
        if (!(target instanceof BallisticTesterEntity) && !(target instanceof ServerPlayer)) {
            switch (wound.zone) {
                case HEAD -> target.setXRot(Mth.clamp(target.getXRot() - 28f, -85f, 85f));
                case LEFT_ARM -> target.yBodyRot += 24f;
                case RIGHT_ARM -> target.yBodyRot -= 24f;
                case LEFT_LEG, RIGHT_LEG -> {
                    target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2, false, false));
                    target.push(shotDir.x * 0.18, -0.08, shotDir.z * 0.18);
                }
                case CHEST, ABDOMEN -> target.push(shotDir.x * 0.22, 0.06, shotDir.z * 0.22);
                case THROAT -> target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1, false, false));
            }
        }

        // Apply immediate gameplay trauma effects (fractures, concussions)
        applyInstantTrauma(target, wound);
        syncWounds(target);
    }

    private static void applyInstantTrauma(LivingEntity target, WoundType wound) {
        if (target instanceof BallisticTesterEntity) return; // Tester stays standing firmly!
        if (wound.zone == BodyZone.HEAD && wound.fracture) {
            target.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 90, 0, false, false));
        }
        if ((wound.zone == BodyZone.LEFT_LEG || wound.zone == BodyZone.RIGHT_LEG) && wound.fracture) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200, wound.exposesBones ? 2 : 1, false, false));
        }
        if ((wound.zone == BodyZone.LEFT_ARM || wound.zone == BodyZone.RIGHT_ARM) && wound.fracture) {
            target.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 200, 1, false, false));
        }
        if (wound.zone == BodyZone.CHEST && wound.severity >= 3) {
            target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 160, 0, false, false));
        }
    }

    public static void syncWounds(LivingEntity entity) {
        if (entity.level().isClientSide) return;
        List<WoundInstance> list = ENTITY_WOUNDS.getOrDefault(entity.getId(), List.of());
        ModNetwork.CHANNEL.send(
                PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> entity),
                new WoundSyncPacket(entity.getId(), list)
        );
    }

    @SubscribeEvent
    public static void onPlayerHurtByMobsOrExplosions(LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.isCreative() || event.getAmount() < 1.5f) return;

        // Avoid duplicating wounds already applied by BodycamGunItem directly
        if (event.getSource().getEntity() instanceof ServerPlayer) return;
        String msgId = event.getSource().getMsgId();
        if (msgId.equals("starve") || msgId.equals("drown") || msgId.equals("magic") || msgId.equals("generic")) return;

        ServerLevel level = player.serverLevel();
        boolean explosive = msgId.contains("explosion");
        BodyZone randomZone = BodyZone.values()[level.random.nextInt(BodyZone.values().length)];
        String simWeapon = event.getAmount() >= 8.0f ? "m870" : (event.getAmount() >= 5.0f ? "scar_h" : "ak12");
        double simDist = event.getAmount() >= 8.0f ? 5.0 : 15.0;
        inflictSpecificZoneWound(level, player, randomZone, simWeapon, explosive ? 3.0 : simDist);
    }

    public static int resolveRagdollSkin(LivingEntity entity) {
        if (entity instanceof BallisticTesterEntity) return RagdollSpawnPacket.SKIN_TESTER;
        if (entity instanceof TacticalEnemyEntity enemy) {
            return switch (enemy.getRole()) {
                case ASSAULT -> RagdollSpawnPacket.SKIN_ENEMY_ASSAULT;
                case MEDIC -> RagdollSpawnPacket.SKIN_ENEMY_MEDIC;
                case SHOTGUNNER -> RagdollSpawnPacket.SKIN_ENEMY_SHOTGUN;
                case RPG -> RagdollSpawnPacket.SKIN_ENEMY_RPG;
            };
        }
        if (entity instanceof Drowned) return RagdollSpawnPacket.SKIN_DROWNED;
        if (entity instanceof Husk) return RagdollSpawnPacket.SKIN_HUSK;
        if (entity instanceof Zombie) return RagdollSpawnPacket.SKIN_ZOMBIE;
        if (entity instanceof AbstractSkeleton) return RagdollSpawnPacket.SKIN_SKELETON;
        if (entity instanceof AbstractIllager) return RagdollSpawnPacket.SKIN_PILLAGER;
        if (entity instanceof AbstractPiglin) return RagdollSpawnPacket.SKIN_PIGLIN;
        if (entity instanceof Player || entity instanceof AbstractVillager) return RagdollSpawnPacket.SKIN_STEVE;
        return -1;
    }

    public static int rollExplosionDismemberMask(double dist, double radius, net.minecraft.util.RandomSource rand) {
        if (dist <= radius * 0.42) {
            // Direct / close explosion -> blows off 3 to 5 limbs (head, arms, legs)!
            int mask = RagdollSpawnPacket.DETACH_LEFT_ARM | RagdollSpawnPacket.DETACH_RIGHT_ARM;
            if (rand.nextFloat() < 0.80f) mask |= RagdollSpawnPacket.DETACH_HEAD;
            if (rand.nextFloat() < 0.85f) mask |= RagdollSpawnPacket.DETACH_LEFT_LEG;
            if (rand.nextFloat() < 0.85f) mask |= RagdollSpawnPacket.DETACH_RIGHT_LEG;
            return mask;
        }
        if (dist <= radius * 0.78) {
            // Medium blast -> tears off 1 to 3 limbs!
            int[] bits = {
                    RagdollSpawnPacket.DETACH_HEAD,
                    RagdollSpawnPacket.DETACH_LEFT_ARM,
                    RagdollSpawnPacket.DETACH_RIGHT_ARM,
                    RagdollSpawnPacket.DETACH_LEFT_LEG,
                    RagdollSpawnPacket.DETACH_RIGHT_LEG
            };
            int mask = 0;
            for (int b : bits) {
                if (rand.nextFloat() < 0.52f) mask |= b;
            }
            if (mask == 0) mask = bits[rand.nextInt(bits.length)];
            return mask;
        }
        return rand.nextFloat() < 0.35f ? RagdollSpawnPacket.DETACH_LEFT_LEG : 0;
    }

    public static void markExplosiveImpact(int entityId, Vec3 impulse, BodyZone zone, int detachedMask) {
        LAST_HITS.put(entityId, new LastHitMeta(impulse, zone, detachedMask));
    }

    public static void broadcastRagdoll(ServerLevel level, LivingEntity entity, Vec3 impulse, BodyZone zone) {
        broadcastRagdoll(level, entity, impulse, zone, 0);
    }

    public static void broadcastRagdoll(ServerLevel level, LivingEntity entity, Vec3 impulse, BodyZone zone, int detachedMask) {
        int skin = resolveRagdollSkin(entity);
        if (skin < 0) return;

        int bonesMask = (entity instanceof BallisticTesterEntity t) ? t.getExposedBonesMask()
                : ((entity instanceof TacticalEnemyEntity te) ? te.getExposedBonesMask() : 0);
        boolean throatArt = ((entity instanceof BallisticTesterEntity t) && t.isZoneArterial(BodyZone.THROAT))
                || ((entity instanceof TacticalEnemyEntity te) && te.isZoneArterial(BodyZone.THROAT));
        List<WoundInstance> wounds = ENTITY_WOUNDS.get(entity.getId());
        if (wounds != null) {
            for (WoundInstance w : wounds) {
                if (w.type().exposesBones) bonesMask |= w.type().zone.mask();
                if (w.type().arterialJet && w.type().zone == BodyZone.THROAT) throatArt = true;
            }
        }

        ModNetwork.CHANNEL.send(
                PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(
                        entity.getX(), entity.getY(), entity.getZ(), 72.0, level.dimension())),
                new RagdollSpawnPacket(
                        entity.getId(), skin,
                        entity.getX(), entity.getY(), entity.getZ(),
                        entity.yBodyRot,
                        impulse.x, impulse.y, impulse.z,
                        zone.ordinal(), bonesMask, throatArt, detachedMask
                )
        );
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        LivingEntity entity = event.getEntity();
        if (!entity.level().isClientSide && entity.level() instanceof ServerLevel sl) {
            LastHitMeta meta = LAST_HITS.remove(entity.getId());
            Vec3 imp = meta != null ? meta.impulse : entity.getDeltaMovement().scale(1.6).add(0, 0.14, 0);
            int detachMask = meta != null ? meta.detachedMask : 0;
            if (event.getSource().getMsgId().contains("explosion")) {
                imp = imp.scale(1.85).add(0, 0.45, 0);
                if (detachMask == 0) {
                    detachMask = rollExplosionDismemberMask(2.0, 7.0, sl.random);
                }
            }
            BodyZone z = meta != null ? meta.zone : BodyZone.CHEST;
            broadcastRagdoll(sl, entity, imp, z, detachMask);
        }
        ENTITY_WOUNDS.remove(entity.getId());
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            clearAllWounds(sp);
        }
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof LivingEntity living && event.getEntity() instanceof ServerPlayer sp) {
            List<WoundInstance> list = ENTITY_WOUNDS.get(living.getId());
            if (list != null && !list.isEmpty()) {
                ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp),
                        new WoundSyncPacket(living.getId(), list));
            }
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        bleedTickCounter++;
        if (bleedTickCounter < 40) return; // Every 2 seconds
        bleedTickCounter = 0;

        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;

        // Tick ongoing bleeding & fracture debuffs for wounded players
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (!sp.isAlive() || sp.isCreative() || sp.isSpectator()) continue;
            List<WoundInstance> wounds = ENTITY_WOUNDS.get(sp.getId());
            if (wounds == null || wounds.isEmpty()) continue;

            float totalBleed = 0f;
            boolean legFracture = false;
            boolean armFracture = false;
            boolean arterial = false;

            for (WoundInstance wi : wounds) {
                totalBleed += wi.type().bleedDps;
                if (wi.type().arterialJet) arterial = true;
                if (wi.type().fracture && (wi.type().zone == BodyZone.LEFT_LEG || wi.type().zone == BodyZone.RIGHT_LEG)) {
                    legFracture = true;
                }
                if (wi.type().fracture && (wi.type().zone == BodyZone.LEFT_ARM || wi.type().zone == BodyZone.RIGHT_ARM)) {
                    armFracture = true;
                }
            }

            if (legFracture) {
                sp.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1, false, false));
            }
            if (armFracture) {
                sp.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 60, 0, false, false));
            }
            // Arterial or heavy bleeding slowly drains HP (cap per tick so player has time to bandage!)
            if (arterial || totalBleed >= 1.2f) {
                float dmg = Math.min(2.0f, Math.max(0.5f, totalBleed * 0.45f));
                if (sp.getHealth() > 1.5f) {
                    sp.hurt(sp.damageSources().generic(), dmg);
                }
            }
        }
    }
}
