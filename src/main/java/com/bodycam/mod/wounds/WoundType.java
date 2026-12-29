package com.bodycam.mod.wounds;

import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.List;

/**
 * 58 distinct, anatomically realistic gunshot and ballistic trauma wounds
 * across all 8 body zones for both enemies/NPCs and players.
 */
public enum WoundType {
    // ==================== HEAD (8 WOUNDS) ====================
    HEAD_GRAZE_TEMPLE(BodyZone.HEAD, "Касательное ранение виска (9мм)", HoleStyle.SMALL_9MM, 1, 0.2f, false, false, false),
    HEAD_CHEEK_THROUGH(BodyZone.HEAD, "Сквозное пробитие щеки и челюсти", HoleStyle.MEDIUM_RIFLE, 2, 0.4f, false, false, true),
    HEAD_EAR_LACERATION(BodyZone.HEAD, "Разрыв ушной раковины и контузия", HoleStyle.SMALL_9MM, 2, 0.3f, false, false, true),
    HEAD_FOREHEAD_PENETRATION(BodyZone.HEAD, "Проникающее ранение лобной кости (5.45/5.56)", HoleStyle.MEDIUM_RIFLE, 3, 0.6f, false, false, true),
    HEAD_ORBITAL_FRACTURE(BodyZone.HEAD, "Осколочный перелом глазницы (7.62)", HoleStyle.LARGE_HEAVY, 3, 0.7f, false, false, true),
    HEAD_CRANIAL_CRATER(BodyZone.HEAD, "Тяжёлый дефект черепа (.50 AE / 7.62)", HoleStyle.LARGE_HEAVY, 4, 0.9f, false, true, true),
    HEAD_BUCKSHOT_PEPPERING(BodyZone.HEAD, "Множественные дробовые отверстия лица (12ga)", HoleStyle.BUCKSHOT_CLUSTER, 3, 0.65f, false, false, true),
    HEAD_SHOTGUN_SKULL_EXPOSED(BodyZone.HEAD, "Выстрел дробью в упор: обнажены кости черепа!", HoleStyle.SHOTGUN_BONES, 4, 1.2f, false, true, true),

    // ==================== THROAT / NECK (7 WOUNDS — ARTERIAL BLOOD JET!) ====================
    THROAT_SKIN_GRAZE(BodyZone.THROAT, "Касательное пулевое ранение шеи", HoleStyle.THROAT_ARTERIAL, 2, 0.5f, true, false, false),
    THROAT_CAROTID_PUNCTURE(BodyZone.THROAT, "Пробитие сонной артерии [СТРУЯ КРОВИ]", HoleStyle.THROAT_ARTERIAL, 4, 1.4f, true, false, false),
    THROAT_JUGULAR_RUPTURE(BodyZone.THROAT, "Разрыв яремной вены [СТРУЯ КРОВИ]", HoleStyle.THROAT_ARTERIAL, 4, 1.3f, true, false, false),
    THROAT_TRACHEA_PERFORATION(BodyZone.THROAT, "Сквозная перфорация трахеи и гортани", HoleStyle.THROAT_ARTERIAL, 4, 1.1f, true, false, true),
    THROAT_CERVICAL_ARTERIAL(BodyZone.THROAT, "Повреждение шейного отдела и артерии", HoleStyle.THROAT_ARTERIAL, 4, 1.35f, true, false, true),
    THROAT_BUCKSHOT_LACERATION(BodyZone.THROAT, "Множественное дробовое поражение горла (12ga)", HoleStyle.THROAT_ARTERIAL, 4, 1.45f, true, false, true),
    THROAT_SHOTGUN_CERVICAL_BONES(BodyZone.THROAT, "Разрыв горла в упор: видны шейные позвонки и артерия!", HoleStyle.SHOTGUN_BONES, 4, 1.7f, true, true, true),

