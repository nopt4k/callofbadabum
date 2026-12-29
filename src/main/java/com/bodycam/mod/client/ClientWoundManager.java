package com.bodycam.mod.client;

import com.bodycam.mod.wounds.BodyZone;
import com.bodycam.mod.wounds.WoundInstance;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ClientWoundManager {

    public record WallHole(double x, double y, double z, Direction face, float size, float rotDeg, long createdMs) {}

    private static final Map<Integer, List<WoundInstance>> CLIENT_WOUNDS = new ConcurrentHashMap<>();
    private static final List<WallHole> WALL_HOLES = new ArrayList<>();
    private static final int MAX_WALL_HOLES = 160;

    private static final DustParticleOptions ARTERIAL_BRIGHT = new DustParticleOptions(new Vector3f(0.95f, 0.03f, 0.05f), 0.72f);
    private static final DustParticleOptions ARTERIAL_DARK = new DustParticleOptions(new Vector3f(0.58f, 0.01f, 0.03f), 0.85f);
    private static final BlockParticleOption BLOOD_SPLAT = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.defaultBlockState());

    private static float localArmTremor = 0f;
    private static boolean localLegLimp = false;
    private static boolean localArterialBleeding = false;

    public static void syncEntityWounds(int entityId, List<WoundInstance> wounds) {
        if (wounds.isEmpty()) {
            CLIENT_WOUNDS.remove(entityId);
        } else {
            CLIENT_WOUNDS.put(entityId, new ArrayList<>(wounds));
        }
    }

    public static List<WoundInstance> getWounds(int entityId) {
        return CLIENT_WOUNDS.getOrDefault(entityId, List.of());
    }

    public static void addWallHole(double x, double y, double z, Direction face, float size) {
        synchronized (WALL_HOLES) {
            WALL_HOLES.add(new WallHole(x, y, z, face, size, (float) (Math.random() * 360.0), System.currentTimeMillis()));
            while (WALL_HOLES.size() > MAX_WALL_HOLES) {
                WALL_HOLES.remove(0);
            }
        }
    }

    public static List<WallHole> getWallHolesSnapshot() {
        long cutoff = System.currentTimeMillis() - 90_000L; // Keep wall bullet holes for 90 seconds
        synchronized (WALL_HOLES) {
            WALL_HOLES.removeIf(h -> h.createdMs < cutoff);
            return new ArrayList<>(WALL_HOLES);
        }
    }

    public static float getLocalArmTremor() {
        return localArmTremor;
    }

    public static boolean isLocalLegLimp() {
        return localLegLimp;
    }

    public static boolean isLocalArterialBleeding() {
        return localArterialBleeding;
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        Player local = mc.player;
        if (level == null || local == null) {
            CLIENT_WOUNDS.clear();
            return;
        }

        // Update local player physical trauma telemetry
        List<WoundInstance> myWounds = getWounds(local.getId());
        float tremor = 0f;
        boolean limp = false;
        boolean art = false;
        for (WoundInstance w : myWounds) {
            if (w.type().arterialJet) art = true;
            if (w.type().fracture && (w.type().zone == BodyZone.LEFT_ARM || w.type().zone == BodyZone.RIGHT_ARM)) {
                tremor += w.type().exposesBones ? 1.8f : 0.9f;
            }
            if (w.type().fracture && (w.type().zone == BodyZone.LEFT_LEG || w.type().zone == BodyZone.RIGHT_LEG)) {
                limp = true;
            }
        }
        localArmTremor = Mth.clamp(tremor, 0f, 3.0f);
        localLegLimp = limp;
        localArterialBleeding = art;

        // Tick REALISTIC ARTERIAL THROAT BLOOD JETS & WOUND DRIPS on all visible wounded entities!
        for (Map.Entry<Integer, List<WoundInstance>> entry : CLIENT_WOUNDS.entrySet()) {
            Entity e = level.getEntity(entry.getKey());
            if (!(e instanceof LivingEntity living) || !living.isAlive()) {
                continue;
            }
            if (living.distanceToSqr(local) > 48.0 * 48.0) continue;

            double yawRad = Math.toRadians(living.yBodyRot);
            double cos = Math.cos(yawRad);
            double sin = Math.sin(yawRad);
            // Pulsing realistic ~115 BPM arterial heartbeat pressure!
            double pulse = 0.45 + 0.55 * Math.pow(Math.max(0.0, Math.sin((living.tickCount + entry.getKey()) * 0.55)), 2.0);

            for (WoundInstance wi : entry.getValue()) {
                // Transform local wound position back to world coordinates
                double wx = living.getX() + (wi.localX() * cos - wi.localZ() * sin);
                double wy = living.getY() + wi.localY();
                double wz = living.getZ() + (wi.localX() * sin + wi.localZ() * cos);

                // Transform outward surface normal to world coordinates
                double nx = wi.normalX() * cos - wi.normalZ() * sin;
                double nz = wi.normalX() * sin + wi.normalZ() * cos;

                if (wi.type().arterialJet) {
                    // REALISTIC PULSING ARTERIAL BLOOD JET (arcing stream spraying out of throat/artery!)
                    boolean isThroat = wi.type().zone == BodyZone.THROAT;
                    int droplets = isThroat ? 6 : 3;
                    double jetLen = (isThroat ? 1.15 : 0.65) * (0.55 + 0.75 * pulse);

                    for (int s = 1; s <= droplets; s++) {
                        double t = s / (double) droplets;
                        double dist = t * jetLen;
                        // Realistic ballistic gravity arc: sprays slightly upward at nozzle then arcs down!
                        double arcY = (isThroat ? 0.14 : 0.06) * t - 0.55 * t * t;
                        double jitterX = (level.random.nextDouble() - 0.5) * 0.05 * t;
                        double jitterZ = (level.random.nextDouble() - 0.5) * 0.05 * t;

                        level.addParticle(s % 2 == 0 ? ARTERIAL_BRIGHT : ARTERIAL_DARK,
                                wx + nx * dist + jitterX,
                                wy + arcY,
                                wz + nz * dist + jitterZ,
                                nx * 0.08 * pulse, -0.05, nz * 0.08 * pulse);
                    }
                    // Heavy crimson splash droplets arcing out under heartbeat peak!
                    if (pulse > 0.78 && level.random.nextFloat() < 0.75f) {
                        level.addParticle(BLOOD_SPLAT,
                                wx + nx * 0.12, wy, wz + nz * 0.12,
                                nx * 0.28 * pulse, 0.08 * pulse, nz * 0.28 * pulse);
                    }
                } else if (wi.type().exposesBones && living.tickCount % 5 == 0) {
                    // Exposed shotgun cavity steadily oozes dark blood droplets
                    level.addParticle(ARTERIAL_DARK,
                            wx + nx * 0.04, wy - 0.04, wz + nz * 0.04,
                            0, -0.04, 0);
                } else if (living.tickCount % 16 == 0 && level.random.nextFloat() < 0.45f) {
                    // Standard bullet hole slow blood drip
                    level.addParticle(ARTERIAL_DARK, wx, wy - 0.03, wz, 0, -0.03, 0);
                }
            }
        }
    }
}
