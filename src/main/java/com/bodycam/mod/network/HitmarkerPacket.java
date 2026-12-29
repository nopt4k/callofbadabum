package com.bodycam.mod.network;

import com.bodycam.mod.client.ClientEffectsHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record HitmarkerPacket(
        boolean headshot,
        boolean killed,
        String killerCallsign,
        String victimName,
        String weaponName
) {
    public static void encode(HitmarkerPacket msg, FriendlyByteBuf buf) {
        buf.writeBoolean(msg.headshot);
        buf.writeBoolean(msg.killed);
        buf.writeUtf(msg.killerCallsign, 16);
        buf.writeUtf(msg.victimName, 32);
        buf.writeUtf(msg.weaponName, 32);
    }

    public static HitmarkerPacket decode(FriendlyByteBuf buf) {
        return new HitmarkerPacket(
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readUtf(16),
                buf.readUtf(32),
                buf.readUtf(32)
        );
    }

    public static void handle(HitmarkerPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientEffectsHandler.handleHitmarker(msg))
        );
        ctx.get().setPacketHandled(true);
    }
}
