package com.bodycam.mod.network;

import com.bodycam.mod.client.ragdoll.RagdollPhysicsManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record RagdollSpawnPacket(
        int entityId,
        int skinType,
        double x, double y, double z,
        float bodyYaw,
        double impX, double impY, double impZ,
        int hitZoneOrdinal,
        int exposedBonesMask,
        boolean throatArterial,
        int detachedMask
) {
    public static final int SKIN_TESTER = 0;
    public static final int SKIN_ZOMBIE = 1;
    public static final int SKIN_SKELETON = 2;
    public static final int SKIN_PILLAGER = 3;
    public static final int SKIN_HUSK = 4;
    public static final int SKIN_DROWNED = 5;
    public static final int SKIN_PIGLIN = 6;
    public static final int SKIN_STEVE = 7;
    public static final int SKIN_ENEMY_ASSAULT = 8;
    public static final int SKIN_ENEMY_MEDIC = 9;
    public static final int SKIN_ENEMY_SHOTGUN = 10;
    public static final int SKIN_ENEMY_RPG = 11;

    public static final int DETACH_HEAD = 1 << 0;
    public static final int DETACH_LEFT_ARM = 1 << 1;
    public static final int DETACH_RIGHT_ARM = 1 << 2;
    public static final int DETACH_LEFT_LEG = 1 << 3;
    public static final int DETACH_RIGHT_LEG = 1 << 4;
    public static final int DETACH_ALL_LIMBS = DETACH_HEAD | DETACH_LEFT_ARM | DETACH_RIGHT_ARM | DETACH_LEFT_LEG | DETACH_RIGHT_LEG;

    public static void encode(RagdollSpawnPacket msg, FriendlyByteBuf buf) {
        buf.writeInt(msg.entityId);
        buf.writeVarInt(msg.skinType);
        buf.writeDouble(msg.x);
        buf.writeDouble(msg.y);
        buf.writeDouble(msg.z);
        buf.writeFloat(msg.bodyYaw);
        buf.writeDouble(msg.impX);
        buf.writeDouble(msg.impY);
        buf.writeDouble(msg.impZ);
        buf.writeVarInt(msg.hitZoneOrdinal);
        buf.writeInt(msg.exposedBonesMask);
        buf.writeBoolean(msg.throatArterial);
        buf.writeInt(msg.detachedMask);
    }

    public static RagdollSpawnPacket decode(FriendlyByteBuf buf) {
        return new RagdollSpawnPacket(
                buf.readInt(),
                buf.readVarInt(),
                buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readFloat(),
                buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readVarInt(),
                buf.readInt(),
                buf.readBoolean(),
                buf.readInt()
        );
    }

    public static void handle(RagdollSpawnPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> RagdollPhysicsManager.spawnRagdoll(msg))
        );
        ctx.get().setPacketHandled(true);
    }
}
