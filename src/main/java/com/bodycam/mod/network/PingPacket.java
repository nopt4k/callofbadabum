package com.bodycam.mod.network;

import com.bodycam.mod.coop.CoopSquadManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.function.Supplier;

public record PingPacket() {
    public static void encode(PingPacket msg, FriendlyByteBuf buf) {}

    public static PingPacket decode(FriendlyByteBuf buf) {
        return new PingPacket();
    }

    public static void handle(PingPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;
            ServerLevel level = player.serverLevel();

            Vec3 eye = player.getEyePosition();
            Vec3 look = player.getLookAngle();
            double range = 110.0;
            Vec3 end = eye.add(look.scale(range));

            HitResult blockHit = level.clip(new ClipContext(
                    eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            Vec3 targetPos = blockHit.getLocation();

            AABB box = player.getBoundingBox().expandTowards(look.scale(range)).inflate(1.2);
            EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
                    player, eye, targetPos, box,
                    e -> !e.isSpectator() && e.isPickable() && e instanceof LivingEntity && !e.equals(player),
                    eye.distanceToSqr(targetPos)
            );

            boolean isContact = false;
            String label = "MARK";
            if (entityHit != null && entityHit.getEntity() instanceof LivingEntity living) {
                targetPos = entityHit.getLocation();
                isContact = !(living instanceof ServerPlayer);
                label = isContact ? ("CONTACT: " + living.getName().getString()) : living.getName().getString();
                if (isContact) {
                    living.addEffect(new MobEffectInstance(MobEffects.GLOWING, 80, 0, false, false));
                }
            }

            String cs = CoopSquadManager.getCallsign(player.getUUID());
            String dim = level.dimension().location().toString();
            int dist = (int) Math.round(eye.distanceTo(targetPos));

            ModNetwork.CHANNEL.send(PacketDistributor.ALL.noArg(),
                    new ClientPingPacket(cs, label, isContact, targetPos.x, targetPos.y, targetPos.z, dim));

            Component radio = Component.literal((isContact ? "§c[RADIO] " : "§e[RADIO] ")
                    + cs + " (" + player.getName().getString() + "): §f" + label + " §7(" + dist + "m)");

            for (ServerPlayer sp : level.players()) {
                sp.sendSystemMessage(radio);
                sp.level().playSound(null, sp.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP,
                        SoundSource.PLAYERS, 0.45f, isContact ? 1.55f : 1.15f);
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
