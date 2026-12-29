package com.bodycam.mod.client;

import com.bodycam.mod.network.HitmarkerPacket;
import com.bodycam.mod.client.ragdoll.RagdollPhysicsManager;
import com.bodycam.mod.client.renderer.ShellCasingRenderer;
import com.bodycam.mod.network.WeaponEffectPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class ClientEffectsHandler {

    public record KillFeedEntry(String text, boolean headshot, long expiresAtMs) {}

    private static final DustParticleOptions TRACER_GOLD = new DustParticleOptions(new Vector3f(1.0f, 0.86f, 0.35f), 0.45f);
    private static final DustParticleOptions CASING_BRASS = new DustParticleOptions(new Vector3f(0.95f, 0.78f, 0.25f), 0.55f);
    private static final DustParticleOptions CASING_SHELL = new DustParticleOptions(new Vector3f(0.85f, 0.12f, 0.12f), 0.65f);

    private static float muzzleFlashAlpha = 0f;
    private static float explosionFlashAlpha = 0f;
    private static float flashbangAlpha = 0f;
    private static float shockwaveShake = 0f;

    private static int hitmarkerTicks = 0;
    private static boolean hitmarkerHeadshot = false;
    private static boolean hitmarkerKill = false;
    private static int pendingCasingClinkTicks = -1;

    private static final List<KillFeedEntry> killFeed = new ArrayList<>();

    public static void tick() {
        muzzleFlashAlpha = Math.max(0f, muzzleFlashAlpha - 0.16f);
        explosionFlashAlpha = Math.max(0f, explosionFlashAlpha - 0.05f);
        flashbangAlpha = Math.max(0f, flashbangAlpha - 0.012f);
        shockwaveShake = Math.max(0f, shockwaveShake * 0.84f - 0.04f);
        if (hitmarkerTicks > 0) hitmarkerTicks--;
        ShellCasingRenderer.tick();

        // Delayed realistic shell casing hitting the ground!
        if (pendingCasingClinkTicks > 0) {
            pendingCasingClinkTicks--;
        } else if (pendingCasingClinkTicks == 0) {
            pendingCasingClinkTicks = -1;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && mc.level != null) {
                mc.level.playLocalSound(mc.player.getX(), mc.player.getY(), mc.player.getZ(),
                        SoundEvents.CHAIN_STEP, SoundSource.PLAYERS, 0.28f, 1.95f, false);
            }
        }
    }

    public static float getMuzzleFlashAlpha() {
        return muzzleFlashAlpha;
    }

    public static float getExplosionFlashAlpha() {
        return explosionFlashAlpha;
    }

    public static float getFlashbangAlpha() {
        return flashbangAlpha;
    }

    public static float getShockwaveShake() {
        return shockwaveShake;
    }

    public static int getHitmarkerTicks() {
        return hitmarkerTicks;
    }

    public static boolean isHitmarkerHeadshot() {
        return hitmarkerHeadshot;
    }

    public static boolean isHitmarkerKill() {
        return hitmarkerKill;
    }

    public static List<KillFeedEntry> getKillFeed() {
        long now = System.currentTimeMillis();
        Iterator<KillFeedEntry> it = killFeed.iterator();
        while (it.hasNext()) {
            if (it.next().expiresAtMs < now) it.remove();
        }
        return killFeed;
    }

    public static void handleHitmarker(HitmarkerPacket pkt) {
        Minecraft mc = Minecraft.getInstance();
        Player local = mc.player;
        if (local == null) return;

        // If it's a kill, add to Squad Kill Feed for everyone
        if (pkt.killed() && !pkt.victimName().isEmpty()) {
            String tag = pkt.headshot() ? " [HEADSHOT]" : "";
            String line = "[" + pkt.killerCallsign() + "] " + pkt.weaponName() + " > " + pkt.victimName() + tag;
            killFeed.add(new KillFeedEntry(line, pkt.headshot(), System.currentTimeMillis() + 6500L));
            if (killFeed.size() > 5) killFeed.remove(0);
        }

        // Hitmarker crosshair flash & crisp tactical audio
        hitmarkerTicks = pkt.killed() ? 12 : 8;
        hitmarkerHeadshot = pkt.headshot();
        hitmarkerKill = pkt.killed();

        if (mc.level != null) {
            float pitch = pkt.killed() ? 1.85f : (pkt.headshot() ? 1.55f : 1.15f);
            mc.level.playLocalSound(local.getX(), local.getY(), local.getZ(),
                    pkt.headshot() ? SoundEvents.PLAYER_ATTACK_CRIT : SoundEvents.ARROW_HIT_PLAYER,
                    SoundSource.PLAYERS, 0.55f, pitch, false);
        }
    }

    public static void handleEffect(WeaponEffectPacket pkt) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        Player local = mc.player;
        if (level == null || local == null) return;

        Vec3 start = new Vec3(pkt.sx(), pkt.sy(), pkt.sz());
        Vec3 end = new Vec3(pkt.ex(), pkt.ey(), pkt.ez());
        double distToLocal = local.position().distanceTo(start);

        // === RPG-7 EXPLOSION SHOCKWAVE ===
        if (pkt.effectType() == WeaponEffectPacket.TYPE_FLASHBANG_BLAST) {
            if (distToLocal < 18.0) {
                Vec3 toFlash = start.subtract(local.getEyePosition()).normalize();
                double lookDot = Math.max(0.25, local.getLookAngle().dot(toFlash));
                float factor = (float) ((1.0 - distToLocal / 18.0) * (0.45 + 0.55 * lookDot));
                flashbangAlpha = Math.min(1.0f, flashbangAlpha + factor * 1.15f);
                shockwaveShake = Math.min(8.0f, shockwaveShake + factor * 3.5f);
            }
            return;
        }

        if (pkt.effectType() == WeaponEffectPacket.TYPE_RPG_EXPLOSION || pkt.effectType() == WeaponEffectPacket.TYPE_FRAG_EXPLOSION) {
            // Blast & dismember ALREADY LYING persistent corpses within blast radius!
            RagdollPhysicsManager.applyExplosionBlast(start, pkt.effectType() == WeaponEffectPacket.TYPE_RPG_EXPLOSION ? 8.5f : 7.5f);
            if (distToLocal < 42.0) {
                float factor = (float) Math.max(0.0, 1.0 - distToLocal / 42.0);
                shockwaveShake = Math.min(10.0f, shockwaveShake + factor * 8.5f);
                explosionFlashAlpha = Math.min(0.65f, explosionFlashAlpha + factor * 0.55f);
            }
            // Ground shockwave dust ring!
            for (int a = 0; a < 24; a++) {
                double rad = (a / 24.0) * Math.PI * 2.0;
                double vx = Math.cos(rad) * 0.55;
                double vz = Math.sin(rad) * 0.55;
                level.addParticle(ParticleTypes.CLOUD, start.x, start.y + 0.25, start.z, vx, 0.08, vz);
            }
            return;
        }

        // === MUZZLE FLASH BLOOM & SHELL CASING EJECTION ===
        boolean isLocalShooter = pkt.shooterId() == local.getId();
        if (isLocalShooter) {
            float flashStrength = pkt.effectType() == WeaponEffectPacket.TYPE_SUPPRESSED_SHOT ? 0.12f : 0.34f * pkt.intensity();
            muzzleFlashAlpha = Math.min(0.55f, muzzleFlashAlpha + flashStrength);
            if (pkt.effectType() == WeaponEffectPacket.TYPE_RPG_LAUNCH) {
                shockwaveShake = Math.min(8.0f, shockwaveShake + 3.6f);
            } else {
                pendingCasingClinkTicks = 7; // brass casing hits floor!
            }
        } else if (pkt.effectType() == WeaponEffectPacket.TYPE_RPG_LAUNCH && distToLocal < 14.0) {
            shockwaveShake = Math.min(6.0f, shockwaveShake + 2.2f);
        }

        // Eject TRUE 3D PHYSICAL SPINNING brass casing / 12ga red shotgun shell!
        if (pkt.shooterId() > 0 && pkt.effectType() != WeaponEffectPacket.TYPE_RPG_LAUNCH) {
            Entity shooter = level.getEntity(pkt.shooterId());
            if (shooter != null) {
                Vec3 look = shooter.getLookAngle();
                Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
                Vec3 port = shooter.getEyePosition().add(look.scale(0.42)).add(right.scale(0.22)).add(0, -0.12, 0);
                boolean isShell = pkt.effectType() == WeaponEffectPacket.TYPE_SHOTGUN_BLAST;
                Vec3 ejectVel = right.scale(0.14 + Math.random() * 0.06)
                        .add(0, 0.11 + Math.random() * 0.04, 0)
                        .subtract(look.scale(0.03));
                ShellCasingRenderer.spawnCasing(port, ejectVel, isShell);
            }
        }

        // === HIGH-VELOCITY BALLISTIC TRACER STREAK ===
        if (pkt.effectType() != WeaponEffectPacket.TYPE_RPG_LAUNCH) {
            Vec3 delta = end.subtract(start);
            double len = Math.min(delta.length(), 70.0);
            if (len > 1.5) {
                Vec3 dir = delta.normalize();
                double step = pkt.effectType() == WeaponEffectPacket.TYPE_SHOTGUN_BLAST ? 3.2 : 2.6;
                for (double d = 1.6; d < len; d += step) {
                    Vec3 p = start.add(dir.scale(d));
                    level.addParticle(TRACER_GOLD, p.x, p.y, p.z, 0, 0, 0);
                }
            }
        }
    }
}
