package com.bodycam.mod.network;

import com.bodycam.mod.BodycamMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public class ModNetwork {
    private static final String PROTOCOL = "8";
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

        CHANNEL.messageBuilder(KnifeAttackPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(KnifeAttackPacket::encode)
                .decoder(KnifeAttackPacket::decode)
                .consumerMainThread(KnifeAttackPacket::handle)
                .add();

        CHANNEL.messageBuilder(InspectPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(InspectPacket::encode)
                .decoder(InspectPacket::decode)
                .consumerMainThread(InspectPacket::handle)
                .add();

        CHANNEL.messageBuilder(PingPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(PingPacket::encode)
                .decoder(PingPacket::decode)
                .consumerMainThread(PingPacket::handle)
                .add();

        CHANNEL.messageBuilder(FlashlightPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(FlashlightPacket::encode)
                .decoder(FlashlightPacket::decode)
                .consumerMainThread(FlashlightPacket::handle)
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

        CHANNEL.messageBuilder(WeaponEffectPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(WeaponEffectPacket::encode)
                .decoder(WeaponEffectPacket::decode)
                .consumerMainThread(WeaponEffectPacket::handle)
                .add();

        CHANNEL.messageBuilder(HitmarkerPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(HitmarkerPacket::encode)
                .decoder(HitmarkerPacket::decode)
                .consumerMainThread(HitmarkerPacket::handle)
                .add();

        CHANNEL.messageBuilder(WoundSyncPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(WoundSyncPacket::encode)
                .decoder(WoundSyncPacket::decode)
                .consumerMainThread(WoundSyncPacket::handle)
                .add();

        CHANNEL.messageBuilder(ToggleAttachmentPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ToggleAttachmentPacket::encode)
                .decoder(ToggleAttachmentPacket::decode)
                .consumerMainThread(ToggleAttachmentPacket::handle)
                .add();

        CHANNEL.messageBuilder(GrenadeActionPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(GrenadeActionPacket::encode)
                .decoder(GrenadeActionPacket::decode)
                .consumerMainThread(GrenadeActionPacket::handle)
                .add();

        CHANNEL.messageBuilder(RagdollControlPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(RagdollControlPacket::encode)
                .decoder(RagdollControlPacket::decode)
                .consumerMainThread(RagdollControlPacket::handle)
                .add();

        CHANNEL.messageBuilder(RagdollSpawnPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(RagdollSpawnPacket::encode)
                .decoder(RagdollSpawnPacket::decode)
                .consumerMainThread(RagdollSpawnPacket::handle)
                .add();

        CHANNEL.messageBuilder(WallHolePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(WallHolePacket::encode)
                .decoder(WallHolePacket::decode)
                .consumerMainThread(WallHolePacket::handle)
                .add();

        CHANNEL.messageBuilder(MissionSyncPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(MissionSyncPacket::encode)
                .decoder(MissionSyncPacket::decode)
                .consumerMainThread(MissionSyncPacket::handle)
                .add();
    }
}
