package com.bodycam.mod.coop;

import com.bodycam.mod.BodycamMod;
import com.bodycam.mod.entity.BallisticTesterEntity;
import com.bodycam.mod.entity.EnemyRole;
import com.bodycam.mod.entity.TacticalEnemyEntity;
import com.bodycam.mod.registry.ModEntities;
import com.bodycam.mod.item.AttachmentHelper;
import com.bodycam.mod.registry.ModItems;
import com.bodycam.mod.wounds.BodyZone;
import com.bodycam.mod.wounds.ServerWoundManager;
import com.bodycam.mod.wounds.WoundInstance;
import com.bodycam.mod.wounds.WoundType;
import com.bodycam.mod.network.ModNetwork;
import com.bodycam.mod.network.RagdollControlPacket;
import com.bodycam.mod.network.RagdollSpawnPacket;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraftforge.network.PacketDistributor;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

@Mod.EventBusSubscriber(modid = BodycamMod.MOD_ID)
public class CoopCommands {

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(
                Commands.literal("bodycam")
                        .then(Commands.literal("mission")
                                .then(Commands.literal("start")
                                        .executes(ctx -> {
                                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                                            MissionManager.startMission1(sp, true);
                                            return 1;
                                        })
                                        .then(Commands.literal("here")
                                                .executes(ctx -> {
                                                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                                                    MissionManager.startMission1(sp, false);
                                                    return 1;
                                                })))
                                .then(Commands.literal("stop")
                                        .executes(ctx -> {
                                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                                            MissionManager.stopMission(sp.serverLevel(), "Операция остановлена командиром группы.");
                                            return 1;
                                        })))
                        .then(Commands.literal("spawnenemy")
                                .executes(ctx -> {
                                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                                    return spawnEnemyCommand(sp, EnemyRole.ASSAULT);
                                })
                                .then(Commands.argument("role", StringArgumentType.word())
                                        .executes(ctx -> {
                                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                                            EnemyRole role = EnemyRole.byKey(StringArgumentType.getString(ctx, "role"));
                                            return spawnEnemyCommand(sp, role);
                                        })))
                        .then(Commands.literal("clearenemies")
                                .requires(src -> src.hasPermission(2))
                                .executes(ctx -> {
                                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                                    AABB area = sp.getBoundingBox().inflate(96.0);
                                    List<TacticalEnemyEntity> list = sp.serverLevel().getEntitiesOfClass(TacticalEnemyEntity.class, area);
                                    for (TacticalEnemyEntity e : list) {
                                        ServerWoundManager.clearAllWounds(e);
                                        e.discard();
                                    }
                                    ctx.getSource().sendSuccess(() -> Component.literal(
                                            "§e[BODYCAM] §fУдалено тактических врагов: " + list.size()), false);
                                    return list.size();
                                }))
                        .then(Commands.literal("spawntester")
                                .executes(ctx -> {
                                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                                    ServerLevel level = sp.serverLevel();
                                    BallisticTesterEntity tester = ModEntities.BALLISTIC_TESTER.get().create(level);
                                    if (tester != null) {
                                        Vec3 look = sp.getLookAngle();
                                        double tx = sp.getX() + look.x * 3.5;
                                        double tz = sp.getZ() + look.z * 3.5;
                                        double ty = sp.getY();
                                        float facePlayerYaw = sp.getYRot() + 180.0f;
                                        tester.moveTo(tx, ty, tz, facePlayerYaw, 0.0f);
                                        tester.setYBodyRot(facePlayerYaw);
                                        tester.setYHeadRot(facePlayerYaw);
                                        level.addFreshEntity(tester);
                                        ctx.getSource().sendSuccess(() -> Component.literal(
                                                "§a[BODYCAM] §fЗаспавнен прочный НПС-Тестировщик (1000 HP)! ПКМ — отчёт, Shift+ПКМ — сбросить ранения."), false);
                                    }
                                    return 1;
                                }))
                        .then(Commands.literal("dismember")
                                .executes(ctx -> {
                                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                                    AABB area = sp.getBoundingBox().inflate(20.0);
                                    List<BallisticTesterEntity> testers = sp.serverLevel().getEntitiesOfClass(BallisticTesterEntity.class, area);
                                    if (testers.isEmpty()) {
                                        ctx.getSource().sendSuccess(() -> Component.literal("§c[DISMEMBER] §7Рядом нет тестера. Введите /bodycam spawntester"), false);
                                        return 0;
                                    }
                                    BallisticTesterEntity t = testers.get(0);
                                    Vec3 dir = sp.getLookAngle().scale(1.25).add(0, 0.55, 0);
                                    ServerWoundManager.broadcastRagdoll(sp.serverLevel(), t, dir, BodyZone.CHEST, RagdollSpawnPacket.DETACH_ALL_LIMBS);
                                    ServerWoundManager.clearAllWounds(t);
                                    t.discard();
                                    ctx.getSource().sendSuccess(() -> Component.literal("§c[DISMEMBER] §fВзрывной отрыв всех 5 конечностей тестера! Тело и конечности останутся лежать."), false);
                                    return 1;
                                }))
                        .then(Commands.literal("clearbodies")
                                .executes(ctx -> {
                                    ModNetwork.CHANNEL.send(PacketDistributor.ALL.noArg(),
                                            new RagdollControlPacket(RagdollControlPacket.ACTION_CLEAR_ALL, 0));
                                    ctx.getSource().sendSuccess(() -> Component.literal("§e[BODYCAM] §fВсе лежащие тела и конечности очищены у всех игроков."), true);
                                    return 1;
                                }))
                        .then(Commands.literal("persistbodies")
                                .requires(src -> src.hasPermission(2))
                                .then(Commands.argument("enabled", BoolArgumentType.bool())
                                        .executes(ctx -> {
                                            boolean val = BoolArgumentType.getBool(ctx, "enabled");
                                            ModNetwork.CHANNEL.send(PacketDistributor.ALL.noArg(),
                                                    new RagdollControlPacket(RagdollControlPacket.ACTION_SET_PERSIST, val ? 1 : 0));
                                            ctx.getSource().sendSuccess(() -> Component.literal(
                                                    "§e[BODYCAM] §fТела остаются навсегда: " + (val ? "§aВКЛ" : "§cВЫКЛ (45с)")), true);
                                            return 1;
                                        })))
                        .then(Commands.literal("maxbodies")
                                .requires(src -> src.hasPermission(2))
                                .then(Commands.argument("count", IntegerArgumentType.integer(4, 200))
                                        .executes(ctx -> {
                                            int n = IntegerArgumentType.getInteger(ctx, "count");
                                            ModNetwork.CHANNEL.send(PacketDistributor.ALL.noArg(),
                                                    new RagdollControlPacket(RagdollControlPacket.ACTION_SET_MAX, n));
                                            ctx.getSource().sendSuccess(() -> Component.literal(
                                                    "§e[BODYCAM] §fЛимит лежащих тел установлен: §a" + n), true);
                                            return 1;
                                        })))
                        .then(Commands.literal("ragdoll")
                                .executes(ctx -> {
                                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                                    AABB area = sp.getBoundingBox().inflate(18.0);
                                    List<BallisticTesterEntity> testers = sp.serverLevel().getEntitiesOfClass(BallisticTesterEntity.class, area);
                                    if (testers.isEmpty()) {
                                        ctx.getSource().sendSuccess(() -> Component.literal("§c[RAGDOLL] §7Рядом нет НПС-Тестировщика. Сначала введите /bodycam spawntester"), false);
                                        return 0;
                                    }
                                    BallisticTesterEntity t = testers.get(0);
                                    Vec3 dir = sp.getLookAngle().scale(0.85).add(0, 0.25, 0);
                                    ServerWoundManager.broadcastRagdoll(sp.serverLevel(), t, dir, BodyZone.CHEST);
                                    ServerWoundManager.clearAllWounds(t);
                                    t.discard();
                                    ctx.getSource().sendSuccess(() -> Component.literal("§a[RAGDOLL] §fНПС-Тестировщик переведён в 3D-регдолл! Попробуйте пострелять в него на земле."), false);
                                    return 1;
                                }))
                        .then(Commands.literal("freeattachments")
                                .requires(src -> src.hasPermission(2))
                                .then(Commands.argument("enabled", BoolArgumentType.bool())
                                        .executes(ctx -> {
                                            boolean val = BoolArgumentType.getBool(ctx, "enabled");
                                            AttachmentHelper.setFreeAttachmentsMode(val);
                                            ctx.getSource().sendSuccess(() -> Component.literal(
                                                    "§e[BODYCAM] §fСвободная смена обвесов (без предметов в инвентаре): " + (val ? "§aВКЛ" : "§cВЫКЛ (Режим выживания)")), true);
                                            return 1;
                                        })))
                        .then(Commands.literal("cleartesters")
                                .requires(src -> src.hasPermission(2))
                                .executes(ctx -> {
                                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                                    AABB area = sp.getBoundingBox().inflate(64.0);
                                    List<BallisticTesterEntity> testers = sp.serverLevel().getEntitiesOfClass(BallisticTesterEntity.class, area);
                                    for (BallisticTesterEntity t : testers) {
                                        ServerWoundManager.clearAllWounds(t);
                                        t.discard();
                                    }
                                    ctx.getSource().sendSuccess(() -> Component.literal(
                                            "§e[BODYCAM] §fУдалено НПС-тестировщиков: " + testers.size()), false);
                                    return testers.size();
                                }))
                        .then(Commands.literal("testwound")
                                .executes(ctx -> {
                                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                                    BodyZone z = BodyZone.values()[sp.serverLevel().random.nextInt(BodyZone.values().length)];
                                    ServerWoundManager.inflictSpecificZoneWound(sp.serverLevel(), sp, z, "m870", 5.0);
                                    return 1;
                                })
                                .then(Commands.argument("zone", StringArgumentType.word())
                                        .executes(ctx -> {
                                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                                            BodyZone z = BodyZone.fromName(StringArgumentType.getString(ctx, "zone"));
                                            ServerWoundManager.inflictSpecificZoneWound(sp.serverLevel(), sp, z, "m870", 5.0);
                                            return 1;
                                        })))
                        .then(Commands.literal("heal")
                                .executes(ctx -> {
                                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                                    ServerWoundManager.clearAllWounds(sp);
                                    sp.setHealth(sp.getMaxHealth());
                                    ctx.getSource().sendSuccess(() -> Component.literal(
                                            "§a[BODYCAM] §fВсе ваши ранения вылечены!"), false);
                                    return 1;
                                }))
                        .then(Commands.literal("wounds")
                                .executes(ctx -> {
                                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                                    List<WoundInstance> list = ServerWoundManager.getWounds(sp);
                                    sp.sendSystemMessage(Component.literal(
                                            "§e[BODYCAM] §fВ моде доступно §a" + WoundType.values().length + " §fуникальных пулевых ранений. Ваши активные (" + list.size() + "):"));
                                    for (WoundInstance wi : list) {
                                        sp.sendSystemMessage(Component.literal(" §7• §e[" + wi.type().zone.labelRu + "] §f" + wi.type().displayNameRu));
                                    }
                                    return 1;
                                }))
                        .then(Commands.literal("friendlyfire")
                                .requires(src -> src.hasPermission(2))
                                .then(Commands.argument("enabled", BoolArgumentType.bool())
                                        .executes(ctx -> {
                                            boolean val = BoolArgumentType.getBool(ctx, "enabled");
                                            CoopSquadManager.setFriendlyFireEnabled(val);
                                            ctx.getSource().sendSuccess(() -> Component.literal(
                                                    "§e[BODYCAM] §fОгонь по своим: " + (val ? "§cВКЛЮЧЕН" : "§aВЫКЛЮЧЕН")), true);
                                            return 1;
                                        })))
                        .then(Commands.literal("downed")
                                .requires(src -> src.hasPermission(2))
                                .then(Commands.argument("enabled", BoolArgumentType.bool())
                                        .executes(ctx -> {
                                            boolean val = BoolArgumentType.getBool(ctx, "enabled");
                                            CoopSquadManager.setDownedSystemEnabled(val);
                                            ctx.getSource().sendSuccess(() -> Component.literal(
                                                    "§e[BODYCAM] §fСистема ранения/реанимации: " + (val ? "§aВКЛ" : "§cВЫКЛ")), true);
                                            return 1;
                                        })))
                        .then(Commands.literal("arsenal")
                                .requires(src -> src.hasPermission(2))
                                .executes(ctx -> {
                                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                                    giveFullArsenal(sp);
                                    return 1;
                                })
                                .then(Commands.literal("all")
                                        .executes(ctx -> {
                                            List<ServerPlayer> players = ctx.getSource().getServer().getPlayerList().getPlayers();
                                            for (ServerPlayer sp : players) {
                                                giveFullArsenal(sp);
                                            }
                                            ctx.getSource().sendSuccess(() -> Component.literal(
                                                    "§a[BODYCAM CO-OP] §fВесь арсенал выдан всем игрокам (" + players.size() + ")!"), true);
                                            return players.size();
                                        })))
                        .then(Commands.literal("revive")
                                .requires(src -> src.hasPermission(2))
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(ctx -> {
                                            ServerPlayer medic = ctx.getSource().getPlayerOrException();
                                            ServerPlayer target = EntityArgument.getPlayer(ctx, "target");
                                            CoopSquadManager.reviveOrHealTeammate(medic, target, 20.0f, true);
                                            return 1;
                                        })))
        );
    }


    private static int spawnEnemyCommand(ServerPlayer sp, EnemyRole role) {
        ServerLevel level = sp.serverLevel();
        TacticalEnemyEntity enemy = ModEntities.TACTICAL_ENEMY.get().create(level);
        if (enemy != null) {
            Vec3 look = sp.getLookAngle();
            double tx = sp.getX() + look.x * 6.0;
            double tz = sp.getZ() + look.z * 6.0;
            double ty = sp.getY();
            float facePlayerYaw = sp.getYRot() + 180.0f;
            enemy.moveTo(tx, ty, tz, facePlayerYaw, 0.0f);
            enemy.configureRole(role);
            level.addFreshEntity(enemy);
            sp.sendSystemMessage(Component.literal(
                    "§c[BODYCAM] §fЗаспавнен тактический враг: §e" + role.displayNameRu + " §7(assault | medic | shotgun | rpg)"));
            return 1;
        }
        return 0;
    }

    private static void giveFullArsenal(ServerPlayer sp) {
        sp.getInventory().add(new ItemStack(ModItems.AK_12.get()));
        sp.getInventory().add(new ItemStack(ModItems.M4A1.get()));
        sp.getInventory().add(new ItemStack(ModItems.SCAR_H.get()));
        sp.getInventory().add(new ItemStack(ModItems.GLOCK_19.get()));
        sp.getInventory().add(new ItemStack(ModItems.M1911.get()));
        sp.getInventory().add(new ItemStack(ModItems.DESERT_EAGLE.get()));
        sp.getInventory().add(new ItemStack(ModItems.REMINGTON_870.get()));
        sp.getInventory().add(new ItemStack(ModItems.BENELLI_M4.get()));
        sp.getInventory().add(new ItemStack(ModItems.SAIGA_12.get()));
        sp.getInventory().add(new ItemStack(ModItems.RPG_7.get()));
        sp.getInventory().add(new ItemStack(ModItems.TACTICAL_KNIFE.get()));
        sp.getInventory().add(new ItemStack(ModItems.FRAG_GRENADE.get(), 6));
        sp.getInventory().add(new ItemStack(ModItems.FLASHBANG_GRENADE.get(), 4));
        sp.getInventory().add(new ItemStack(ModItems.SMOKE_GRENADE.get(), 4));
        sp.getInventory().add(new ItemStack(ModItems.IFAK_BANDAGE.get(), 4));
        sp.getInventory().add(new ItemStack(ModItems.FIELD_MEDKIT.get(), 2));
        sp.getInventory().add(new ItemStack(ModItems.BALLISTIC_TESTER_SPAWN_EGG.get(), 2));
        sp.sendSystemMessage(Component.literal("§a[BODYCAM] §fВыдан весь арсенал (10 пушек, 2 аптечки + Яйцо НПС-Тестировщика)!"));
    }
}
