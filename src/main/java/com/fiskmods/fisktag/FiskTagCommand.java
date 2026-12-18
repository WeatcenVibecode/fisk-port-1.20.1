package com.fiskmods.fisktag;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.Arrays;
import java.util.stream.Stream;

/**
 * Brigadier server command {@code /fisktag} for configuring arenas, teams, weapons, and matches.
 */
public final class FiskTagCommand {
    private static final SuggestionProvider<CommandSourceStack> TEAM_SUGGESTIONS = (ctx, builder) ->
            SharedSuggestionProvider.suggest(Stream.of("red", "blue"), builder);

    private static final SuggestionProvider<CommandSourceStack> MODE_SUGGESTIONS = (ctx, builder) ->
            SharedSuggestionProvider.suggest(Arrays.stream(FiskTagGameMode.values()).map(FiskTagGameMode::getId), builder);

    private static final SuggestionProvider<CommandSourceStack> WEAPON_SUGGESTIONS = (ctx, builder) ->
            SharedSuggestionProvider.suggest(FiskTagConfigRegistry.getAllWeapons().stream().map(FiskTagWeaponDef::id), builder);

    private FiskTagCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        if (dispatcher.getRoot().getChild("fisktag") != null) {
            return;
        }

        dispatcher.register(Commands.literal("fisktag")
                .then(Commands.literal("setup")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.literal("status")
                                .executes(ctx -> {
                                    boolean enabled = FiskTagGameManager.getArena().isEnabled();
                                    ctx.getSource().sendSuccess(() -> Component.literal("[FiskTag] Arena is " + (enabled ? "enabled" : "disabled")), false);
                                    return 1;
                                })
                                .then(Commands.literal("enable").executes(ctx -> {
                                    FiskTagGameManager.getArena().setEnabled(true);
                                    ctx.getSource().sendSuccess(() -> Component.translatable("commands.fisktag.setup.status.success.enable"), true);
                                    return 1;
                                }))
                                .then(Commands.literal("disable").executes(ctx -> {
                                    FiskTagGameManager.getArena().setEnabled(false);
                                    ctx.getSource().sendSuccess(() -> Component.translatable("commands.fisktag.setup.status.success.disable"), true);
                                    return 1;
                                })))
                        .then(Commands.literal("bounds")
                                .then(Commands.argument("x1", DoubleArgumentType.doubleArg())
                                        .then(Commands.argument("y1", DoubleArgumentType.doubleArg())
                                                .then(Commands.argument("z1", DoubleArgumentType.doubleArg())
                                                        .then(Commands.argument("x2", DoubleArgumentType.doubleArg())
                                                                .then(Commands.argument("y2", DoubleArgumentType.doubleArg())
                                                                        .then(Commands.argument("z2", DoubleArgumentType.doubleArg())
                                                                                .executes(ctx -> {
                                                                                    FiskTagArena.ArenaBounds bounds = FiskTagArena.ArenaBounds.fromCorners(
                                                                                            DoubleArgumentType.getDouble(ctx, "x1"),
                                                                                            DoubleArgumentType.getDouble(ctx, "y1"),
                                                                                            DoubleArgumentType.getDouble(ctx, "z1"),
                                                                                            DoubleArgumentType.getDouble(ctx, "x2"),
                                                                                            DoubleArgumentType.getDouble(ctx, "y2"),
                                                                                            DoubleArgumentType.getDouble(ctx, "z2"));
                                                                                    FiskTagGameManager.getArena().setBounds(bounds);
                                                                                    ctx.getSource().sendSuccess(() -> Component.literal("[FiskTag] Arena bounds updated."), true);
                                                                                    return 1;
                                                                                }))))))))
                        .then(Commands.literal("spawn")
                                .then(Commands.argument("team", StringArgumentType.word())
                                        .suggests(TEAM_SUGGESTIONS)
                                        .executes(ctx -> setSpawnAtCaller(ctx.getSource(), StringArgumentType.getString(ctx, "team")))))
                        .then(Commands.literal("point")
                                .then(Commands.argument("name", StringArgumentType.word())
                                        .executes(ctx -> addControlPointAtCaller(ctx.getSource(), StringArgumentType.getString(ctx, "name"))))))
                .then(Commands.literal("join")
                        .executes(ctx -> joinSelf(ctx.getSource(), null))
                        .then(Commands.argument("team", StringArgumentType.word())
                                .suggests(TEAM_SUGGESTIONS)
                                .executes(ctx -> joinSelf(ctx.getSource(), StringArgumentType.getString(ctx, "team"))))
                        .then(Commands.argument("player", EntityArgument.player())
                                .requires(src -> src.hasPermission(2))
                                .executes(ctx -> joinPlayer(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"), null))
                                .then(Commands.argument("team", StringArgumentType.word())
                                        .suggests(TEAM_SUGGESTIONS)
                                        .executes(ctx -> joinPlayer(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"), StringArgumentType.getString(ctx, "team"))))))
                .then(Commands.literal("leave")
                        .executes(ctx -> leaveSelf(ctx.getSource())))
                .then(Commands.literal("start")
                        .requires(src -> src.hasPermission(2))
                        .executes(ctx -> startMatch(ctx.getSource(), 300, "deathmatch"))
                        .then(Commands.argument("seconds", IntegerArgumentType.integer(10, 3600))
                                .executes(ctx -> startMatch(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "seconds"), "deathmatch"))
                                .then(Commands.argument("gamemode", StringArgumentType.word())
                                        .suggests(MODE_SUGGESTIONS)
                                        .executes(ctx -> startMatch(ctx.getSource(),
                                                IntegerArgumentType.getInteger(ctx, "seconds"),
                                                StringArgumentType.getString(ctx, "gamemode"))))))
                .then(Commands.literal("stop")
                        .requires(src -> src.hasPermission(2))
                        .executes(ctx -> stopMatch(ctx.getSource())))
                .then(Commands.literal("weapon")
                        .then(Commands.argument("weaponId", StringArgumentType.word())
                                .suggests(WEAPON_SUGGESTIONS)
                                .executes(ctx -> giveWeapon(ctx.getSource(), StringArgumentType.getString(ctx, "weaponId")))))
                .then(Commands.literal("score")
                        .executes(ctx -> showScore(ctx.getSource())))
                .then(Commands.literal("status")
                        .executes(ctx -> showScore(ctx.getSource())))
        );
    }

    private static int setSpawnAtCaller(CommandSourceStack source, String teamRaw) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.literal("Only players can set spawn at current location."));
            return 0;
        }
        FiskTagTeam team = FiskTagTeam.fromId(teamRaw);
        if (team == null || team == FiskTagTeam.NONE) {
            source.sendFailure(Component.translatable("commands.fisktag.join.failure.unknownTeam", teamRaw));
            return 0;
        }
        FiskTagGameManager.getArena().setSingleSpawn(team, player.getX(), player.getY(), player.getZ(), player.getYRot());
        source.sendSuccess(() -> Component.literal(String.format("[FiskTag] Set %s spawn to (%.1f, %.1f, %.1f)",
                team.getId(), player.getX(), player.getY(), player.getZ())), true);
        return 1;
    }

    private static int addControlPointAtCaller(CommandSourceStack source, String name) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.literal("Only players can place control points."));
            return 0;
        }
        FiskTagGameManager.getArena().addControlPoint(name, player.getX(), player.getY(), player.getZ(), 4.5);
        source.sendSuccess(() -> Component.literal("[FiskTag] Added control point '" + name + "'."), true);
        return 1;
    }

    private static int joinSelf(CommandSourceStack source, String teamRaw) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.literal("Only players can join FiskTag."));
            return 0;
        }
        return joinPlayer(source, player, teamRaw);
    }

    private static int joinPlayer(CommandSourceStack source, ServerPlayer player, String teamRaw) {
        FiskTagTeam preferred = teamRaw != null ? FiskTagTeam.fromId(teamRaw) : null;
        if (teamRaw != null && preferred == null) {
            source.sendFailure(Component.translatable("commands.fisktag.join.failure.unknownTeam", teamRaw));
            return 0;
        }
        FiskTagMatch match = FiskTagGameManager.getMatch();
        FiskTagPlayerStats stats = match.joinPlayer(player.getUUID(), player.getScoreboardName(), preferred);
        if (match.getState() == FiskTagMatch.State.ACTIVE) {
            FiskTagGameManager.teleportToTeamSpawn(player, stats.getTeam());
            FiskTagGameManager.syncAllMatchPlayers(player.server);
        }
        source.sendSuccess(() -> Component.literal("[FiskTag] Added " + player.getScoreboardName()
                + " to team " + stats.getTeam().getId()), true);
        return 1;
    }

    private static int leaveSelf(CommandSourceStack source) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            return 0;
        }
        boolean removed = FiskTagGameManager.getMatch().leavePlayer(player.getUUID());
        FiskTagGameManager.clearClientHud(player);
        source.sendSuccess(() -> Component.literal(removed ? "[FiskTag] Left match." : "[FiskTag] Not in match."), false);
        return removed ? 1 : 0;
    }

    private static int startMatch(CommandSourceStack source, int seconds, String modeRaw) {
        FiskTagGameMode mode = FiskTagGameMode.fromId(modeRaw);
        if (mode == null) {
            source.sendFailure(Component.translatable("commands.fisktag.start.failure.unknownGameType", modeRaw));
            return 0;
        }
        FiskTagMatch match = FiskTagGameManager.getMatch();
        if (!match.start(seconds, mode)) {
            source.sendFailure(Component.translatable("commands.fisktag.start.failure.alreadyStarted"));
            return 0;
        }
        for (FiskTagPlayerStats stats : match.getPlayers()) {
            ServerPlayer sp = source.getServer().getPlayerList().getPlayer(stats.getPlayerId());
            if (sp != null) {
                FiskTagGameManager.teleportToTeamSpawn(sp, stats.getTeam());
            }
        }
        FiskTagGameManager.syncAllMatchPlayers(source.getServer());
        source.sendSuccess(() -> Component.literal("[FiskTag] Started " + mode.getId() + " for " + seconds + "s."), true);
        return 1;
    }

    private static int stopMatch(CommandSourceStack source) {
        FiskTagMatch match = FiskTagGameManager.getMatch();
        if (match.getState() != FiskTagMatch.State.ACTIVE) {
            source.sendFailure(Component.translatable("commands.fisktag.stop.failure"));
            return 0;
        }
        FiskTagMatch.WinResult res = match.stop();
        FiskTagGameManager.syncAllMatchPlayers(source.getServer());
        source.sendSuccess(() -> Component.literal(String.format("[FiskTag] Match stopped. Red: %d | Blue: %d",
                res.redScore(), res.blueScore())), true);
        return 1;
    }

    private static int giveWeapon(CommandSourceStack source, String weaponId) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.literal("Only players can receive FiskTag weapons."));
            return 0;
        }
        if (FiskTagConfigRegistry.getWeapon(weaponId) == null) {
            source.sendFailure(Component.literal("Unknown FiskTag weapon: " + weaponId));
            return 0;
        }
        ItemStack stack = new ItemStack(FiskTagItems.getWeaponItem(weaponId));
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
        source.sendSuccess(() -> Component.literal("[FiskTag] Equipped weapon: " + weaponId), false);
        return 1;
    }

    private static int showScore(CommandSourceStack source) {
        FiskTagMatch match = FiskTagGameManager.getMatch();
        source.sendSuccess(() -> Component.literal(String.format(
                "[FiskTag] State=%s Mode=%s Red=%d Blue=%d Players=%d TimeLeft=%ds",
                match.getState(), match.getMode().getId(),
                match.getTeamScore(FiskTagTeam.RED), match.getTeamScore(FiskTagTeam.BLUE),
                match.getPlayers().size(), match.getRemainingTicks() / 20)), false);
        return 1;
    }
}