    // ==================== CHEST / RIBS (10 WOUNDS) ====================
    CHEST_SUPERFICIAL_9MM(BodyZone.CHEST, "Поверхностное пулевое ранение груди (9мм)", HoleStyle.SMALL_9MM, 1, 0.25f, false, false, false),
    CHEST_PECTORAL_THROUGH(BodyZone.CHEST, "Сквозное пробитие грудной мышцы (.45/5.45)", HoleStyle.MEDIUM_RIFLE, 2, 0.4f, false, false, false),
    CHEST_RIB_HAIRLINE_CRACK(BodyZone.CHEST, "Трещина ребра от пулевого удара", HoleStyle.SMALL_9MM, 2, 0.35f, false, false, true),
    CHEST_CLAVICLE_FRACTURE(BodyZone.CHEST, "Осколочный перелом ключицы (5.45/5.56)", HoleStyle.MEDIUM_RIFLE, 3, 0.55f, false, false, true),
    CHEST_LUNG_PNEUMOTHORAX(BodyZone.CHEST, "Пробитие лёгкого (открытый пневмоторакс)", HoleStyle.MEDIUM_RIFLE, 3, 0.75f, false, false, false),
    CHEST_STERNUM_SHATTER(BodyZone.CHEST, "Раздробление грудины тяжёлой пулей (7.62)", HoleStyle.LARGE_HEAVY, 4, 0.9f, false, false, true),
    CHEST_SUBCLAVIAN_ARTERY(BodyZone.CHEST, "Ранение подключичной артерии [СТРУЯ КРОВИ]", HoleStyle.LARGE_HEAVY, 4, 1.25f, true, false, false),
    CHEST_BUCKSHOT_SPREAD(BodyZone.CHEST, "Множественные дробовые отверстия груди (12ga)", HoleStyle.BUCKSHOT_CLUSTER, 3, 0.8f, false, false, true),
    CHEST_SHOTGUN_RIBS_EXPOSED(BodyZone.CHEST, "Дробь в упор: вырваны ткани, видны сломанные рёбра!", HoleStyle.SHOTGUN_BONES, 4, 1.35f, false, true, true),
    CHEST_SHOTGUN_STERNUM_CAVITY(BodyZone.CHEST, "Огромная полость в груди: обнажены рёбра и грудина!", HoleStyle.SHOTGUN_BONES, 4, 1.5f, true, true, true),

    // ==================== ABDOMEN / PELVIS (7 WOUNDS) ====================
    ABDOMEN_FLANK_GRAZE(BodyZone.ABDOMEN, "Касательное ранение боковой стенки живота", HoleStyle.SMALL_9MM, 1, 0.25f, false, false, false),
    ABDOMEN_LOWER_ENTRY(BodyZone.ABDOMEN, "Проникающее ранение брюшной полости (9мм/.45)", HoleStyle.SMALL_9MM, 2, 0.45f, false, false, false),
    ABDOMEN_LIVER_LACERATION(BodyZone.ABDOMEN, "Разрыв печени высокоскоростной пулей (5.45)", HoleStyle.MEDIUM_RIFLE, 3, 0.85f, false, false, false),
    ABDOMEN_LUMBAR_IMPACT(BodyZone.ABDOMEN, "Сквозное пробитие поясничной области (7.62)", HoleStyle.LARGE_HEAVY, 3, 0.8f, false, false, true),
    ABDOMEN_PELVIS_FRACTURE(BodyZone.ABDOMEN, "Осколочный перелом тазовой кости (.50 AE)", HoleStyle.LARGE_HEAVY, 4, 0.95f, false, false, true),
    ABDOMEN_BUCKSHOT_PERFORATION(BodyZone.ABDOMEN, "Множественная дробовая перфорация живота (12ga)", HoleStyle.BUCKSHOT_CLUSTER, 3, 0.9f, false, false, false),
    ABDOMEN_SHOTGUN_SPINE_EXPOSED(BodyZone.ABDOMEN, "Разрыв живота дробью в упор: видны позвоночник и таз!", HoleStyle.SHOTGUN_BONES, 4, 1.45f, false, true, true),

    // ==================== LEFT ARM (6 WOUNDS) ====================
    LARM_DELTOID_ENTRY(BodyZone.LEFT_ARM, "Пулевое ранение левого плеча (9мм)", HoleStyle.SMALL_9MM, 1, 0.2f, false, false, false),
    LARM_FOREARM_THROUGH(BodyZone.LEFT_ARM, "Сквозное пробитие левого предплечья (5.45)", HoleStyle.MEDIUM_RIFLE, 2, 0.35f, false, false, false),
    LARM_BRACHIAL_ARTERY(BodyZone.LEFT_ARM, "Разрыв левой плечевой артерии [СТРУЯ]", HoleStyle.MEDIUM_RIFLE, 3, 0.95f, true, false, false),
    LARM_HUMERUS_FRACTURE(BodyZone.LEFT_ARM, "Осколочный перелом левой плечевой кости (7.62)", HoleStyle.LARGE_HEAVY, 3, 0.55f, false, false, true),
    LARM_BUCKSHOT_SHRED(BodyZone.LEFT_ARM, "Дробовые отверстия в левой руке (12ga)", HoleStyle.BUCKSHOT_CLUSTER, 3, 0.65f, false, false, true),
    LARM_SHOTGUN_BONE_EXPOSED(BodyZone.LEFT_ARM, "Разрыв левой руки в упор: видна плечевая кость!", HoleStyle.SHOTGUN_BONES, 4, 1.1f, false, true, true),

