package com.bodycam.mod.item;

import com.bodycam.mod.registry.ModItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Manages 4 modular 3D weapon attachment slots stored in ItemStack NBT:
 *  - Slot 0 (Optic):  0=None (Iron), 1=EOTech Holo, 2=ACOG 4x Scope
 *  - Slot 1 (Muzzle): 0=None, 1=Suppressor, 2=Compensator
 *  - Slot 2 (Grip):   0=None, 1=Vertical Grip, 2=Angled Grip
 *  - Slot 3 (Side):   0=None, 1=PEQ-15 Laser/Light
 */
public class AttachmentHelper {

    public static final int SLOT_OPTIC = 0;
    public static final int SLOT_MUZZLE = 1;
    public static final int SLOT_GRIP = 2;
    public static final int SLOT_SIDE = 3;

    public static final String KEY_INIT = "AttInit";
    public static final String KEY_OPTIC = "AttOptic";
    public static final String KEY_MUZZLE = "AttMuzzle";
    public static final String KEY_GRIP = "AttGrip";
    public static final String KEY_SIDE = "AttSide";

    private static boolean freeAttachmentsMode = true;

    public static boolean isFreeAttachmentsMode() {
        return freeAttachmentsMode;
    }

    public static void setFreeAttachmentsMode(boolean free) {
        freeAttachmentsMode = free;
    }

    public static void ensureDefaults(ItemStack stack, String modelName) {
        CompoundTag tag = stack.getOrCreateTag();
        if (tag.getBoolean(KEY_INIT)) return;
        tag.putBoolean(KEY_INIT, true);

        // Realistic default factory configurations (all removable/swappable with 3D animations!)
        switch (modelName) {
            case "ak12" -> {
                tag.putInt(KEY_OPTIC, 1);   // Holo
                tag.putInt(KEY_MUZZLE, 2);  // Compensator
                tag.putInt(KEY_GRIP, 2);    // Angled Grip
                tag.putInt(KEY_SIDE, 1);    // PEQ-15
            }
            case "m4a1" -> {
                tag.putInt(KEY_OPTIC, 1);   // Holo
                tag.putInt(KEY_MUZZLE, 1);  // Suppressor
                tag.putInt(KEY_GRIP, 1);    // Vertical Grip
                tag.putInt(KEY_SIDE, 1);    // PEQ-15
            }
            case "scar_h" -> {
                tag.putInt(KEY_OPTIC, 2);   // ACOG 4x
                tag.putInt(KEY_MUZZLE, 2);  // Compensator
                tag.putInt(KEY_GRIP, 2);    // Angled Grip
                tag.putInt(KEY_SIDE, 0);
            }
            case "glock19" -> {
                tag.putInt(KEY_OPTIC, 1);
                tag.putInt(KEY_MUZZLE, 0);
                tag.putInt(KEY_GRIP, 1);    // Underbarrel Light
                tag.putInt(KEY_SIDE, 0);
            }
            case "benelli_m4" -> {
                tag.putInt(KEY_OPTIC, 1);
                tag.putInt(KEY_MUZZLE, 2);
                tag.putInt(KEY_GRIP, 0);
                tag.putInt(KEY_SIDE, 0);
            }
            case "saiga12" -> {
                tag.putInt(KEY_OPTIC, 1);
                tag.putInt(KEY_MUZZLE, 2);
                tag.putInt(KEY_GRIP, 1);
                tag.putInt(KEY_SIDE, 0);
            }
            default -> {
                tag.putInt(KEY_OPTIC, 0);
                tag.putInt(KEY_MUZZLE, 0);
                tag.putInt(KEY_GRIP, 0);
                tag.putInt(KEY_SIDE, 0);
            }
        }
    }

    public static int getSlot(ItemStack stack, String modelName, int slot) {
        ensureDefaults(stack, modelName);
        CompoundTag tag = stack.getOrCreateTag();
        return switch (slot) {
            case SLOT_OPTIC -> tag.getInt(KEY_OPTIC);
            case SLOT_MUZZLE -> tag.getInt(KEY_MUZZLE);
            case SLOT_GRIP -> tag.getInt(KEY_GRIP);
            case SLOT_SIDE -> tag.getInt(KEY_SIDE);
            default -> 0;
        };
    }

    public static void setSlot(ItemStack stack, String modelName, int slot, int value) {
        ensureDefaults(stack, modelName);
        CompoundTag tag = stack.getOrCreateTag();
        switch (slot) {
            case SLOT_OPTIC -> tag.putInt(KEY_OPTIC, value);
            case SLOT_MUZZLE -> tag.putInt(KEY_MUZZLE, value);
            case SLOT_GRIP -> tag.putInt(KEY_GRIP, value);
            case SLOT_SIDE -> tag.putInt(KEY_SIDE, value);
        }
    }

