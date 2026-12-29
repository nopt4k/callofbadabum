package com.bodycam.mod.network;

import com.bodycam.mod.item.BodycamGunItem;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record ShootPacket(boolean aiming) {
    public static void encode(ShootPacket msg, FriendlyByteBuf buf) {
        buf.writeBoolean(msg.aiming);
    }

    public static ShootPacket decode(FriendlyByteBuf buf) {
        return new ShootPacket(buf.readBoolean());
    }

    public static void handle(ShootPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;
            ItemStack stack = player.getMainHandItem();
            if (stack.getItem() instanceof BodycamGunItem gun) {
                gun.tryFireServer(player.serverLevel(), player, stack, msg.aiming);
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
