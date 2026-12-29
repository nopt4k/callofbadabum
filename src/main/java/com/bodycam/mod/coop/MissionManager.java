package com.bodycam.mod.coop;

import com.bodycam.mod.BodycamMod;
import com.bodycam.mod.entity.EnemyRole;
import com.bodycam.mod.entity.TacticalEnemyEntity;
import com.bodycam.mod.network.MissionSyncPacket;
import com.bodycam.mod.network.ModNetwork;
import com.bodycam.mod.registry.ModEntities;
import com.bodycam.mod.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * Story / Text Tactical Mission 1: ОПЕРАЦИЯ «ЧЁРНЫЙ ПЕРИМЕТР»
 * - Builds an optional CQB Tactical Sector-4 Compound with solid concrete walls, sandbags,
 *   pillars, wooden crates, flank lanes, and an elevated RPG balcony so smart enemies
 *   immediately demonstrate wall-cover, peeking, flanking, and medic teamwork!
 * - Can also run in-place on the player's own map (/bodycam mission start here).
 */
@Mod.EventBusSubscriber(modid = BodycamMod.MOD_ID)
public class MissionManager {

    private static final String MISSION_TITLE = "ОПЕРАЦИЯ «ЧЁРНЫЙ ПЕРИМЕТР»";

    private static boolean active = false;
    private static ServerLevel activeLevel = null;
    private static BlockPos originPos = BlockPos.ZERO;
    private static int stage = 0; // 1..3
    private static int transitionTicks = 0;
    private static long missionStartMs = 0L;
    private static int totalKills = 0;
    private static final List<UUID> activeEnemyIds = new ArrayList<>();
    private static int syncCounter = 0;

    public static void startMission1(ServerPlayer leader, boolean buildArena) {
        ServerLevel sl = leader.serverLevel();
        if (active) {
            stopMission(sl, "Предыдущая операция прервана — запускаем заново.");
        }

        active = true;
        activeLevel = sl;
        stage = 1;
        transitionTicks = 0;
        missionStartMs = System.currentTimeMillis();
        totalKills = 0;
        activeEnemyIds.clear();

        // Place arena center 18 blocks North (-Z) or in front of player so they start at the South entrance!
        BlockPos pPos = leader.blockPosition();
        originPos = new BlockPos(pPos.getX(), pPos.getY(), pPos.getZ() - 18);

        if (buildArena) {
            buildSector4Arena(sl, originPos);
            // Position player safely behind starting concrete barricade facing North into the compound
            leader.teleportTo(originPos.getX() + 0.5, originPos.getY() + 0.1, originPos.getZ() + 15.5);
        }

        // Story Radio Briefing (Text Mission Dialogue!)
        radio(sl, "§8==================================================");
        radio(sl, "§b§l[МИССИЯ 1 // " + MISSION_TITLE + "]");
        radio(sl, "§b[ШТАБ-1]: §fВнимание, группа! Захвачен сектор-4. Внутри укрепился обученный тактический отряд.");
        radio(sl, "§b[ШТАБ-1]: §fПротивник работает умно: прячется за стенами и блоками, выглядывает из-за углов, прикрывает раненых и тащит с собой полевых медиков.");
        radio(sl, "§e[СОВЕТ]: §fНе бегите в лоб! Занимайте укрытия, используйте гранаты (M67/M84/Дым) и снимайте медиков первыми.");
        radio(sl, "§8==================================================");

        spawnStage1(sl);
        syncHud();
    }

    public static void stopMission(ServerLevel sl, String reason) {
        if (!active) return;
        for (UUID id : activeEnemyIds) {
            Entity e = sl.getEntity(id);
            if (e != null) e.discard();
        }
        activeEnemyIds.clear();
        active = false;
        stage = 0;
        transitionTicks = 0;
        radio(sl, "§7[ШТАБ-1]: " + reason);
        syncHud();
    }

    public static boolean isActive() {
        return active;
    }

    private static void spawnStage1(ServerLevel sl) {
        radio(sl, "§6[ЭТАП 1/3 — ВНЕШНИЙ ПЕРИМЕТР]: §fЗачистите передовую заставу (2 Штурмовика + 1 Полевой Медик).");
        radio(sl, "§c[ПЕРЕХВАТ // ВРАГ]: §7«Контакт на южном входе! Всем за стены, медик — держись за бетонными блоками!»");

        spawnMissionEnemy(sl, EnemyRole.ASSAULT, -7, 0, 2);
        spawnMissionEnemy(sl, EnemyRole.ASSAULT, 7, 0, 1);
        spawnMissionEnemy(sl, EnemyRole.MEDIC, 0, 0, -4);
        playRadioCue(sl, 1.0f);
    }

