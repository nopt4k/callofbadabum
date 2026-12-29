package com.bodycam.mod.registry;

import com.bodycam.mod.BodycamMod;
import com.bodycam.mod.item.BodycamGunItem;
import com.bodycam.mod.item.BodycamGunItem.GunStats;
import com.bodycam.mod.item.MedkitItem;
import com.bodycam.mod.entity.EnemyRole;
import com.bodycam.mod.entity.TacticalGrenadeEntity;
import com.bodycam.mod.item.EnemyDeployerItem;
import com.bodycam.mod.item.TacticalGrenadeItem;
import com.bodycam.mod.item.TacticalKnifeItem;
import com.bodycam.mod.item.AttachmentHelper;
import com.bodycam.mod.item.TesterDeployerItem;
import com.bodycam.mod.item.WeaponAttachmentItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, BodycamMod.MOD_ID);

    // ==================== ASSAULT RIFLES (3) ====================
    public static final RegistryObject<Item> AK_12 = ITEMS.register("ak12",
            () -> new BodycamGunItem("ak12", new GunStats(
                    7.8f, 2, 30, 1, 0.026f, 2.5f, 0.85f, true, false, false, 42, -0.24f, 0.05f, 1.0f)));

    public static final RegistryObject<Item> M4A1 = ITEMS.register("m4a1",
            () -> new BodycamGunItem("m4a1", new GunStats(
                    7.0f, 2, 30, 1, 0.018f, 1.8f, 0.60f, true, true, false, 38, -0.24f, 0.06f, 0.45f)));

    public static final RegistryObject<Item> SCAR_H = ITEMS.register("scar_h",
            () -> new BodycamGunItem("scar_h", new GunStats(
                    11.0f, 3, 20, 1, 0.020f, 3.7f, 1.05f, true, false, false, 46, -0.24f, 0.01f, 1.35f)));

    // ==================== PISTOLS (3) ====================
    public static final RegistryObject<Item> GLOCK_19 = ITEMS.register("glock19",
            () -> new BodycamGunItem("glock19", new GunStats(
                    5.5f, 4, 15, 1, 0.030f, 1.9f, 0.55f, false, false, false, 30, -0.22f, 0.06f, 0.75f)));

    public static final RegistryObject<Item> M1911 = ITEMS.register("m1911",
            () -> new BodycamGunItem("m1911", new GunStats(
                    7.2f, 5, 7, 1, 0.026f, 2.6f, 0.70f, false, false, false, 32, -0.22f, 0.08f, 0.90f)));

    public static final RegistryObject<Item> DESERT_EAGLE = ITEMS.register("deagle",
            () -> new BodycamGunItem("deagle", new GunStats(
                    14.0f, 9, 7, 1, 0.034f, 6.0f, 1.45f, false, false, false, 38, -0.22f, 0.05f, 1.65f)));

    // ==================== SHOTGUNS (3) ====================
    public static final RegistryObject<Item> REMINGTON_870 = ITEMS.register("m870",
            () -> new BodycamGunItem("m870", new GunStats(
                    3.6f, 16, 6, 9, 0.125f, 6.5f, 1.80f, false, false, false, 48, -0.24f, 0.08f, 1.75f)));

    public static final RegistryObject<Item> BENELLI_M4 = ITEMS.register("benelli_m4",
            () -> new BodycamGunItem("benelli_m4", new GunStats(
                    3.2f, 7, 7, 8, 0.135f, 5.2f, 1.50f, false, false, false, 44, -0.24f, 0.05f, 1.60f)));

    public static final RegistryObject<Item> SAIGA_12 = ITEMS.register("saiga12",
            () -> new BodycamGunItem("saiga12", new GunStats(
                    3.0f, 5, 8, 8, 0.155f, 5.8f, 1.90f, true, false, false, 44, -0.24f, 0.05f, 1.65f)));

    // ==================== RPG LAUNCHER (1) ====================
    public static final RegistryObject<Item> RPG_7 = ITEMS.register("rpg7",
            () -> new BodycamGunItem("rpg7", new GunStats(
                    30.0f, 20, 1, 1, 0.008f, 10.2f, 2.30f, false, false, true, 56, -0.14f, -0.02f, 2.4f)));

    // ==================== 3D TACTICAL COMBAT KNIFE (1) ====================
    public static final RegistryObject<Item> TACTICAL_KNIFE = ITEMS.register("tactical_knife",
            TacticalKnifeItem::new);

    // ==================== 3D TACTICAL GRENADES (3) ====================
    public static final RegistryObject<Item> FRAG_GRENADE = ITEMS.register("frag_grenade",
            () -> new TacticalGrenadeItem("frag_grenade", TacticalGrenadeEntity.TYPE_FRAG, 60));

    public static final RegistryObject<Item> FLASHBANG_GRENADE = ITEMS.register("flashbang_grenade",
            () -> new TacticalGrenadeItem("flashbang_grenade", TacticalGrenadeEntity.TYPE_FLASHBANG, 36));

    public static final RegistryObject<Item> SMOKE_GRENADE = ITEMS.register("smoke_grenade",
            () -> new TacticalGrenadeItem("smoke_grenade", TacticalGrenadeEntity.TYPE_SMOKE, 40));

    // ==================== 3D MEDKITS (2) ====================
    public static final RegistryObject<Item> IFAK_BANDAGE = ITEMS.register("ifak",
            () -> new MedkitItem("ifak", 8.0f, 35, false));

    public static final RegistryObject<Item> FIELD_MEDKIT = ITEMS.register("field_medkit",
            () -> new MedkitItem("field_medkit", 20.0f, 60, true));

    // ==================== 3D MODULAR WEAPON ATTACHMENTS (6) ====================
    public static final RegistryObject<Item> HOLO_SIGHT = ITEMS.register("holo_sight",
            () -> new WeaponAttachmentItem("holo_sight", AttachmentHelper.SLOT_OPTIC, 1));
    public static final RegistryObject<Item> ACOG_SCOPE = ITEMS.register("acog_scope",
            () -> new WeaponAttachmentItem("acog_scope", AttachmentHelper.SLOT_OPTIC, 2));
    public static final RegistryObject<Item> TACTICAL_SUPPRESSOR = ITEMS.register("tactical_suppressor",
            () -> new WeaponAttachmentItem("tactical_suppressor", AttachmentHelper.SLOT_MUZZLE, 1));
    public static final RegistryObject<Item> MUZZLE_COMPENSATOR = ITEMS.register("muzzle_compensator",
            () -> new WeaponAttachmentItem("muzzle_compensator", AttachmentHelper.SLOT_MUZZLE, 2));
    public static final RegistryObject<Item> VERTICAL_GRIP = ITEMS.register("vertical_grip",
            () -> new WeaponAttachmentItem("vertical_grip", AttachmentHelper.SLOT_GRIP, 1));
    public static final RegistryObject<Item> PEQ15_LASER = ITEMS.register("peq15_laser",
            () -> new WeaponAttachmentItem("peq15_laser", AttachmentHelper.SLOT_SIDE, 1));

    // ==================== 3D BALLISTIC TESTER DEPLOYER ====================
    public static final RegistryObject<Item> BALLISTIC_TESTER_SPAWN_EGG = ITEMS.register("ballistic_tester_spawn_egg",
            TesterDeployerItem::new);

    // ==================== 3D TACTICAL ENEMY DEPLOYERS (4 CLASSES) ====================
    public static final RegistryObject<Item> ENEMY_ASSAULT_DEPLOYER = ITEMS.register("enemy_assault_deployer",
            () -> new EnemyDeployerItem(EnemyRole.ASSAULT));
    public static final RegistryObject<Item> ENEMY_MEDIC_DEPLOYER = ITEMS.register("enemy_medic_deployer",
            () -> new EnemyDeployerItem(EnemyRole.MEDIC));
    public static final RegistryObject<Item> ENEMY_SHOTGUN_DEPLOYER = ITEMS.register("enemy_shotgun_deployer",
            () -> new EnemyDeployerItem(EnemyRole.SHOTGUNNER));
    public static final RegistryObject<Item> ENEMY_RPG_DEPLOYER = ITEMS.register("enemy_rpg_deployer",
            () -> new EnemyDeployerItem(EnemyRole.RPG));
}
