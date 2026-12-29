package com.bodycam.mod.wounds;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

public enum BodyZone {
    HEAD(0, "Голова"),
    THROAT(1, "Горло / Шея"),
    CHEST(2, "Грудь / Рёбра"),
    ABDOMEN(3, "Живот / Таз"),
    LEFT_ARM(4, "Левая рука"),
    RIGHT_ARM(5, "Правая рука"),
    LEFT_LEG(6, "Левая нога"),
    RIGHT_LEG(7, "Правая нога");

    public final int bitIndex;
    public final String labelRu;

    BodyZone(int bitIndex, String labelRu) {
        this.bitIndex = bitIndex;
        this.labelRu = labelRu;
    }

    public int mask() {
        return 1 << bitIndex;
    }

    public static BodyZone byOrdinal(int idx) {
        BodyZone[] vals = values();
        return vals[Math.max(0, Math.min(vals.length - 1, idx))];
    }

    public static BodyZone fromName(String name) {
        String s = name.toLowerCase();
        return switch (s) {
            case "head", "голова" -> HEAD;
            case "throat", "neck", "горло", "шея" -> THROAT;
            case "chest", "грудь", "ребра" -> CHEST;
            case "abdomen", "stomach", "gut", "живот" -> ABDOMEN;
            case "left_arm", "larm" -> LEFT_ARM;
            case "right_arm", "rarm" -> RIGHT_ARM;
            case "left_leg", "lleg" -> LEFT_LEG;
            case "right_leg", "rleg" -> RIGHT_LEG;
            default -> CHEST;
        };
    }

    /**
     * Accurately resolves anatomical hit zone based on impact height and side offset
     * relative to the target's body orientation.
     */
    public static BodyZone detectZone(LivingEntity target, Vec3 hitPos) {
        double h = Math.max(0.5, target.getBbHeight());
        double relH = (hitPos.y - target.getY()) / h;

        double dx = hitPos.x - target.getX();
        double dz = hitPos.z - target.getZ();

        double yawRad = Math.toRadians(target.yBodyRot);
        // Right vector in Minecraft coordinates when looking along (-sin(yaw), cos(yaw))
        double rightX = -Math.cos(yawRad);
        double rightZ = -Math.sin(yawRad);
        // localSide > 0 => target's left side; localSide < 0 => target's right side
        double localLeft = -(dx * rightX + dz * rightZ);
        double halfW = Math.max(0.25, target.getBbWidth() * 0.5);

        if (relH >= 0.80) {
            return HEAD;
        }
        if (relH >= 0.69) {
            return THROAT;
        }
        if (relH >= 0.44) {
            if (localLeft > halfW * 0.62) return LEFT_ARM;
            if (localLeft < -halfW * 0.62) return RIGHT_ARM;
            return relH >= 0.56 ? CHEST : ABDOMEN;
        }
        return localLeft >= 0 ? LEFT_LEG : RIGHT_LEG;
    }
}
