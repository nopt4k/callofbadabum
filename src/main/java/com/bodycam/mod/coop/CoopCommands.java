package com.bodycam.mod.coop;

import com.bodycam.mod.BodycamMod;
import com.bodycam.mod.registry.ModItems;
import com.mojang.brigadier.arguments.BoolArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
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
        sp.getInventory().add(new ItemStack(ModItems.IFAK_BANDAGE.get(), 4));
        sp.getInventory().add(new ItemStack(ModItems.FIELD_MEDKIT.get(), 2));
        sp.sendSystemMessage(Component.literal("§a[BODYCAM] §fВыдан полный арсенал (10 видов оружия + аптечки). Выбирайте любое снаряжение!"));
    }
}
