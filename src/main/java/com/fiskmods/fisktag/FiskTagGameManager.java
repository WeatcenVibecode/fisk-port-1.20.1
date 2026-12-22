package com.fiskmods.fisktag;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.server.ServerLifecycleHooks;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Global server-side FiskTag session coordinator bridging {@link FiskTagMatch} with Forge server ticks and players.
 */
public final class FiskTagGameManager {
    private static final FiskTagArena ARENA = new FiskTagArena();
    private static final FiskTagMatch MATCH = new FiskTagMatch(ARENA);

    private FiskTagGameManager() {}

    public static FiskTagArena getArena() {
        return ARENA;
    }

    public static FiskTagMatch getMatch() {
        return MATCH;
    }

    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (MATCH.getState() != FiskTagMatch.State.ACTIVE) return;

        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;

        Map<UUID, double[]> positions = new HashMap<>();
        for (FiskTagPlayerStats stats : MATCH.getPlayers()) {
            ServerPlayer sp = server.getPlayerList().getPlayer(stats.getPlayerId());
            if (sp != null) {
                if (ARENA.isEnabled() && ARENA.getBounds() != null
                        && !ARENA.isInsideBounds(sp.getX(), sp.getY(), sp.getZ())) {
                    double[] clamped = ARENA.getBounds().clamp(sp.getX(), sp.getY(), sp.getZ());
                    sp.teleportTo(clamped[0], clamped[1], clamped[2]);
                }
                // The class suit worn gives its health and armour; without one the defaults stand
                float health = com.fiskmods.heroes.common.item.weapons.WeaponRaycastHelper.getHeroAttributeBonus(sp,
                        com.fiskmods.heroes.common.hero.HeroAttribute.FISKTAG_HEALTH);
                float armor = com.fiskmods.heroes.common.item.weapons.WeaponRaycastHelper.getHeroAttributeBonus(sp,
                        com.fiskmods.heroes.common.hero.HeroAttribute.FISKTAG_ARMOR);
                stats.updateClassStats(health > 0 ? (float) Math.ceil(health) : FiskTagPlayerStats.DEFAULT_MAX_HEALTH,
                        (float) Math.ceil(armor));
                positions.put(sp.getUUID(), new double[]{sp.getX(), sp.getY(), sp.getZ()});
            }
        }

        List<FiskTagPlayerStats> respawned = MATCH.tick(positions);
        for (FiskTagPlayerStats stats : respawned) {
            ServerPlayer sp = server.getPlayerList().getPlayer(stats.getPlayerId());
            if (sp != null) {
                teleportToTeamSpawn(sp, stats.getTeam());
                sp.displayClientMessage(Component.literal("[FiskTag] Respawned!"), true);
            }
        }

        if (MATCH.getState() == FiskTagMatch.State.ENDED) {
            broadcastMatchResult(server, MATCH.getLastResult());
        }

        if (MATCH.getElapsedTicks() % 5 == 0 || MATCH.getState() == FiskTagMatch.State.ENDED) {
            syncAllMatchPlayers(server);
        }
    }

    public static void teleportToTeamSpawn(ServerPlayer player, FiskTagTeam team) {
        FiskTagArena.SpawnPoint spawn = ARENA.getSpawnFor(team, 0);
        if (spawn != null) {
            player.teleportTo(player.serverLevel(), spawn.x(), spawn.y(), spawn.z(), spawn.yaw(), 0.0f);
        }
    }

    public static void syncAllMatchPlayers(MinecraftServer server) {
        for (FiskTagPlayerStats stats : MATCH.getPlayers()) {
            ServerPlayer sp = server.getPlayerList().getPlayer(stats.getPlayerId());
            if (sp != null) {
                FiskTagNetwork.sendToPlayer(sp, SyncFiskTagHudPacket.fromMatch(MATCH, stats));
            }
        }
    }

    public static void clearClientHud(ServerPlayer player) {
        FiskTagNetwork.sendToPlayer(player, SyncFiskTagHudPacket.inactive());
    }

    private static void broadcastMatchResult(MinecraftServer server, @Nullable FiskTagMatch.WinResult result) {
        if (result == null) return;
        Component msg;
        if (result.draw()) {
            msg = Component.translatable("fisktag.ingame.win.draw");
        } else if (result.winningTeam() != null && result.winningTeam() != FiskTagTeam.NONE) {
            msg = Component.translatable("fisktag.ingame.win", Component.translatable(result.winningTeam().getTranslationKey()));
        } else {
            msg = Component.literal("FiskTag match ended!");
        }
        for (FiskTagPlayerStats stats : MATCH.getPlayers()) {
            ServerPlayer sp = server.getPlayerList().getPlayer(stats.getPlayerId());
            if (sp != null) {
                sp.sendSystemMessage(Component.literal("[FiskTag] ").append(msg));
            }
        }
    }
}
