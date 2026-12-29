package com.bodycam.mod.registry;

import com.bodycam.mod.BodycamMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, BodycamMod.MOD_ID);

    private static RegistryObject<SoundEvent> reg(String name) {
        return SOUND_EVENTS.register(name, () ->
                SoundEvent.createVariableRangeEvent(new ResourceLocation(BodycamMod.MOD_ID, name)));
    }

    public static final RegistryObject<SoundEvent> HIT_FLESH = reg("hit_flesh");
    public static final RegistryObject<SoundEvent> HIT_HEADSHOT = reg("hit_headshot");
    public static final RegistryObject<SoundEvent> HIT_THROAT = reg("hit_throat");
    public static final RegistryObject<SoundEvent> HIT_BONE_SHATTER = reg("hit_bone_shatter");
    public static final RegistryObject<SoundEvent> NPC_PAIN_LIGHT = reg("npc_pain_light");
    public static final RegistryObject<SoundEvent> NPC_PAIN_HEAVY = reg("npc_pain_heavy");
    public static final RegistryObject<SoundEvent> KNIFE_SWING = reg("knife_swing");
    public static final RegistryObject<SoundEvent> KNIFE_STAB_FLESH = reg("knife_stab_flesh");
    public static final RegistryObject<SoundEvent> KNIFE_STAB_THROAT = reg("knife_stab_throat");
    public static final RegistryObject<SoundEvent> KNIFE_INSPECT = reg("knife_inspect");
    public static final RegistryObject<SoundEvent> GUN_INSPECT_CHECK = reg("gun_inspect_check");
    public static final RegistryObject<SoundEvent> ATT_EQUIP_OPTIC = reg("att_equip_optic");
    public static final RegistryObject<SoundEvent> ATT_EQUIP_MUZZLE = reg("att_equip_muzzle");
    public static final RegistryObject<SoundEvent> ATT_EQUIP_GRIP = reg("att_equip_grip");
    public static final RegistryObject<SoundEvent> ATT_DETACH = reg("att_detach");
    public static final RegistryObject<SoundEvent> RAGDOLL_THUD = reg("ragdoll_thud");
    public static final RegistryObject<SoundEvent> GRENADE_PIN = reg("grenade_pin");
    public static final RegistryObject<SoundEvent> GRENADE_BOUNCE = reg("grenade_bounce");
    public static final RegistryObject<SoundEvent> GRENADE_EXPLODE = reg("grenade_explode");
    public static final RegistryObject<SoundEvent> FLASHBANG_BANG = reg("flashbang_bang");
    public static final RegistryObject<SoundEvent> SMOKE_HISS = reg("smoke_hiss");
    public static final RegistryObject<SoundEvent> DISMEMBER_RIP = reg("dismember_rip");
}
