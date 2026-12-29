package com.bodycam.mod.network;

import com.bodycam.mod.client.ClientWoundManager;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record WallHolePacket(double x, double y, double z, int faceOrdinal, float size) {

    public static void encode(WallHolePacket msg, FriendlyByteBuf buf) {
        buf.writeDouble(msg.x);
        buf.writeDouble(msg.y);
        buf.writeDouble(msg.z);
        buf.writeVarInt(msg.faceOrdinal);
        buf.writeFloat(msg.size);
    }

    public static WallHolePacket decode(FriendlyByteBuf buf) {
        return new WallHolePacket(
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readVarInt(),
                buf.readFloat()
        );
    }

    public static void handle(WallHolePacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                        ClientWoundManager.addWallHole(msg.x, msg.y, msg.z, Direction.from3DDataValue(msg.faceOrdinal), msg.size))
        );
        ctx.get().setPacketHandled(true);
    }
}