    // ==================== RIGHT ARM (6 WOUNDS) ====================
    RARM_SHOULDER_ENTRY(BodyZone.RIGHT_ARM, "Пулевое ранение правого плеча (9мм)", HoleStyle.SMALL_9MM, 1, 0.2f, false, false, false),
    RARM_FOREARM_THROUGH(BodyZone.RIGHT_ARM, "Сквозное пробитие правого предплечья (5.45)", HoleStyle.MEDIUM_RIFLE, 2, 0.35f, false, false, false),
    RARM_RADIAL_ARTERY(BodyZone.RIGHT_ARM, "Повреждение правой лучевой артерии [СТРУЯ]", HoleStyle.MEDIUM_RIFLE, 3, 0.9f, true, false, false),
    RARM_HUMERUS_SHATTER(BodyZone.RIGHT_ARM, "Перелом правой плечевой кости (.50 AE / 7.62)", HoleStyle.LARGE_HEAVY, 3, 0.6f, false, false, true),
    RARM_BUCKSHOT_LACERATION(BodyZone.RIGHT_ARM, "Дробовое поражение правой руки (12ga)", HoleStyle.BUCKSHOT_CLUSTER, 3, 0.65f, false, false, true),
    RARM_SHOTGUN_BONE_EXPOSED(BodyZone.RIGHT_ARM, "Вырваны мышцы правой руки в упор: видна кость!", HoleStyle.SHOTGUN_BONES, 4, 1.1f, false, true, true),

    // ==================== LEFT LEG (6 WOUNDS) ====================
    LLEG_THIGH_FLESH(BodyZone.LEFT_LEG, "Мягкотканное ранение левого бедра (9мм)", HoleStyle.SMALL_9MM, 1, 0.25f, false, false, false),
    LLEG_CALF_THROUGH(BodyZone.LEFT_LEG, "Сквозное пробитие левой икры (.45/5.45)", HoleStyle.MEDIUM_RIFLE, 2, 0.4f, false, false, false),
    LLEG_FEMORAL_ARTERY(BodyZone.LEFT_LEG, "Разрыв левой бедренной артерии [СТРУЯ]", HoleStyle.LARGE_HEAVY, 4, 1.3f, true, false, false),
    LLEG_FEMUR_FRACTURE(BodyZone.LEFT_LEG, "Осколочный перелом левого бедра (7.62/.50 AE)", HoleStyle.LARGE_HEAVY, 3, 0.65f, false, false, true),
    LLEG_KNEE_BUCKSHOT(BodyZone.LEFT_LEG, "Дробовое поражение левого колена (12ga)", HoleStyle.BUCKSHOT_CLUSTER, 3, 0.7f, false, false, true),
    LLEG_SHOTGUN_FEMUR_EXPOSED(BodyZone.LEFT_LEG, "Дробь в упор: разорвано левое бедро, видна кость!", HoleStyle.SHOTGUN_BONES, 4, 1.25f, false, true, true),

    // ==================== RIGHT LEG (6 WOUNDS) ====================
    RLEG_THIGH_ENTRY(BodyZone.RIGHT_LEG, "Пулевое ранение правого бедра (9мм)", HoleStyle.SMALL_9MM, 1, 0.25f, false, false, false),
    RLEG_SHIN_THROUGH(BodyZone.RIGHT_LEG, "Сквозное пробитие правой голени (5.45/5.56)", HoleStyle.MEDIUM_RIFLE, 2, 0.4f, false, false, false),
    RLEG_FEMORAL_BLEED(BodyZone.RIGHT_LEG, "Разрыв правой бедренной артерии [СТРУЯ]", HoleStyle.LARGE_HEAVY, 4, 1.3f, true, false, false),
    RLEG_FEMUR_SHATTER(BodyZone.RIGHT_LEG, "Раздробление правой бедренной кости (7.62)", HoleStyle.LARGE_HEAVY, 3, 0.65f, false, false, true),
    RLEG_BUCKSHOT_PELLET(BodyZone.RIGHT_LEG, "Множественные дробовые отверстия правой ноги (12ga)", HoleStyle.BUCKSHOT_CLUSTER, 3, 0.7f, false, false, true),
    RLEG_SHOTGUN_FEMUR_EXPOSED(BodyZone.RIGHT_LEG, "Разрыв правой ноги в упор: видны бедренная и берцовая кости!", HoleStyle.SHOTGUN_BONES, 4, 1.25f, false, true, true),

    // ==================== EXPLOSIVE / SHRAPNEL (2 WOUNDS — TOTAL: 58 WOUNDS!) ====================
    SHRAPNEL_CHEST_BLAST(BodyZone.CHEST, "Осколочно-ожоговое пробитие груди (РПГ-7)", HoleStyle.LARGE_HEAVY, 4, 1.0f, false, true, true),
    SHRAPNEL_LEG_RUPTURE(BodyZone.LEFT_LEG, "Глубокое осколочное ранение с обнажением кости (РПГ-7)", HoleStyle.SHOTGUN_BONES, 4, 1.15f, false, true, true);

