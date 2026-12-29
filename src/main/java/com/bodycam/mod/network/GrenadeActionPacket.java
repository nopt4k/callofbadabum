package com.bodycam.mod.network;

import com.bodycam.mod.item.TacticalGrenadeItem;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record GrenadeActionPacket(int action, int remainingFuseTicks) {
    public static final int ACTION_PULL_PIN = 0;
    public static final int ACTION_THROW = 1;
    public static final int ACTION_OVERCOOK = 2;

    public static void encode(GrenadeActionPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.action);
        buf.writeVarInt(msg.remainingFuseTicks);
    }

    public static GrenadeActionPacket decode(FriendlyByteBuf buf) {
        return new GrenadeActionPacket(buf.readVarInt(), buf.readVarInt());
    }

    public static void handle(GrenadeActionPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;
            ItemStack stack = player.getMainHandItem();
            if (stack.getItem() instanceof TacticalGrenadeItem grenade) {
                switch (msg.action) {
                    case ACTION_PULL_PIN -> grenade.onPullPinServer(player.serverLevel(), player, stack);
                    case ACTION_THROW -> grenade.onThrowServer(player.serverLevel(), player, stack, msg.remainingFuseTicks, false);
                    case ACTION_OVERCOOK -> grenade.onThrowServer(player.serverLevel(), player, stack, 1, true);
                }
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
