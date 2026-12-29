package com.bodycam.mod.network;

import com.bodycam.mod.item.BodycamGunItem;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record ToggleAttachmentPacket(int slot) {
    public static void encode(ToggleAttachmentPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.slot);
    }

    public static ToggleAttachmentPacket decode(FriendlyByteBuf buf) {
        return new ToggleAttachmentPacket(buf.readVarInt());
    }

    public static void handle(ToggleAttachmentPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;
            ItemStack stack = player.getMainHandItem();
            if (stack.getItem() instanceof BodycamGunItem gun) {
                gun.tryCycleAttachmentServer(player.serverLevel(), player, stack, msg.slot);
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
