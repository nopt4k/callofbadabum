package com.bodycam.mod.network;

import com.bodycam.mod.item.BodycamGunItem;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record ReloadPacket() {
    public static void encode(ReloadPacket msg, FriendlyByteBuf buf) {}

    public static ReloadPacket decode(FriendlyByteBuf buf) {
        return new ReloadPacket();
    }

    public static void handle(ReloadPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;
            ItemStack stack = player.getMainHandItem();
            if (stack.getItem() instanceof BodycamGunItem gun) {
                gun.tryReloadServer(player.serverLevel(), player, stack);
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
