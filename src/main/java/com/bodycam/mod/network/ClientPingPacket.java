package com.bodycam.mod.network;

import com.bodycam.mod.client.ClientSquadState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record ClientPingPacket(
        String callsign,
        String label,
        boolean contact,
        double x, double y, double z,
        String dimension
) {
    public static void encode(ClientPingPacket msg, FriendlyByteBuf buf) {
        buf.writeUtf(msg.callsign, 16);
        buf.writeUtf(msg.label, 40);
        buf.writeBoolean(msg.contact);
        buf.writeDouble(msg.x);
        buf.writeDouble(msg.y);
        buf.writeDouble(msg.z);
        buf.writeUtf(msg.dimension, 64);
    }

    public static ClientPingPacket decode(FriendlyByteBuf buf) {
        return new ClientPingPacket(
                buf.readUtf(16),
                buf.readUtf(40),
                buf.readBoolean(),
                buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readUtf(64)
        );
    }

    public static void handle(ClientPingPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientSquadState.addPing(msg))
        );
        ctx.get().setPacketHandled(true);
    }
}
