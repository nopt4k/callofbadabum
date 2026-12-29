package com.bodycam.mod.network;

import com.bodycam.mod.client.ClientMissionState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record MissionSyncPacket(
        boolean active,
        String title,
        String objective,
        int stage,
        int maxStages,
        int enemiesRemaining
) {
    public static void encode(MissionSyncPacket msg, FriendlyByteBuf buf) {
        buf.writeBoolean(msg.active);
        buf.writeUtf(msg.title);
        buf.writeUtf(msg.objective);
        buf.writeVarInt(msg.stage);
        buf.writeVarInt(msg.maxStages);
        buf.writeVarInt(msg.enemiesRemaining);
    }

    public static MissionSyncPacket decode(FriendlyByteBuf buf) {
        return new MissionSyncPacket(
                buf.readBoolean(),
                buf.readUtf(),
                buf.readUtf(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt()
        );
    }

    public static void handle(MissionSyncPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                        ClientMissionState.update(msg.active, msg.title, msg.objective,
                                msg.stage, msg.maxStages, msg.enemiesRemaining))
        );
        ctx.get().setPacketHandled(true);
    }
}
