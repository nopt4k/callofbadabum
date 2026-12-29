package com.bodycam.mod.client;

import com.bodycam.mod.network.ClientPingPacket;
import com.bodycam.mod.network.SquadSyncPacket;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

public class ClientSquadState {

    public record ActivePing(ClientPingPacket data, long expiresAtMs) {}

    private static boolean friendlyFire = false;
    private static boolean downedEnabled = true;
    private static List<SquadSyncPacket.MemberData> members = List.of();
    private static final List<ActivePing> pings = new ArrayList<>();

    public static void updateSquad(SquadSyncPacket packet) {
        friendlyFire = packet.friendlyFire();
        downedEnabled = packet.downedEnabled();
        members = packet.members();
    }

    public static void addPing(ClientPingPacket packet) {
        long now = System.currentTimeMillis();
        pings.removeIf(p -> p.data.callsign().equals(packet.callsign()) || p.expiresAtMs < now);
        pings.add(new ActivePing(packet, now + 8000L));
    }

    public static List<SquadSyncPacket.MemberData> getMembers() {
        return members;
    }

    public static boolean isFriendlyFire() {
        return friendlyFire;
    }

    public static boolean isDownedEnabled() {
        return downedEnabled;
    }

    public static SquadSyncPacket.MemberData findMember(UUID uuid) {
        for (SquadSyncPacket.MemberData m : members) {
            if (m.uuid().equals(uuid)) return m;
        }
        return null;
    }

    public static List<ActivePing> getActivePings() {
        long now = System.currentTimeMillis();
        Iterator<ActivePing> it = pings.iterator();
        while (it.hasNext()) {
            if (it.next().expiresAtMs < now) it.remove();
        }
        return pings;
    }
}
