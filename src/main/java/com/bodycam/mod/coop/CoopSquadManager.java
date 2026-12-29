package com.bodycam.mod.coop;

import com.bodycam.mod.BodycamMod;
import com.bodycam.mod.entity.RpgRocketEntity;
import com.bodycam.mod.item.MedkitItem;
import com.bodycam.mod.network.ModNetwork;
import com.bodycam.mod.network.SquadSyncPacket;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = BodycamMod.MOD_ID)
public class CoopSquadManager {

    public static final int BLEEDOUT_TICKS = 900; // 45 seconds for squadmates to revive
    private static boolean friendlyFireEnabled = false;
    private static boolean downedSystemEnabled = true;

    private static final Map<UUID, Integer> CALLSIGN_SLOTS = new LinkedHashMap<>();
    private static final Map<UUID, Integer> DOWNED_TIMERS = new LinkedHashMap<>();
    private static int syncTickCounter = 0;

    public static boolean isFriendlyFireEnabled() {
        return friendlyFireEnabled;
    }

    public static void setFriendlyFireEnabled(boolean enabled) {
        friendlyFireEnabled = enabled;
    }

    public static boolean isDownedSystemEnabled() {
        return downedSystemEnabled;
    }

    public static void setDownedSystemEnabled(boolean enabled) {
        downedSystemEnabled = enabled;
    }

    public static String getCallsign(UUID uuid) {
        int slot = CALLSIGN_SLOTS.computeIfAbsent(uuid, k -> CALLSIGN_SLOTS.size() + 1);
        return String.format("UNIT-%02d", slot);
    }

    public static boolean isDowned(UUID uuid) {
        return DOWNED_TIMERS.containsKey(uuid);
    }

    public static int getDownedSeconds(UUID uuid) {
        int ticks = DOWNED_TIMERS.getOrDefault(uuid, 0);
        return Math.max(0, (ticks + 19) / 20);
    }

