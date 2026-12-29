package com.bodycam.mod.network;

import com.bodycam.mod.client.ClientEffectsHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record WeaponEffectPacket(
        int effectType,
        int shooterId,
        double sx, double sy, double sz,
        double ex, double ey, double ez,
        float intensity
) {
    public static final int TYPE_RIFLE_SHOT = 0;
    public static final int TYPE_SHOTGUN_BLAST = 1;
    public static final int TYPE_SUPPRESSED_SHOT = 2;
    public static final int TYPE_RPG_LAUNCH = 3;
    public static final int TYPE_RPG_EXPLOSION = 4;
    public static final int TYPE_FRAG_EXPLOSION = 5;
    public static final int TYPE_FLASHBANG_BLAST = 6;

    public static void encode(WeaponEffectPacket msg, FriendlyByteBuf buf) {
        buf.writeInt(msg.effectType);
        buf.writeInt(msg.shooterId);
        buf.writeDouble(msg.sx);
        buf.writeDouble(msg.sy);
        buf.writeDouble(msg.sz);
        buf.writeDouble(msg.ex);
        buf.writeDouble(msg.ey);
        buf.writeDouble(msg.ez);
        buf.writeFloat(msg.intensity);
    }

    public static WeaponEffectPacket decode(FriendlyByteBuf buf) {
        return new WeaponEffectPacket(
                buf.readInt(),
                buf.readInt(),
                buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readFloat()
        );
    }

    public static void handle(WeaponEffectPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientEffectsHandler.handleEffect(msg))
        );
        ctx.get().setPacketHandled(true);
    }
}