    public static int getMaxForSlot(String modelName, int slot) {
        boolean isRpg = modelName.equals("rpg7");
        return switch (slot) {
            case SLOT_OPTIC -> isRpg ? 1 : 2;
            case SLOT_MUZZLE -> isRpg ? 0 : 2;
            case SLOT_GRIP -> isRpg ? 0 : 2;
            case SLOT_SIDE -> 1;
            default -> 0;
        };
    }

    public static String slotKeyName(int slot) {
        return switch (slot) {
            case SLOT_OPTIC -> "optic";
            case SLOT_MUZZLE -> "muzzle";
            case SLOT_GRIP -> "grip";
            case SLOT_SIDE -> "side";
            default -> "optic";
        };
    }

    public static String getSlotLabelRu(int slot, int val, boolean pistol) {
        return switch (slot) {
            case SLOT_OPTIC -> switch (val) {
                case 1 -> "EOTech Коллиматор";
                case 2 -> "ACOG 4x Оптика";
                default -> "Мушка (Снят)";
            };
            case SLOT_MUZZLE -> switch (val) {
                case 1 -> "Тактический Глушитель";
                case 2 -> "Компенсатор ДТК";
                default -> "Штатный ствол (Снят)";
            };
            case SLOT_GRIP -> switch (val) {
                case 1 -> pistol ? "Подствольный Фонарь" : "Вертикальная Рукоять";
                case 2 -> pistol ? "Подствольный ЛЦУ" : "Угловая Рукоять";
                default -> "Без обвеса (Снят)";
            };
            case SLOT_SIDE -> val == 1 ? "PEQ-15 ЛЦУ/Фонарь" : "Пустая планка (Снят)";
            default -> "—";
        };
    }

    public static Item getPhysicalItem(int slot, int val) {
        if (val <= 0) return null;
        return switch (slot) {
            case SLOT_OPTIC -> val == 1 ? ModItems.HOLO_SIGHT.get() : ModItems.ACOG_SCOPE.get();
            case SLOT_MUZZLE -> val == 1 ? ModItems.TACTICAL_SUPPRESSOR.get() : ModItems.MUZZLE_COMPENSATOR.get();
            case SLOT_GRIP -> ModItems.VERTICAL_GRIP.get();
            case SLOT_SIDE -> ModItems.PEQ15_LASER.get();
            default -> null;
        };
    }

    public static boolean isSuppressed(ItemStack stack, String modelName) {
        return getSlot(stack, modelName, SLOT_MUZZLE) == 1;
    }

    public static boolean hasLaserModule(ItemStack stack, String modelName) {
        return getSlot(stack, modelName, SLOT_SIDE) == 1
                || (getSlot(stack, modelName, SLOT_GRIP) >= 1
                && (modelName.equals("glock19") || modelName.equals("m1911") || modelName.equals("deagle")));
    }

    public static float getRecoilMultiplier(ItemStack stack, String modelName) {
        float m = 1.0f;
        int muzzle = getSlot(stack, modelName, SLOT_MUZZLE);
        int grip = getSlot(stack, modelName, SLOT_GRIP);
        if (muzzle == 1) m *= 0.88f;       // Suppressor dampens recoil
        else if (muzzle == 2) m *= 0.72f;  // Compensator heavily reduces recoil
        if (grip == 1) m *= 0.76f;         // Vertical grip stabilizes vertical kick
        else if (grip == 2) m *= 0.85f;    // Angled grip stabilizes handling
        return m;
    }

    public static float getSpreadMultiplier(ItemStack stack, String modelName) {
        float m = 1.0f;
        if (getSlot(stack, modelName, SLOT_MUZZLE) == 2) m *= 0.84f;
        if (getSlot(stack, modelName, SLOT_GRIP) == 1) m *= 0.80f;
        if (getSlot(stack, modelName, SLOT_SIDE) == 1) m *= 0.78f; // Laser tightens hipfire!
        return m;
    }

    public static float getAdsFov(ItemStack stack, String modelName) {
        int optic = getSlot(stack, modelName, SLOT_OPTIC);
        return switch (optic) {
            case 2 -> 46.0f;  // ACOG 4x zoom!
            case 1 -> 68.0f;  // Holo 1.5x focus
            default -> 82.0f; // Iron sights
        };
    }

    public static float getAdsSpeed(ItemStack stack, String modelName) {
        return getSlot(stack, modelName, SLOT_GRIP) == 2 ? 0.28f : 0.18f;
    }
}
