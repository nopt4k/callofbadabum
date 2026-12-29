package com.bodycam.mod.network;

import com.bodycam.mod.client.ClientSquadState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

public record SquadSyncPacket(boolean friendlyFire, boolean downedEnabled, List<MemberData> members) {

    public record MemberData(
            UUID uuid,
            String name,
            String callsign,
            float health,
            float maxHealth,
            boolean downed,
            int downedSeconds,
            double x, double y, double z,
            String dimension,
            String weapon
    ) {}

    public static void encode(SquadSyncPacket msg, FriendlyByteBuf buf) {
        buf.writeBoolean(msg.friendlyFire);
        buf.writeBoolean(msg.downedEnabled);
        buf.writeInt(msg.members.size());
        for (MemberData m : msg.members) {
            buf.writeUUID(m.uuid);
            buf.writeUtf(m.name, 32);
            buf.writeUtf(m.callsign, 16);
            buf.writeFloat(m.health);
            buf.writeFloat(m.maxHealth);
            buf.writeBoolean(m.downed);
            buf.writeInt(m.downedSeconds);
            buf.writeDouble(m.x);
            buf.writeDouble(m.y);
            buf.writeDouble(m.z);
            buf.writeUtf(m.dimension, 64);
            buf.writeUtf(m.weapon, 32);
        }
    }

    public static SquadSyncPacket decode(FriendlyByteBuf buf) {
        boolean ff = buf.readBoolean();
        boolean downed = buf.readBoolean();
        int count = buf.readInt();
        List<MemberData> members = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            members.add(new MemberData(
                    buf.readUUID(),
                    buf.readUtf(32),
                    buf.readUtf(16),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readBoolean(),
                    buf.readInt(),
                    buf.readDouble(), buf.readDouble(), buf.readDouble(),
                    buf.readUtf(64),
                    buf.readUtf(32)
            ));
        }
        return new SquadSyncPacket(ff, downed, members);
    }

    public static void handle(SquadSyncPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientSquadState.updateSquad(msg))
        );
        ctx.get().setPacketHandled(true);
    }
}