    public final BodyZone zone;
    public final String displayNameRu;
    public final HoleStyle holeStyle;
    public final int severity;
    public final float bleedDps;
    public final boolean arterialJet;
    public final boolean exposesBones;
    public final boolean fracture;

    WoundType(BodyZone zone, String displayNameRu, HoleStyle holeStyle, int severity,
              float bleedDps, boolean arterialJet, boolean exposesBones, boolean fracture) {
        this.zone = zone;
        this.displayNameRu = displayNameRu;
        this.holeStyle = holeStyle;
        this.severity = severity;
        this.bleedDps = bleedDps;
        this.arterialJet = arterialJet;
        this.exposesBones = exposesBones;
        this.fracture = fracture;
    }

    public static WoundType byOrdinal(int idx) {
        WoundType[] all = values();
        return all[Math.max(0, Math.min(all.length - 1, idx))];
    }

    /**
     * Selects a realistic wound from the 58-wound table matching hit zone, weapon caliber, and range.
     */
    public static WoundType pickWound(BodyZone zone, String weaponModel, double distance, boolean explosive, RandomSource random) {
        if (explosive) {
            return random.nextBoolean() ? SHRAPNEL_CHEST_BLAST : SHRAPNEL_LEG_RUPTURE;
        }

        boolean isShotgun = weaponModel.equals("m870") || weaponModel.equals("benelli_m4") || weaponModel.equals("saiga12");
        boolean closeShotgun = isShotgun && distance <= 8.5;
        boolean heavyCaliber = weaponModel.equals("scar_h") || weaponModel.equals("deagle");
        boolean smallPistol = weaponModel.equals("glock19");

        // 1. CLOSE-RANGE SHOTGUN -> ALWAYS EXPOSED BONES!
        if (closeShotgun) {
            List<WoundType> boneWounds = new ArrayList<>();
            for (WoundType w : values()) {
                if (w.zone == zone && w.exposesBones) boneWounds.add(w);
            }
            if (!boneWounds.isEmpty()) {
                return boneWounds.get(random.nextInt(boneWounds.size()));
            }
        }

        // 2. MID/LONG-RANGE SHOTGUN -> BUCKSHOT CLUSTER OR THROAT ARTERIAL
        if (isShotgun) {
            List<WoundType> buckWounds = new ArrayList<>();
            for (WoundType w : values()) {
                if (w.zone == zone && (w.holeStyle == HoleStyle.BUCKSHOT_CLUSTER || w.zone == BodyZone.THROAT)) {
                    buckWounds.add(w);
                }
            }
            if (!buckWounds.isEmpty()) {
                return buckWounds.get(random.nextInt(buckWounds.size()));
            }
        }

        // 3. THROAT SHOTS -> REALISTIC ARTERIAL BLOOD JET!
        if (zone == BodyZone.THROAT) {
            List<WoundType> throatWounds = new ArrayList<>();
            for (WoundType w : values()) {
                if (w.zone == BodyZone.THROAT && !w.exposesBones) throatWounds.add(w);
            }
            return throatWounds.get(random.nextInt(throatWounds.size()));
        }

        // 4. HEAVY CALIBER (.50 AE Desert Eagle / 7.62 SCAR-H) -> LARGE CRATERS / FRACTURES
        if (heavyCaliber) {
            List<WoundType> heavyPool = new ArrayList<>();
            for (WoundType w : values()) {
                if (w.zone == zone && w.holeStyle == HoleStyle.LARGE_HEAVY) heavyPool.add(w);
            }
            if (!heavyPool.isEmpty()) {
                return heavyPool.get(random.nextInt(heavyPool.size()));
            }
        }

        // 5. SMALL 9mm PISTOL -> SMALL CLEAN ENTRY HOLES
        if (smallPistol) {
            List<WoundType> smallPool = new ArrayList<>();
            for (WoundType w : values()) {
                if (w.zone == zone && w.holeStyle == HoleStyle.SMALL_9MM) smallPool.add(w);
            }
            if (!smallPool.isEmpty()) {
                return smallPool.get(random.nextInt(smallPool.size()));
            }
        }

        // 6. RIFLES (AK-12, M4A1) & .45 M1911 -> MEDIUM RIFLE HOLES / ARTERIAL / FRACTURES
        List<WoundType> pool = new ArrayList<>();
        for (WoundType w : values()) {
            if (w.zone == zone && !w.exposesBones && w.holeStyle != HoleStyle.BUCKSHOT_CLUSTER) {
                pool.add(w);
            }
        }
        if (pool.isEmpty()) return CHEST_PECTORAL_THROUGH;
        return pool.get(random.nextInt(pool.size()));
    }
}
