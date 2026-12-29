package com.bodycam.mod.network;

import com.bodycam.mod.client.ragdoll.RagdollPhysicsManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record RagdollControlPacket(int action, int value) {
    public static final int ACTION_CLEAR_ALL = 0;
    public static final int ACTION_SET_PERSIST = 1;
    public static final int ACTION_SET_MAX = 2;

    public static void encode(RagdollControlPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.action);
        buf.writeVarInt(msg.value);
    }

    public static RagdollControlPacket decode(FriendlyByteBuf buf) {
        return new RagdollControlPacket(buf.readVarInt(), buf.readVarInt());
    }

    public static void handle(RagdollControlPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
                    switch (msg.action) {
                        case ACTION_CLEAR_ALL -> RagdollPhysicsManager.clearAll();
                        case ACTION_SET_PERSIST -> RagdollPhysicsManager.setPersistentCorpses(msg.value != 0);
                        case ACTION_SET_MAX -> RagdollPhysicsManager.setMaxRagdolls(msg.value);
                    }
                })
        );
        ctx.get().setPacketHandled(true);
    }
}
