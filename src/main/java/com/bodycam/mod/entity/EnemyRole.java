package com.bodycam.mod.entity;

public enum EnemyRole {
    ASSAULT(0, "assault", "Штурмовик", 36.0, 10.0, 21.0, 18, 4, 4.2f, 26, "enemy_assault"),
    MEDIC(1, "medic", "Полевой Медик", 32.0, 12.0, 24.0, 14, 3, 3.4f, 30, "enemy_medic"),
    SHOTGUNNER(2, "shotgun", "Штурмовик с дробовиком", 44.0, 4.0, 10.0, 6, 1, 2.35f, 32, "enemy_shotgun"),
    RPG(3, "rpg", "Гранатомётчик (РПГ-7)", 40.0, 17.0, 34.0, 1, 1, 14.0f, 80, "enemy_rpg");

    public final int id;
    public final String cmdKey;
    public final String displayNameRu;
    public final double maxHealth;
    public final double minPreferredRange;
    public final double maxPreferredRange;
    public final int magSize;
    public final int burstCount;
    public final float bulletDamage;
    public final int reloadTicks;
    public final String textureName;

    EnemyRole(int id, String cmdKey, String displayNameRu, double maxHealth,
              double minPreferredRange, double maxPreferredRange,
              int magSize, int burstCount, float bulletDamage, int reloadTicks, String textureName) {
        this.id = id;
        this.cmdKey = cmdKey;
        this.displayNameRu = displayNameRu;
        this.maxHealth = maxHealth;
        this.minPreferredRange = minPreferredRange;
        this.maxPreferredRange = maxPreferredRange;
        this.magSize = magSize;
        this.burstCount = burstCount;
        this.bulletDamage = bulletDamage;
        this.reloadTicks = reloadTicks;
        this.textureName = textureName;
    }

    public static EnemyRole byId(int id) {
        for (EnemyRole r : values()) {
            if (r.id == id) return r;
        }
        return ASSAULT;
    }

    public static EnemyRole byKey(String key) {
        if (key == null) return ASSAULT;
        String k = key.toLowerCase();
        for (EnemyRole r : values()) {
            if (r.cmdKey.equals(k)) return r;
        }
        if (k.contains("shot") || k.contains("drob")) return SHOTGUNNER;
        if (k.contains("med")) return MEDIC;
        if (k.contains("rpg") || k.contains("baz")) return RPG;
        return ASSAULT;
    }
}