    private static void spawnStage2(ServerLevel sl) {
        radio(sl, "§6[ЭТАП 2/3 — ШТУРМОВАЯ ГРУППА]: §fОтбить контратаку с дробовиками! (2 Дробовика + 1 Штурмовик + 1 Медик)");
        radio(sl, "§c[ПЕРЕХВАТ // ВРАГ]: §7«Первая линия пала! Группа прорыва с дробовиками — перебежками от стены к стене, зажимайте их с флангов!»");

        spawnMissionEnemy(sl, EnemyRole.SHOTGUNNER, -9, 0, -4);
        spawnMissionEnemy(sl, EnemyRole.SHOTGUNNER, 9, 0, -4);
        spawnMissionEnemy(sl, EnemyRole.ASSAULT, -2, 0, -9);
        spawnMissionEnemy(sl, EnemyRole.MEDIC, 3, 0, -10);
        playRadioCue(sl, 1.15f);
    }

    private static void spawnStage3(ServerLevel sl) {
        radio(sl, "§c[ЭТАП 3/3 — ТЯЖЁЛЫЙ ЗАСЛОН]: §fЛиквидировать гранатомётчика с РПГ-7 и остатки гарнизона!");
        radio(sl, "§b[ШТАБ-1]: §fТРЕВОГА! На северной позиции вышел боец с §eРПГ-7§f! Увидите §cкрасный лазер§f — немедленно ныряйте за стену!");
        radio(sl, "§c[ПЕРЕХВАТ // ВРАГ]: §7«Держать сектор любой ценой! Гранатомётчик — работай по укрытиям, медик — латай бойцов!»");

        spawnMissionEnemy(sl, EnemyRole.RPG, 0, 3, -13);       // Elevated sniper/RPG cover deck!
        spawnMissionEnemy(sl, EnemyRole.ASSAULT, -8, 0, -8);
        spawnMissionEnemy(sl, EnemyRole.ASSAULT, 8, 0, -8);
        spawnMissionEnemy(sl, EnemyRole.SHOTGUNNER, -4, 0, -3);
        spawnMissionEnemy(sl, EnemyRole.MEDIC, 4, 0, -10);
        playRadioCue(sl, 0.82f);
    }

    private static void spawnMissionEnemy(ServerLevel sl, EnemyRole role, int ox, int oy, int oz) {
        TacticalEnemyEntity enemy = ModEntities.TACTICAL_ENEMY.get().create(sl);
        if (enemy == null) return;
        BlockPos targetPos = originPos.offset(ox, oy, oz);
        // Ensure valid standable Y if running on custom terrain ("here" mode)
        for (int dy = 3; dy >= -3; dy--) {
            BlockPos check = targetPos.offset(0, dy, 0);
            if (!sl.getBlockState(check.below()).getCollisionShape(sl, check.below()).isEmpty()
                    && sl.getBlockState(check).getCollisionShape(sl, check).isEmpty()
                    && sl.getBlockState(check.above()).getCollisionShape(sl, check.above()).isEmpty()) {
                targetPos = check;
                break;
            }
        }
        enemy.moveTo(targetPos.getX() + 0.5, targetPos.getY(), targetPos.getZ() + 0.5, 0.0f, 0.0f);
        enemy.configureRole(role);
        enemy.setMissionUnit(true);

        // Immediately aggro nearest player so they sprint straight to cover instead of standing idle
        ServerPlayer nearest = null;
        double bestD = Double.MAX_VALUE;
        for (ServerPlayer sp : sl.players()) {
            double d = sp.distanceToSqr(enemy);
            if (d < bestD && !sp.isCreative() && !sp.isSpectator()) {
                bestD = d;
                nearest = sp;
            }
        }
        if (nearest == null && !sl.players().isEmpty()) {
            nearest = sl.players().get(0);
        }
        if (nearest != null) enemy.setTarget(nearest);

        sl.addFreshEntity(enemy);
        activeEnemyIds.add(enemy.getUUID());
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !active || activeLevel == null) return;

        // Clean dead enemies and count kills
        int aliveCount = 0;
        Iterator<UUID> it = activeEnemyIds.iterator();
        while (it.hasNext()) {
            UUID id = it.next();
            Entity e = activeLevel.getEntity(id);
            if (e == null || !e.isAlive()) {
                it.remove();
                totalKills++;
            } else {
                aliveCount++;
            }
        }

        if (transitionTicks > 0) {
            transitionTicks--;
            if (transitionTicks == 0) {
                if (stage == 2) {
                    spawnStage2(activeLevel);
                } else if (stage == 3) {
                    spawnStage3(activeLevel);
                }
                syncHud();
            }
            return;
        }

