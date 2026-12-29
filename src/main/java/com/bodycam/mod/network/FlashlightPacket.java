package com.bodycam.mod.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record FlashlightPacket(boolean flashlightOn) {
    public static void encode(FlashlightPacket msg, FriendlyByteBuf buf) {
        buf.writeBoolean(msg.flashlightOn);
    }

    public static FlashlightPacket decode(FriendlyByteBuf buf) {
        return new FlashlightPacket(buf.readBoolean());
    }

    public static void handle(FlashlightPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;
            player.level().playSound(null, player.blockPosition(), SoundEvents.LEVER_CLICK,
                    SoundSource.PLAYERS, 0.45f, msg.flashlightOn ? 1.7f : 1.2f);
            if (msg.flashlightOn) {
                player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 12000, 0, false, false, false));
            } else {
                player.removeEffect(MobEffects.NIGHT_VISION);
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
