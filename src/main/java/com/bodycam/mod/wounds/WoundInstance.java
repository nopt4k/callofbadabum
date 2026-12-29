package com.bodycam.mod.wounds;

import net.minecraft.network.FriendlyByteBuf;

public record WoundInstance(
        WoundType type,
        float localX,
        float localY,
        float localZ,
        float normalX,
        float normalZ,
        float twistDeg
) {
    public int seed() {
        int h = Float.floatToIntBits(twistDeg);
        h = 31 * h + Float.floatToIntBits(localX);
        h = 31 * h + Float.floatToIntBits(localY);
        h = 31 * h + type.ordinal() * 7919;
        return h;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(type.ordinal());
        buf.writeFloat(localX);
        buf.writeFloat(localY);
        buf.writeFloat(localZ);
        buf.writeFloat(normalX);
        buf.writeFloat(normalZ);
        buf.writeFloat(twistDeg);
    }

    public static WoundInstance decode(FriendlyByteBuf buf) {
        return new WoundInstance(
                WoundType.byOrdinal(buf.readVarInt()),
                buf.readFloat(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readFloat()
        );
    }
}
