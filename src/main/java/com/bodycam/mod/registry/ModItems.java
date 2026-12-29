package com.bodycam.mod.registry;

import com.bodycam.mod.BodycamMod;
import com.bodycam.mod.item.BodycamGunItem;
import com.bodycam.mod.item.BodycamGunItem.GunStats;
import com.bodycam.mod.item.MedkitItem;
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
                    7.5f, 2, 30, 1, 0.028f, 2.5f, 0.85f, true, false, false, 42, -0.24f, 0.05f)));

    public static final RegistryObject<Item> M4A1 = ITEMS.register("m4a1",
            () -> new BodycamGunItem("m4a1", new GunStats(
                    6.8f, 2, 30, 1, 0.020f, 1.85f, 0.65f, true, true, false, 38, -0.24f, 0.06f)));

    public static final RegistryObject<Item> SCAR_H = ITEMS.register("scar_h",
            () -> new BodycamGunItem("scar_h", new GunStats(
                    10.5f, 3, 20, 1, 0.022f, 3.6f, 1.05f, true, false, false, 46, -0.24f, 0.01f)));

    // ==================== PISTOLS (3) ====================
    public static final RegistryObject<Item> GLOCK_19 = ITEMS.register("glock19",
            () -> new BodycamGunItem("glock19", new GunStats(
                    5.2f, 4, 15, 1, 0.032f, 1.9f, 0.6f, false, false, false, 30, -0.23f, 0.06f)));

    public static final RegistryObject<Item> M1911 = ITEMS.register("m1911",
            () -> new BodycamGunItem("m1911", new GunStats(
                    6.8f, 5, 7, 1, 0.028f, 2.5f, 0.7f, false, false, false, 32, -0.23f, 0.08f)));

    public static final RegistryObject<Item> DESERT_EAGLE = ITEMS.register("deagle",
            () -> new BodycamGunItem("deagle", new GunStats(
                    13.0f, 9, 7, 1, 0.036f, 5.8f, 1.4f, false, false, false, 38, -0.23f, 0.05f)));

    // ==================== SHOTGUNS (3) ====================
    public static final RegistryObject<Item> REMINGTON_870 = ITEMS.register("m870",
            () -> new BodycamGunItem("m870", new GunStats(
                    3.4f, 16, 6, 9, 0.13f, 6.4f, 1.8f, false, false, false, 48, -0.24f, 0.08f)));

    public static final RegistryObject<Item> BENELLI_M4 = ITEMS.register("benelli_m4",
            () -> new BodycamGunItem("benelli_m4", new GunStats(
                    3.0f, 7, 7, 8, 0.14f, 5.1f, 1.5f, false, false, false, 44, -0.24f, 0.05f)));

    public static final RegistryObject<Item> SAIGA_12 = ITEMS.register("saiga12",
            () -> new BodycamGunItem("saiga12", new GunStats(
                    2.8f, 5, 8, 8, 0.16f, 5.6f, 1.9f, true, false, false, 44, -0.24f, 0.05f)));

    // ==================== RPG LAUNCHER (1) ====================
    public static final RegistryObject<Item> RPG_7 = ITEMS.register("rpg7",
            () -> new BodycamGunItem("rpg7", new GunStats(
                    28.0f, 20, 1, 1, 0.008f, 9.8f, 2.2f, false, false, true, 56, -0.14f, -0.02f)));

    // ==================== 3D MEDKITS (2) ====================
    public static final RegistryObject<Item> IFAK_BANDAGE = ITEMS.register("ifak",
            () -> new MedkitItem("ifak", 8.0f, 35, false));

    public static final RegistryObject<Item> FIELD_MEDKIT = ITEMS.register("field_medkit",
            () -> new MedkitItem("field_medkit", 20.0f, 60, true));
}
