package com.bodycam.mod.network;

import com.bodycam.mod.client.ClientWoundManager;
import com.bodycam.mod.wounds.WoundInstance;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public record WoundSyncPacket(int entityId, List<WoundInstance> wounds) {

    public static void encode(WoundSyncPacket msg, FriendlyByteBuf buf) {
        buf.writeInt(msg.entityId);
        buf.writeVarInt(msg.wounds.size());
        for (WoundInstance w : msg.wounds) {
            w.encode(buf);
        }
    }

    public static WoundSyncPacket decode(FriendlyByteBuf buf) {
        int entityId = buf.readInt();
        int count = buf.readVarInt();
        List<WoundInstance> list = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            list.add(WoundInstance.decode(buf));
        }
        return new WoundSyncPacket(entityId, list);
    }

    public static void handle(WoundSyncPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientWoundManager.syncEntityWounds(msg.entityId, msg.wounds))
        );
        ctx.get().setPacketHandled(true);
    }
}
