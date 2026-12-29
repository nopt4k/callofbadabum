package com.bodycam.mod.client;

import com.bodycam.mod.BodycamMod;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = BodycamMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public class ModKeyBindings {

    public static final KeyMapping RELOAD = new KeyMapping(
            "key.bodycammod.reload", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, "key.categories.bodycammod");

    public static final KeyMapping TOGGLE_BODYCAM = new KeyMapping(
            "key.bodycammod.toggle_bodycam", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, "key.categories.bodycammod");

    public static final KeyMapping LEAN_LEFT = new KeyMapping(
            "key.bodycammod.lean_left", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, "key.categories.bodycammod");

    public static final KeyMapping LEAN_RIGHT = new KeyMapping(
            "key.bodycammod.lean_right", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C, "key.categories.bodycammod");

    public static final KeyMapping TACTICAL_PING = new KeyMapping(
            "key.bodycammod.ping", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, "key.categories.bodycammod");

    public static final KeyMapping TACTICAL_LIGHT = new KeyMapping(
            "key.bodycammod.tactical_light", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_L, "key.categories.bodycammod");

    public static final KeyMapping INSPECT_WEAPON = new KeyMapping(
            "key.bodycammod.inspect", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, "key.categories.bodycammod");

    public static final KeyMapping CUSTOMIZE_WEAPON = new KeyMapping(
            "key.bodycammod.customize", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, "key.categories.bodycammod");

    @SubscribeEvent
    public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        event.register(RELOAD);
        event.register(TOGGLE_BODYCAM);
        event.register(LEAN_LEFT);
        event.register(LEAN_RIGHT);
        event.register(TACTICAL_PING);
        event.register(TACTICAL_LIGHT);
        event.register(INSPECT_WEAPON);
        event.register(CUSTOMIZE_WEAPON);
    }
}
