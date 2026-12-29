package com.bodycam.mod.network;

import com.bodycam.mod.BodycamMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public class ModNetwork {
    private static final String PROTOCOL = "2";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(BodycamMod.MOD_ID, "main"),
            () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals
    );

    public static void register() {
        int id = 0;
        CHANNEL.messageBuilder(ShootPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ShootPacket::encode)
                .decoder(ShootPacket::decode)
                .consumerMainThread(ShootPacket::handle)
                .add();

        CHANNEL.messageBuilder(ReloadPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ReloadPacket::encode)
                .decoder(ReloadPacket::decode)
                .consumerMainThread(ReloadPacket::handle)
                .add();

        CHANNEL.messageBuilder(PingPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(PingPacket::encode)
                .decoder(PingPacket::decode)
                .consumerMainThread(PingPacket::handle)
                .add();

        CHANNEL.messageBuilder(SquadSyncPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SquadSyncPacket::encode)
                .decoder(SquadSyncPacket::decode)
                .consumerMainThread(SquadSyncPacket::handle)
                .add();

        CHANNEL.messageBuilder(ClientPingPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ClientPingPacket::encode)
                .decoder(ClientPingPacket::decode)
                .consumerMainThread(ClientPingPacket::handle)
                .add();
    }
}
