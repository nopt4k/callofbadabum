package com.bodycam.mod.network;

import com.bodycam.mod.item.BodycamGunItem;
import com.bodycam.mod.item.MedkitItem;
import com.bodycam.mod.item.TacticalGrenadeItem;
import com.bodycam.mod.item.TacticalKnifeItem;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record InspectPacket() {
    public static void encode(InspectPacket msg, FriendlyByteBuf buf) {}

    public static InspectPacket decode(FriendlyByteBuf buf) {
        return new InspectPacket();
    }

    public static void handle(InspectPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;
            ItemStack stack = player.getMainHandItem();
            if (stack.getItem() instanceof BodycamGunItem gun) {
                gun.tryInspectServer(player.serverLevel(), player, stack);
            } else if (stack.getItem() instanceof TacticalKnifeItem knife) {
                knife.tryInspectServer(player.serverLevel(), player, stack);
            } else if (stack.getItem() instanceof TacticalGrenadeItem grenade) {
                grenade.tryInspectServer(player.serverLevel(), player, stack);
            } else if (stack.getItem() instanceof MedkitItem medkit) {
                medkit.tryInspectServer(player.serverLevel(), player, stack);
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