        if (aliveCount == 0) {
            if (stage < 3) {
                stage++;
                transitionTicks = 80; // 4 second breather to reload & bandage with IFAK!
                radio(activeLevel, "§a[ШТАБ-1]: §fВолна подавлена! Есть 4 секунды на перезарядку и перевязку (IFAK) — подходит подкрепление!");
                playRadioCue(activeLevel, 1.35f);
                syncHud();
            } else {
                completeMission(activeLevel);
            }
            return;
        }

        syncCounter++;
        if (syncCounter % 15 == 0) {
            syncHud();
        }
    }

    private static void completeMission(ServerLevel sl) {
        long elapsedSec = Math.max(1L, (System.currentTimeMillis() - missionStartMs) / 1000L);
        long mins = elapsedSec / 60;
        long secs = elapsedSec % 60;

        active = false;
        stage = 0;
        activeEnemyIds.clear();
        syncHud();

        radio(sl, "§8==================================================");
        radio(sl, "§a§l[МИССИЯ 1 ВЫПОЛНЕНА // СЕКТОР-4 ЗАЧИЩЕН!]");
        radio(sl, "§b[ШТАБ-1]: §fБлестящая работа, оперативники! Вражеский отряд полностью нейтрализован.");
        radio(sl, String.format("§fБоевая сводка: §eУбито врагов: %d §7| §bВремя: %02d:%02d", totalKills, mins, secs));
        radio(sl, "§a[НАГРАДА]: §fСброшен ящик снабжения (гранаты M67/M84/M18 + Полевая аптечка).");
        radio(sl, "§8==================================================");

        for (ServerPlayer sp : sl.players()) {
            sp.getInventory().add(new ItemStack(ModItems.FRAG_GRENADE.get(), 3));
            sp.getInventory().add(new ItemStack(ModItems.FLASHBANG_GRENADE.get(), 2));
            sp.getInventory().add(new ItemStack(ModItems.SMOKE_GRENADE.get(), 2));
            sp.getInventory().add(new ItemStack(ModItems.FIELD_MEDKIT.get(), 1));
            sl.playSound(null, sp.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.9f, 1.0f);
        }
    }

    private static void syncHud() {
        String obj = "";
        if (active) {
            if (transitionTicks > 0) {
                obj = "Передышка — перезарядка и перевязка... (Волна " + stage + "/3)";
            } else {
                obj = switch (stage) {
                    case 1 -> "Зачистить внешний периметр (Штурмовики + Медик)";
                    case 2 -> "Отбить штурм с дробовиками и медиком";
                    default -> "Уничтожить расчёт РПГ-7 и тяжёлый заслон";
                };
            }
        }
        ModNetwork.CHANNEL.send(PacketDistributor.ALL.noArg(),
                new MissionSyncPacket(active, MISSION_TITLE, obj, stage, 3, activeEnemyIds.size()));
    }

    private static void radio(ServerLevel sl, String msg) {
        for (ServerPlayer sp : sl.players()) {
            sp.sendSystemMessage(Component.literal(msg));
        }
    }

    private static void playRadioCue(ServerLevel sl, float pitch) {
        for (ServerPlayer sp : sl.players()) {
            sl.playSound(null, sp.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.7f, pitch);
        }
    }

    /**
     * Builds a rich 32x36 Tactical CQB Sector-4 Compound with:
     * - Concrete floor & high perimeter walls
     * - Half-height sandbag/concrete barricades (1 block tall — crouch to hide, stand to peek!)
     * - Full-height 3-block concrete L-walls & pillars (lean left/right around corners!)
     * - Wooden supply crates & flanking corridors
     * - Elevated North Concrete Deck (Y+3) with waist-high parapet for the Stage-3 RPG-7 Boss!
     */
    private static void buildSector4Arena(ServerLevel sl, BlockPos center) {
        BlockState floor = Blocks.GRAY_CONCRETE.defaultBlockState();
        BlockState wall = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
        BlockState darkWall = Blocks.STONE_BRICKS.defaultBlockState();
        BlockState sandbag = Blocks.SMOOTH_SANDSTONE.defaultBlockState();
        BlockState crate = Blocks.BARREL.defaultBlockState();
        BlockState lightBlock = Blocks.LANTERN.defaultBlockState();

        // 1. Clear airspace & lay tactical asphalt/concrete ground (-15..15 X, -16..18 Z)
        for (int x = -15; x <= 15; x++) {
            for (int z = -16; z <= 18; z++) {
                sl.setBlock(center.offset(x, -1, z), ((x + z) & 3) == 0 ? Blocks.COBBLESTONE.defaultBlockState() : floor, 3);
                for (int y = 0; y <= 7; y++) {
                    sl.setBlock(center.offset(x, y, z), Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }

        // 2. Perimeter concrete walls (4 blocks tall)
        for (int x = -15; x <= 15; x++) {
            for (int y = 0; y < 4; y++) {
                sl.setBlock(center.offset(x, y, -16), darkWall, 3);
                sl.setBlock(center.offset(x, y, 18), darkWall, 3);
            }
        }
        for (int z = -16; z <= 18; z++) {
            for (int y = 0; y < 4; y++) {
                sl.setBlock(center.offset(-15, y, z), darkWall, 3);
                sl.setBlock(center.offset(15, y, z), darkWall, 3);
            }
        }

        // 3. Player starting low barricade (South entry, Z = +12)
        placeLowWall(sl, center, -4, 12, 4, 12, sandbag);
        placePillar(sl, center, -6, 12, 3, wall);
        placePillar(sl, center, 6, 12, 3, wall);

        // 4. Midfield Tactical Cover Pillars, L-Walls & Sandbag Barricades (perfect for AI peeking!)
        // Left flank concrete L-wall
        placeWall(sl, center, -10, 4, -6, 4, 3, wall);
        placeWall(sl, center, -10, 4, -10, 7, 3, wall);
        // Right flank concrete L-wall
        placeWall(sl, center, 6, 4, 10, 4, 3, wall);
        placeWall(sl, center, 10, 4, 10, 7, 3, wall);

        // Center low sandbag bunker & supply crates (Z = +4..+6)
        placeLowWall(sl, center, -2, 5, 2, 5, sandbag);
        sl.setBlock(center.offset(-2, 0, 4), crate, 3);
        sl.setBlock(center.offset(2, 0, 4), crate, 3);

        // Mid-North full cover walls with peek gaps (Z = -2)
        placeWall(sl, center, -12, -2, -9, -2, 3, darkWall);
        placeLowWall(sl, center, -5, -2, -2, -2, sandbag);
        placeWall(sl, center, -1, -2, 1, -2, 3, wall);
        placeLowWall(sl, center, 2, -2, 5, -2, sandbag);
        placeWall(sl, center, 9, -2, 12, -2, 3, darkWall);

        // Deep North tactical room dividers & crates (Z = -8)
        placeWall(sl, center, -9, -8, -5, -8, 3, wall);
        placeWall(sl, center, 5, -8, 9, -8, 3, wall);
        placeLowWall(sl, center, -2, -7, 2, -7, sandbag);
        sl.setBlock(center.offset(-6, 0, -6), crate, 3);
        sl.setBlock(center.offset(-6, 1, -6), crate, 3);
        sl.setBlock(center.offset(6, 0, -6), crate, 3);
        sl.setBlock(center.offset(6, 1, -6), crate, 3);

        // 5. Elevated RPG-7 Concrete Overwatch Deck (North end, Z = -15..-11, Y = +2 floor, +3 parapet)
        for (int x = -8; x <= 8; x++) {
            for (int z = -15; z <= -11; z++) {
                sl.setBlock(center.offset(x, 2, z), floor, 3);
            }
            // Waist-high parapet with peek slits!
            if (Math.abs(x) != 3 && Math.abs(x) != 6) {
                sl.setBlock(center.offset(x, 3, -11), sandbag, 3);
            }
        }
        // Support pillars & access stairs to deck
        placePillar(sl, center, -8, -11, 3, darkWall);
        placePillar(sl, center, 8, -11, 3, darkWall);
        for (int s = 0; s < 3; s++) {
            sl.setBlock(center.offset(-9, s, -12 + s), Blocks.COBBLESTONE.defaultBlockState(), 3);
            sl.setBlock(center.offset(9, s, -12 + s), Blocks.COBBLESTONE.defaultBlockState(), 3);
        }

        // Tactical illumination lanterns on corners so CQB visibility looks crisp even at night
        int[][] lights = {{-14, 3, -15}, {14, 3, -15}, {-14, 3, 0}, {14, 3, 0}, {-14, 3, 17}, {14, 3, 17}, {0, 4, -11}};
        for (int[] l : lights) {
            sl.setBlock(center.offset(l[0], l[1], l[2]), lightBlock, 3);
        }
    }

    private static void placeWall(ServerLevel sl, BlockPos c, int x1, int z1, int x2, int z2, int h, BlockState state) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) {
            for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) {
                for (int y = 0; y < h; y++) {
                    sl.setBlock(c.offset(x, y, z), state, 3);
                }
            }
        }
    }

    private static void placeLowWall(ServerLevel sl, BlockPos c, int x1, int z1, int x2, int z2, BlockState state) {
        placeWall(sl, c, x1, z1, x2, z2, 1, state);
    }

    private static void placePillar(ServerLevel sl, BlockPos c, int x, int z, int h, BlockState state) {
        placeWall(sl, c, x, z, x, z, h, state);
    }
}