    @SubscribeEvent
    public static void onPlayerJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            String cs = getCallsign(sp.getUUID());
            sp.sendSystemMessage(Component.literal(
                    "§a[BODYCAM CO-OP] §fПозывной назначен: §e" + cs +
                    " §7| Огонь по своим: " + (friendlyFireEnabled ? "§cВКЛ" : "§aВЫКЛ") +
                    " §7| V — метка, R — перезарядка, /bodycam arsenal all — выдать весь арсенал всем"));
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        DOWNED_TIMERS.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        DOWNED_TIMERS.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer victim)) return;

        // 1. Friendly Fire Protection for 4+ Co-op Players (Bullets, Shotguns, RPG-7!)
        if (!friendlyFireEnabled) {
            Entity attacker = event.getSource().getEntity();
            Entity direct = event.getSource().getDirectEntity();
            if (attacker == null && direct instanceof RpgRocketEntity rocket) {
                attacker = rocket.getOwner();
            }
            if (attacker instanceof ServerPlayer shooter && !shooter.getUUID().equals(victim.getUUID())) {
                event.setCanceled(true);
                return;
            }
        }

        // 2. Tactical Co-op Downed State (only triggers if at least 1 other teammate is alive!)
        if (downedSystemEnabled && !victim.isCreative() && !victim.isSpectator()) {
            if (isDowned(victim.getUUID())) {
                // Downed player takes greatly reduced bleed damage so mobs don't insta-finish them
                event.setAmount(event.getAmount() * 0.2f);
                return;
            }

            if (victim.getHealth() - event.getAmount() <= 0.5f) {
                MinecraftServer server = victim.getServer();
                if (server != null && hasAliveTeammate(server, victim)) {
                    event.setCanceled(true);
                    enterDownedState(server, victim);
                }
            }
        }
    }

    private static boolean hasAliveTeammate(MinecraftServer server, ServerPlayer victim) {
        for (ServerPlayer other : server.getPlayerList().getPlayers()) {
            if (!other.getUUID().equals(victim.getUUID())
                    && other.isAlive()
                    && !other.isSpectator()
                    && !isDowned(other.getUUID())) {
                return true;
            }
        }
        return false;
    }

    private static void enterDownedState(MinecraftServer server, ServerPlayer victim) {
        victim.setHealth(2.0f);
        DOWNED_TIMERS.put(victim.getUUID(), BLEEDOUT_TICKS);
        victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 5, false, false));
        victim.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 3, false, false));
        victim.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0, false, false));

        String cs = getCallsign(victim.getUUID());
        Component sos = Component.literal("§c§l[SOS] " + cs + " (" + victim.getName().getString()
                + ") РАНЕН! §eПодойдите с аптечкой или нажмите Shift+ПКМ для реанимации (45с)!");
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            sp.sendSystemMessage(sos);
            sp.level().playSound(null, sp.blockPosition(), SoundEvents.NOTE_BLOCK_PLING.value(),
                    SoundSource.PLAYERS, 0.8f, 0.6f);
        }
    }

    public static void reviveOrHealTeammate(ServerPlayer medic, ServerPlayer target, float healAmount, boolean heavy) {
        boolean wasDowned = DOWNED_TIMERS.remove(target.getUUID()) != null;
        target.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        target.removeEffect(MobEffects.WEAKNESS);
        target.removeEffect(MobEffects.GLOWING);
        target.removeEffect(MobEffects.POISON);
        target.removeEffect(MobEffects.WITHER);

        if (wasDowned) {
            target.setHealth(Math.min(target.getMaxHealth(), Math.max(8.0f, healAmount)));
            target.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 80, 1));
        } else {
            target.heal(healAmount);
        }

        if (heavy) {
            target.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 120, 0));
            target.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 300, 0));
        }

        target.level().playSound(null, target.blockPosition(), SoundEvents.PLAYER_LEVELUP,
                SoundSource.PLAYERS, 0.7f, 1.4f);

        String medicCs = getCallsign(medic.getUUID());
        String targetCs = getCallsign(target.getUUID());
        String msg = wasDowned
                ? "§a[MED] §e" + medicCs + " §fреанимировал §e" + targetCs + " (" + target.getName().getString() + ")!"
                : "§a[MED] §e" + medicCs + " §fперевязал §e" + targetCs + " (+" + (int) healAmount + " HP)";

        MinecraftServer server = medic.getServer();
        if (server != null) {
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                sp.sendSystemMessage(Component.literal(msg));
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerInteractEntity(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide()) return;
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        if (!(event.getEntity() instanceof ServerPlayer medic)) return;
        if (!(event.getTarget() instanceof ServerPlayer target)) return;
        if (isDowned(medic.getUUID())) return;

        ItemStack stack = medic.getMainHandItem();
        boolean targetDowned = isDowned(target.getUUID());

        // Case 1: Using a 3D Medkit directly on a teammate (heals or revives!)
        if (stack.getItem() instanceof MedkitItem medkit) {
            if (targetDowned || target.getHealth() < target.getMaxHealth()) {
                reviveOrHealTeammate(medic, target, medkit.getHealAmount(), medkit.isHeavyKit());
                if (!medic.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                event.setCanceled(true);
            }
            return;
        }

        // Case 2: Field revive without medkit (Shift + Right-Click on a downed teammate)
        if (targetDowned && medic.isShiftKeyDown()) {
            reviveOrHealTeammate(medic, target, 8.0f, false);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;

        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        if (players.isEmpty()) return;

        // Tick downed timers
        List<UUID> expired = new ArrayList<>();
        for (Map.Entry<UUID, Integer> entry : DOWNED_TIMERS.entrySet()) {
            ServerPlayer sp = server.getPlayerList().getPlayer(entry.getKey());
            if (sp == null || !sp.isAlive()) {
                expired.add(entry.getKey());
                continue;
            }
            int left = entry.getValue() - 1;
            if (left <= 0) {
                expired.add(entry.getKey());
                sp.sendSystemMessage(Component.literal("§c[BODYCAM] Вы истекли кровью..."));
                sp.kill();
            } else {
                entry.setValue(left);
                if (left % 20 == 0) {
                    sp.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 5, false, false));
                    sp.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 3, false, false));
                    sp.addEffect(new MobEffectInstance(MobEffects.GLOWING, 40, 0, false, false));
                }
            }
        }
        for (UUID id : expired) {
            DOWNED_TIMERS.remove(id);
        }

        // Sync Squad HUD Telemetry to all 4+ clients every 10 ticks (0.5 sec)
        syncTickCounter++;
        if (syncTickCounter >= 10) {
            syncTickCounter = 0;
            List<SquadSyncPacket.MemberData> list = new ArrayList<>();
            for (ServerPlayer sp : players) {
                String held = sp.getMainHandItem().isEmpty()
                        ? "UNARMED"
                        : sp.getMainHandItem().getHoverName().getString();
                if (held.length() > 18) held = held.substring(0, 18);

                list.add(new SquadSyncPacket.MemberData(
                        sp.getUUID(),
                        sp.getName().getString(),
                        getCallsign(sp.getUUID()),
                        sp.getHealth(),
                        sp.getMaxHealth(),
                        isDowned(sp.getUUID()),
                        getDownedSeconds(sp.getUUID()),
                        sp.getX(), sp.getY(), sp.getZ(),
                        sp.level().dimension().location().toString(),
                        held
                ));
            }
            ModNetwork.CHANNEL.send(PacketDistributor.ALL.noArg(),
                    new SquadSyncPacket(friendlyFireEnabled, downedSystemEnabled, list));
        }
    }
}
