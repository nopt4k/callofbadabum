package com.bodycam.mod.client.ragdoll;

import com.bodycam.mod.network.RagdollSpawnPacket;
import com.bodycam.mod.registry.ModSounds;
import com.bodycam.mod.wounds.BodyZone;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/**
 * Persistent Multi-Limb Articulated 3D Ragdoll & Explosive Dismemberment Engine!
 * - Bodies STAY permanently on the battlefield (up to 64 persistent corpses, configurable via /bodycam).
 * - Explosions (Frag Grenades, RPG-7, TNT) literally BLOW LIMBS OFF (head, arms, legs fly across the room,
 *   bounce off walls/floors with blood trails and bloody bone stumps!).
 * - Already lying corpses can also be shot OR blasted apart by later grenades/RPGs!
 */
public class RagdollPhysicsManager {

    private static int maxRagdolls = 64;
    private static boolean persistentCorpses = true;
    private static final int TEMP_LIFETIME_TICKS = 900; // only used if persistentCorpses == false

    private static final DustParticleOptions BLOOD_POOL = new DustParticleOptions(new Vector3f(0.75f, 0.02f, 0.03f), 0.95f);
    private static final DustParticleOptions BLOOD_TRAIL = new DustParticleOptions(new Vector3f(0.88f, 0.02f, 0.04f), 0.72f);
    private static final BlockParticleOption BLOOD_SPLAT = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.defaultBlockState());
    private static final BlockParticleOption BONE_CHIP = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState());

    public static final class LimbNode {
        public double x, y, z;
        public double prevX, prevY, prevZ;
        public double vx, vy, vz;
        public float halfW, halfH, halfD;
        public float rotX, rotY, rotZ;
        public float vRotX, vRotY, vRotZ;
        public boolean hitFloor;
        public boolean detached;
        public int detachedTicks;
        public int sleepTicks;

        public LimbNode(double x, double y, double z, float hw, float hh, float hd) {
            this.x = x; this.y = y; this.z = z;
            this.prevX = x; this.prevY = y; this.prevZ = z;
            this.halfW = hw; this.halfH = hh; this.halfD = hd;
        }

        public void wake() {
            this.sleepTicks = 0;
        }
    }

    public static final class RagdollInstance {
        public final int sourceEntityId;
        public final int skinType;
        public final int exposedBonesMask;
        public final boolean throatArterial;
        public int detachedMask;

        public final LimbNode torso;
        public final LimbNode head;
        public final LimbNode leftArm;
        public final LimbNode rightArm;
        public final LimbNode leftLeg;
        public final LimbNode rightLeg;
        public final LimbNode[] allLimbs;

        public int ageTicks = 0;
        public boolean thudPlayed = false;

        public RagdollInstance(RagdollSpawnPacket pkt) {
            this.sourceEntityId = pkt.entityId();
            this.skinType = pkt.skinType();
            this.exposedBonesMask = pkt.exposedBonesMask();
            this.throatArterial = pkt.throatArterial();
            this.detachedMask = pkt.detachedMask();

            double yawRad = Math.toRadians(pkt.bodyYaw());
            double rx = -Math.cos(yawRad);
            double rz = -Math.sin(yawRad);

            double bx = pkt.x(), by = pkt.y(), bz = pkt.z();
            this.torso    = new LimbNode(bx, by + 1.12, bz, 0.25f, 0.36f, 0.14f);
            this.head     = new LimbNode(bx, by + 1.72, bz, 0.24f, 0.24f, 0.24f);
            this.leftArm  = new LimbNode(bx - rx * 0.36, by + 1.12, bz - rz * 0.36, 0.12f, 0.35f, 0.12f);
            this.rightArm = new LimbNode(bx + rx * 0.36, by + 1.12, bz + rz * 0.36, 0.12f, 0.35f, 0.12f);
            this.leftLeg  = new LimbNode(bx - rx * 0.13, by + 0.38, bz - rz * 0.13, 0.12f, 0.36f, 0.12f);
            this.rightLeg = new LimbNode(bx + rx * 0.13, by + 0.38, bz + rz * 0.13, 0.12f, 0.36f, 0.12f);
            this.allLimbs = new LimbNode[]{torso, head, leftArm, rightArm, leftLeg, rightLeg};

            for (LimbNode n : allLimbs) {
                n.rotY = pkt.bodyYaw();
            }

            // Apply anatomical killing-shot impulse
            BodyZone hitZone = BodyZone.byOrdinal(pkt.hitZoneOrdinal());
            double ix = pkt.impX(), iy = pkt.impY(), iz = pkt.impZ();

            for (LimbNode n : allLimbs) {
                n.vx = ix * 0.55 + (Math.random() - 0.5) * 0.08;
                n.vy = Math.max(0.04, iy * 0.48) + (Math.random() - 0.5) * 0.05;
                n.vz = iz * 0.55 + (Math.random() - 0.5) * 0.08;
                n.vRotX = (float) ((Math.random() - 0.5) * 16.0);
                n.vRotY = (float) ((Math.random() - 0.5) * 14.0);
                n.vRotZ = (float) ((Math.random() - 0.5) * 16.0);
            }

            switch (hitZone) {
                case HEAD -> {
                    head.vx += ix * 1.45; head.vy += 0.24; head.vz += iz * 1.45;
                    head.vRotX += 26f;
                    torso.vx += ix * 0.45; torso.vz += iz * 0.45;
                }
                case THROAT -> {
                    head.vx += ix * 0.85; head.vz += iz * 0.85;
                    torso.vy -= 0.08;
                    leftArm.vy += 0.14; rightArm.vy += 0.14;
                }
                case CHEST, ABDOMEN -> {
                    torso.vx += ix * 1.25; torso.vy += 0.18; torso.vz += iz * 1.25;
                    torso.vRotX += 18f;
                }
                case LEFT_ARM -> {
                    leftArm.vx += ix * 1.4; leftArm.vz += iz * 1.4;
                    torso.vRotY += 22f;
                }
                case RIGHT_ARM -> {
                    rightArm.vx += ix * 1.4; rightArm.vz += iz * 1.4;
                    torso.vRotY -= 22f;
                }
                case LEFT_LEG, RIGHT_LEG -> {
                    leftLeg.vx += ix * 1.35; leftLeg.vy += 0.15; leftLeg.vz += iz * 1.35;
                    rightLeg.vx += ix * 1.35; rightLeg.vy += 0.15; rightLeg.vz += iz * 1.35;
                    torso.vRotX -= 22f;
                }
            }

            // Apply EXPLOSIVE LIMB DISMEMBERMENT (severed limbs launch violently outward & tumble!)
            applyDetachedFlags(this.detachedMask, new Vec3(ix, Math.max(0.28, iy), iz), 1.0);
        }

        public void applyDetachedFlags(int mask, Vec3 blastDir, double power) {
            this.detachedMask |= mask;
            launchIfDetached(head,     (mask & RagdollSpawnPacket.DETACH_HEAD) != 0,      blastDir, power, 0.0,  0.42, 0.0);
            launchIfDetached(leftArm,  (mask & RagdollSpawnPacket.DETACH_LEFT_ARM) != 0,  blastDir, power, -0.45, 0.30, 0.25);
            launchIfDetached(rightArm, (mask & RagdollSpawnPacket.DETACH_RIGHT_ARM) != 0, blastDir, power,  0.45, 0.30, -0.25);
            launchIfDetached(leftLeg,  (mask & RagdollSpawnPacket.DETACH_LEFT_LEG) != 0,  blastDir, power, -0.35, 0.24, -0.35);
            launchIfDetached(rightLeg, (mask & RagdollSpawnPacket.DETACH_RIGHT_LEG) != 0, blastDir, power,  0.35, 0.24,  0.35);
        }

        private void launchIfDetached(LimbNode limb, boolean newlyDetached, Vec3 blastDir, double power,
                                      double radX, double radY, double radZ) {
            if (!newlyDetached) return;
            limb.detached = true;
            limb.detachedTicks = 0;
            limb.wake();
            double spread = 0.65 * power;
            limb.vx += blastDir.x * 0.85 + (radX + (Math.random() - 0.5) * 0.75) * spread;
            limb.vy += Math.max(0.24, blastDir.y * 0.65) + (radY + Math.random() * 0.35) * spread;
            limb.vz += blastDir.z * 0.85 + (radZ + (Math.random() - 0.5) * 0.75) * spread;
            limb.vRotX = (float) ((Math.random() - 0.5) * 58.0);
            limb.vRotY = (float) ((Math.random() - 0.5) * 58.0);
            limb.vRotZ = (float) ((Math.random() - 0.5) * 58.0);
        }
    }

    private static final List<RagdollInstance> RAGDOLLS = new ArrayList<>();
    private static final Set<Integer> HIDDEN_DEAD_IDS = new HashSet<>();

    public static void setPersistentCorpses(boolean persist) {
        persistentCorpses = persist;
    }

    public static boolean isPersistentCorpses() {
        return persistentCorpses;
    }

    public static void setMaxRagdolls(int max) {
        maxRagdolls = Math.max(4, Math.min(200, max));
        synchronized (RAGDOLLS) {
            while (RAGDOLLS.size() > maxRagdolls) {
                RagdollInstance old = RAGDOLLS.remove(0);
                HIDDEN_DEAD_IDS.remove(old.sourceEntityId);
            }
        }
    }

    public static int getActiveCount() {
        synchronized (RAGDOLLS) {
            return RAGDOLLS.size();
        }
    }

    public static void clearAll() {
        synchronized (RAGDOLLS) {
            RAGDOLLS.clear();
            HIDDEN_DEAD_IDS.clear();
        }
    }

    public static void spawnRagdoll(RagdollSpawnPacket pkt) {
        Minecraft mc = Minecraft.getInstance();
        synchronized (RAGDOLLS) {
            if (HIDDEN_DEAD_IDS.contains(pkt.entityId())) return;
            while (RAGDOLLS.size() >= maxRagdolls) {
                RagdollInstance old = RAGDOLLS.remove(0);
                HIDDEN_DEAD_IDS.remove(old.sourceEntityId);
            }
            RAGDOLLS.add(new RagdollInstance(pkt));
            HIDDEN_DEAD_IDS.add(pkt.entityId());
        }
        // Visceral dismemberment gore burst + sound when limbs fly off!
        if (pkt.detachedMask() != 0 && mc.level != null) {
            mc.level.playLocalSound(pkt.x(), pkt.y() + 1.0, pkt.z(), ModSounds.DISMEMBER_RIP.get(),
                    SoundSource.PLAYERS, 1.15f, 0.90f + (float) Math.random() * 0.2f, false);
            for (int i = 0; i < 24; i++) {
                mc.level.addParticle(BLOOD_SPLAT,
                        pkt.x() + (Math.random() - 0.5) * 0.5,
                        pkt.y() + 0.8 + Math.random() * 0.8,
                        pkt.z() + (Math.random() - 0.5) * 0.5,
                        (Math.random() - 0.5) * 0.45,
                        0.15 + Math.random() * 0.30,
                        (Math.random() - 0.5) * 0.45);
            }
            for (int i = 0; i < 10; i++) {
                mc.level.addParticle(BONE_CHIP,
                        pkt.x(), pkt.y() + 1.0, pkt.z(),
                        (Math.random() - 0.5) * 0.4, 0.25 + Math.random() * 0.2, (Math.random() - 0.5) * 0.4);
            }
        }
    }

    public static boolean hasActiveRagdollFor(int entityId) {
        synchronized (RAGDOLLS) {
            return HIDDEN_DEAD_IDS.contains(entityId);
        }
    }

    public static List<RagdollInstance> getRagdollsSnapshot() {
        synchronized (RAGDOLLS) {
            return new ArrayList<>(RAGDOLLS);
        }
    }

    /**
     * Blasts ALREADY LYING persistent corpses when a Frag Grenade or RPG-7 explodes nearby —
     * ripping limbs straight off dead bodies and launching them flying!
     */
    public static void applyExplosionBlast(Vec3 center, float radius) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;

        synchronized (RAGDOLLS) {
            for (RagdollInstance r : RAGDOLLS) {
                double dist = Math.sqrt(
                        (r.torso.x - center.x) * (r.torso.x - center.x)
                                + (r.torso.y - center.y) * (r.torso.y - center.y)
                                + (r.torso.z - center.z) * (r.torso.z - center.z));
                if (dist > radius) continue;

                double falloff = Math.max(0.25, 1.0 - dist / radius);
                Vec3 dir = new Vec3(r.torso.x - center.x, r.torso.y - center.y + 0.65, r.torso.z - center.z);
                if (dir.lengthSqr() < 0.01) dir = new Vec3(0, 1, 0);
                dir = dir.normalize();

                // Wake and blast torso & all limbs!
                for (LimbNode n : r.allLimbs) {
                    n.wake();
                    n.vx += dir.x * 0.95 * falloff + (Math.random() - 0.5) * 0.25;
                    n.vy += (0.45 + Math.random() * 0.35) * falloff;
                    n.vz += dir.z * 0.95 * falloff + (Math.random() - 0.5) * 0.25;
                    n.vRotX += (float) ((Math.random() - 0.5) * 44.0);
                    n.vRotZ += (float) ((Math.random() - 0.5) * 44.0);
                }

                // Close blast rips off limbs from dead corpses!
                if (dist < radius * 0.72) {
                    int newMask = 0;
                    int[] bits = {
                            RagdollSpawnPacket.DETACH_HEAD,
                            RagdollSpawnPacket.DETACH_LEFT_ARM,
                            RagdollSpawnPacket.DETACH_RIGHT_ARM,
                            RagdollSpawnPacket.DETACH_LEFT_LEG,
                            RagdollSpawnPacket.DETACH_RIGHT_LEG
                    };
                    for (int b : bits) {
                        if ((r.detachedMask & b) == 0 && Math.random() < (dist < radius * 0.42 ? 0.85 : 0.48)) {
                            newMask |= b;
                        }
                    }
                    if (newMask != 0) {
                        r.applyDetachedFlags(newMask, dir.scale(falloff * 1.15), falloff * 1.3);
                        level.playLocalSound(r.torso.x, r.torso.y, r.torso.z, ModSounds.DISMEMBER_RIP.get(),
                                SoundSource.PLAYERS, 1.0f, 0.88f + (float) Math.random() * 0.22f, false);
                        for (int p = 0; p < 16; p++) {
                            level.addParticle(BLOOD_SPLAT, r.torso.x, r.torso.y + 0.2, r.torso.z,
                                    (Math.random() - 0.5) * 0.4, 0.25, (Math.random() - 0.5) * 0.4);
                        }
                    }
                }
            }
        }
    }

    /**
     * Shootable persistent bodies & severed limbs! Shooting wakes & kicks the limb + can sever limbs with shotguns!
     */
    public static void applyShotImpulse(Vec3 start, Vec3 end, float strength) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;
        Vec3 dir = end.subtract(start);
        double maxDist = dir.length();
        if (maxDist < 0.1) return;
        Vec3 unit = dir.normalize();

        synchronized (RAGDOLLS) {
            for (RagdollInstance r : RAGDOLLS) {
                for (int idx = 0; idx < r.allLimbs.length; idx++) {
                    LimbNode limb = r.allLimbs[idx];
                    Vec3 toLimb = new Vec3(limb.x - start.x, limb.y - start.y, limb.z - start.z);
                    double proj = toLimb.dot(unit);
                    if (proj < 0.2 || proj > maxDist + 0.5) continue;
                    Vec3 closest = start.add(unit.scale(proj));
                    double distSq = closest.distanceToSqr(limb.x, limb.y, limb.z);
                    double rad = Math.max(limb.halfW, limb.halfH) + 0.14;
                    if (distSq <= rad * rad) {
                        for (LimbNode n : r.allLimbs) n.wake();
                        double k = 0.28 * strength;
                        limb.vx += unit.x * k;
                        limb.vy += 0.16 * strength;
                        limb.vz += unit.z * k;
                        limb.vRotX += (float) ((Math.random() - 0.5) * 34.0);
                        limb.vRotZ += (float) ((Math.random() - 0.5) * 34.0);
                        if (!limb.detached) {
                            r.torso.vx += unit.x * k * 0.35;
                            r.torso.vz += unit.z * k * 0.35;
                        }

                        // Point-blank shotgun blast on a lying corpse can sever the shot limb!
                        if (strength >= 1.55f && proj < 7.5 && idx > 0 && !limb.detached) {
                            int bit = 1 << (idx - 1);
                            r.applyDetachedFlags(bit, unit.scale(0.85), 0.9);
                            level.playLocalSound(limb.x, limb.y, limb.z, ModSounds.DISMEMBER_RIP.get(),
                                    SoundSource.PLAYERS, 0.95f, 0.95f, false);
                        }

                        for (int p = 0; p < 8; p++) {
                            level.addParticle(BLOOD_SPLAT, limb.x, limb.y, limb.z,
                                    unit.x * 0.22 + (Math.random() - 0.5) * 0.15,
                                    0.12 + Math.random() * 0.1,
                                    unit.z * 0.22 + (Math.random() - 0.5) * 0.15);
                        }
                        level.playLocalSound(limb.x, limb.y, limb.z, ModSounds.HIT_FLESH.get(),
                                SoundSource.PLAYERS, 0.8f, 0.9f + (float) Math.random() * 0.2f, false);
                        return;
                    }
                }
            }
        }
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            clearAll();
            return;
        }

        synchronized (RAGDOLLS) {
            Iterator<RagdollInstance> it = RAGDOLLS.iterator();
            while (it.hasNext()) {
                RagdollInstance r = it.next();
                r.ageTicks++;
                if (!persistentCorpses && r.ageTicks > TEMP_LIFETIME_TICKS) {
                    HIDDEN_DEAD_IDS.remove(r.sourceEntityId);
                    it.remove();
                    continue;
                }

                // 1. Integrate gravity, velocity, wall/floor bounce, and blood trails for flying limbs
                for (LimbNode n : r.allLimbs) {
                    n.prevX = n.x; n.prevY = n.y; n.prevZ = n.z;
                    if (n.detached) n.detachedTicks++;

                    // Fast sleep optimization for settled persistent corpses (zero FPS lag with 64 bodies!)
                    if (n.sleepTicks > 40) {
                        continue;
                    }

                    n.vy -= 0.042;
                    n.vx *= 0.96;
                    n.vy *= 0.98;
                    n.vz *= 0.96;

                    double nx = n.x + n.vx;
                    double ny = n.y + n.vy;
                    double nz = n.z + n.vz;

                    if (isSolid(level, nx, n.y, n.z)) {
                        n.vx = -n.vx * 0.35;
                        nx = n.x;
                    }
                    if (isSolid(level, nx, n.y, nz)) {
                        n.vz = -n.vz * 0.35;
                        nz = n.z;
                    }
                    double floorOffset = Math.min(n.halfW, n.halfD) + 0.04;
                    if (isSolid(level, nx, ny - floorOffset, nz)) {
                        if (!r.thudPlayed && n == r.torso && Math.abs(n.vy) > 0.14) {
                            r.thudPlayed = true;
                            level.playLocalSound(nx, ny, nz, ModSounds.RAGDOLL_THUD.get(),
                                    SoundSource.PLAYERS, 0.85f, 0.9f + (float) Math.random() * 0.2f, false);
                        }
                        if (n.vy < 0) {
                            n.vy = -n.vy * 0.26;
                            if (Math.abs(n.vy) < 0.03) n.vy = 0;
                            n.vx *= 0.54;
                            n.vz *= 0.54;
                            n.vRotX *= 0.58f;
                            n.vRotY *= 0.58f;
                            n.vRotZ *= 0.58f;
                            n.hitFloor = true;
                        }
                        ny = Math.floor(ny - floorOffset) + 1.0 + floorOffset;
                    } else {
                        n.hitFloor = false;
                    }

                    n.x = nx; n.y = ny; n.z = nz;
                    n.rotX += n.vRotX;
                    n.rotY += n.vRotY;
                    n.rotZ += n.vRotZ;
                    n.vRotX *= 0.90f;
                    n.vRotY *= 0.90f;
                    n.vRotZ *= 0.90f;

                    // Arcing blood trail behind flying severed limbs!
                    double spdSq = n.vx * n.vx + n.vy * n.vy + n.vz * n.vz;
                    if (n.detached && n.detachedTicks < 90 && spdSq > 0.015) {
                        level.addParticle(BLOOD_TRAIL, n.x, n.y, n.z,
                                -n.vx * 0.15, -0.04, -n.vz * 0.15);
                    }

                    if (n.hitFloor && spdSq < 0.0004 && Math.abs(n.vRotX) < 0.4f && Math.abs(n.vRotZ) < 0.4f) {
                        n.sleepTicks++;
                    } else {
                        n.sleepTicks = 0;
                    }
                }

                // 2. Solve Joint Constraints ONLY for STILL-ATTACHED limbs! (Detached limbs fly free!)
                if (r.torso.sleepTicks <= 40) {
                    for (int iter = 0; iter < 3; iter++) {
                        if (!r.head.detached)     solveLink(r.torso, r.head, 0.58);
                        if (!r.leftArm.detached)  solveLink(r.torso, r.leftArm, 0.44);
                        if (!r.rightArm.detached) solveLink(r.torso, r.rightArm, 0.44);
                        if (!r.leftLeg.detached)  solveLink(r.torso, r.leftLeg, 0.68);
                        if (!r.rightLeg.detached) solveLink(r.torso, r.rightLeg, 0.68);

                        if (!r.leftArm.detached && !r.rightArm.detached) solveMinDist(r.leftArm, r.rightArm, 0.42);
                        if (!r.leftLeg.detached && !r.rightLeg.detached) solveMinDist(r.leftLeg, r.rightLeg, 0.26);
                        if (!r.head.detached && !r.leftLeg.detached)     solveMinDist(r.head, r.leftLeg, 0.92);
                        if (!r.head.detached && !r.rightLeg.detached)    solveMinDist(r.head, r.rightLeg, 0.92);
                    }
                }

                // 3. Post-mortem arterial blood spurt from throat or severed torso stumps!
                if ((r.throatArterial || r.detachedMask != 0) && r.ageTicks < 130 && r.ageTicks % 3 == 0) {
                    level.addParticle(BLOOD_POOL,
                            r.torso.x + (Math.random() - 0.5) * 0.32,
                            r.torso.y + 0.08,
                            r.torso.z + (Math.random() - 0.5) * 0.32,
                            (Math.random() - 0.5) * 0.09, 0.06, (Math.random() - 0.5) * 0.09);
                }
            }
        }
    }

    private static boolean isSolid(ClientLevel level, double x, double y, double z) {
        BlockPos pos = BlockPos.containing(x, y, z);
        return !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    private static void solveLink(LimbNode a, LimbNode b, double restDist) {
        double dx = b.x - a.x;
        double dy = b.y - a.y;
        double dz = b.z - a.z;
        double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (d < 0.0001) return;
        double diff = (d - restDist) / d;
        double corrX = dx * diff;
        double corrY = dy * diff;
        double corrZ = dz * diff;
        a.x += corrX * 0.32; a.y += corrY * 0.32; a.z += corrZ * 0.32;
        b.x -= corrX * 0.68; b.y -= corrY * 0.68; b.z -= corrZ * 0.68;
        b.vx -= corrX * 0.14; b.vy -= corrY * 0.14; b.vz -= corrZ * 0.14;
    }

    private static void solveMinDist(LimbNode a, LimbNode b, double minDist) {
        double dx = b.x - a.x;
        double dy = b.y - a.y;
        double dz = b.z - a.z;
        double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (d < 0.0001 || d >= minDist) return;
        double diff = (minDist - d) / d * 0.5;
        a.x -= dx * diff; a.y -= dy * diff; a.z -= dz * diff;
        b.x += dx * diff; b.y += dy * diff; b.z += dz * diff;
    }
}
