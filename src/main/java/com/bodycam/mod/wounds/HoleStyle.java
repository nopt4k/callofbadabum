package com.bodycam.mod.wounds;

import com.bodycam.mod.BodycamMod;
import net.minecraft.resources.ResourceLocation;

public enum HoleStyle {
    SMALL_9MM("textures/decal/hole_small.png", 0.14f),
    MEDIUM_RIFLE("textures/decal/hole_medium.png", 0.19f),
    LARGE_HEAVY("textures/decal/hole_large.png", 0.25f),
    BUCKSHOT_CLUSTER("textures/decal/hole_buckshot.png", 0.30f),
    SHOTGUN_BONES("textures/decal/hole_shotgun_bones.png", 0.38f),
    THROAT_ARTERIAL("textures/decal/hole_throat_arterial.png", 0.23f);

    public final ResourceLocation texture;
    public final float worldSize;

    HoleStyle(String path, float worldSize) {
        this.texture = new ResourceLocation(BodycamMod.MOD_ID, path);
        this.worldSize = worldSize;
    }

    public static HoleStyle byOrdinal(int i) {
        HoleStyle[] vals = values();
        return vals[Math.max(0, Math.min(vals.length - 1, i))];
    }
}
