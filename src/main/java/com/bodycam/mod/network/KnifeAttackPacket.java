package com.bodycam.mod.network;

import com.bodycam.mod.item.TacticalKnifeItem;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record KnifeAttackPacket(boolean heavyStab) {
    public static void encode(KnifeAttackPacket msg, FriendlyByteBuf buf) {
        buf.writeBoolean(msg.heavyStab);
    }

    public static KnifeAttackPacket decode(FriendlyByteBuf buf) {
        return new KnifeAttackPacket(buf.readBoolean());
    }

    public static void handle(KnifeAttackPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;
            ItemStack stack = player.getMainHandItem();
            if (stack.getItem() instanceof TacticalKnifeItem knife) {
                knife.tryAttackServer(player.serverLevel(), player, stack, msg.heavyStab);
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
