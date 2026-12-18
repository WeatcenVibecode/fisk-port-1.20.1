package com.fiskmods.fisktag;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Pure deterministic FiskTag match state machine (teams, scores, timer, control points, hits, win evaluation).
 */
public final class FiskTagMatch {
    public enum State {
        IDLE,
        ACTIVE,
        ENDED
    }

    public record HitResult(
            boolean accepted,
            boolean eliminated,
            boolean headshot,
            float damageDealt,
            int pointsAwarded,
            String reason
    ) {
        public static HitResult rejected(String reason) {
            return new HitResult(false, false, false, 0.0f, 0, reason);
        }
    }

    public record WinResult(
            @Nullable FiskTagTeam winningTeam,
            @Nullable UUID winningPlayer,
            boolean draw,
            int redScore,
            int blueScore
    ) {}

    private static final int RESPAWN_TICKS = 60; // 3 seconds at 20 TPS

    private final FiskTagArena arena;
    private final Map<UUID, FiskTagPlayerStats> players = new LinkedHashMap<>();
    private final Map<FiskTagTeam, Integer> teamScores = new EnumMap<>(FiskTagTeam.class);

    private State state = State.IDLE;
    private FiskTagGameMode mode = FiskTagGameMode.DEATHMATCH;
    private int roundLengthTicks = 300 * 20;
    private int remainingTicks = 0;
    private int elapsedTicks = 0;
    private String lastFeedMessage = "";
    @Nullable
    private WinResult lastResult;

    public FiskTagMatch(FiskTagArena arena) {
        this.arena = arena;
        resetScores();
    }

    private void resetScores() {
        teamScores.put(FiskTagTeam.RED, 0);
        teamScores.put(FiskTagTeam.BLUE, 0);
        teamScores.put(FiskTagTeam.NONE, 0);
    }

    public FiskTagArena getArena() { return arena; }
    public State getState() { return state; }
    public FiskTagGameMode getMode() { return mode; }
    public int getRemainingTicks() { return remainingTicks; }
    public int getElapsedTicks() { return elapsedTicks; }
    public String getLastFeedMessage() { return lastFeedMessage; }
    @Nullable public WinResult getLastResult() { return lastResult; }

    public int getTeamScore(FiskTagTeam team) {
        return teamScores.getOrDefault(team, 0);
    }

    @Nullable
    public FiskTagPlayerStats getPlayer(UUID id) {
        return players.get(id);
    }

    public Collection<FiskTagPlayerStats> getPlayers() {
        return Collections.unmodifiableCollection(players.values());
    }

    public List<FiskTagPlayerStats> getTeamPlayers(FiskTagTeam team) {
        List<FiskTagPlayerStats> out = new ArrayList<>();
        for (FiskTagPlayerStats s : players.values()) {
            if (s.getTeam() == team) {
                out.add(s);
            }
        }
        return out;
    }

    public FiskTagPlayerStats joinPlayer(UUID playerId, String playerName, @Nullable FiskTagTeam preferredTeam) {
        FiskTagTeam assigned = resolveTeamAssignment(preferredTeam);
        FiskTagPlayerStats existing = players.get(playerId);
        if (existing != null) {
            existing.setTeam(assigned);
            return existing;
        }
        FiskTagPlayerStats stats = new FiskTagPlayerStats(playerId, playerName, assigned);
        players.put(playerId, stats);
        return stats;
    }

    public boolean leavePlayer(UUID playerId) {
        return players.remove(playerId) != null;
    }

    private FiskTagTeam resolveTeamAssignment(@Nullable FiskTagTeam preferred) {
        if (!mode.isTeamBased()) {
            return FiskTagTeam.NONE;
        }
        if (preferred == FiskTagTeam.RED || preferred == FiskTagTeam.BLUE) {
            return preferred;
        }
        int red = getTeamPlayers(FiskTagTeam.RED).size();
        int blue = getTeamPlayers(FiskTagTeam.BLUE).size();
        return red <= blue ? FiskTagTeam.RED : FiskTagTeam.BLUE;
    }

    public boolean start(int durationSeconds, FiskTagGameMode gameMode) {
        if (state == State.ACTIVE) {
            return false;
        }
        this.mode = gameMode != null ? gameMode : FiskTagGameMode.DEATHMATCH;
        this.roundLengthTicks = Math.max(20, durationSeconds * 20);
        this.remainingTicks = this.roundLengthTicks;
        this.elapsedTicks = 0;
        this.lastResult = null;
        this.lastFeedMessage = "Match started (" + this.mode.getId() + ")";
        resetScores();
        arena.resetControlPoints();

        for (FiskTagPlayerStats stats : players.values()) {
            if (!mode.isTeamBased()) {
                stats.setTeam(FiskTagTeam.NONE);
            } else if (stats.getTeam() == FiskTagTeam.NONE) {
                stats.setTeam(resolveTeamAssignment(null));
            }
            stats.resetForNewMatch(FiskTagPlayerStats.DEFAULT_MAX_HEALTH);
        }
        this.state = State.ACTIVE;
        return true;
    }

    public WinResult stop() {
        WinResult res = evaluateWinner();
        this.lastResult = res;
        this.state = State.ENDED;
        return res;
    }

    public void resetToIdle() {
        this.state = State.IDLE;
        this.remainingTicks = 0;
        this.elapsedTicks = 0;
        this.lastFeedMessage = "";
        this.lastResult = null;
        resetScores();
        arena.resetControlPoints();
    }

    /**
     * Advances the match by 1 tick (20 TPS) without needing live world coordinates.
     * Returns newly respawned players.
     */
    public List<FiskTagPlayerStats> tick() {
        return tick(Collections.emptyMap());
    }

    /**
     * Advances the match by 1 tick with optional player positions for control point capture checks.
     */
    public List<FiskTagPlayerStats> tick(Map<UUID, double[]> playerPositions) {
        if (state != State.ACTIVE) {
            return List.of();
        }
        elapsedTicks++;
        remainingTicks = Math.max(0, remainingTicks - 1);

        List<FiskTagPlayerStats> respawned = new ArrayList<>();
        if (!mode.isSingleLifeElimination()) {
            for (FiskTagPlayerStats stats : players.values()) {
                if (stats.tickRespawn()) {
                    respawned.add(stats);
                }
            }
        }

        if (mode.usesControlPoints() && !arena.getControlPoints().isEmpty()) {
            int captureTicks = mode == FiskTagGameMode.KINGOFTHEHILL ? 100 : 200;
            for (FiskTagArena.ControlPoint cp : arena.getControlPoints().values()) {
                int redIn = 0;
                int blueIn = 0;
                for (FiskTagPlayerStats stats : players.values()) {
                    if (!stats.isAlive()) continue;
                    double[] pos = playerPositions.get(stats.getPlayerId());
                    if (pos != null && pos.length >= 3 && cp.isInside(pos[0], pos[1], pos[2])) {
                        if (stats.getTeam() == FiskTagTeam.RED) redIn++;
                        else if (stats.getTeam() == FiskTagTeam.BLUE) blueIn++;
                    }
                }
                FiskTagTeam capturedBy = cp.tickCapture(redIn, blueIn, captureTicks);
                if (capturedBy != null) {
                    addTeamScore(capturedBy, 25);
                    lastFeedMessage = capturedBy.getId().toUpperCase() + " captured " + cp.getId();
                    for (FiskTagPlayerStats stats : players.values()) {
                        if (stats.getTeam() == capturedBy && stats.isAlive()) {
                            double[] pos = playerPositions.get(stats.getPlayerId());
                            if (pos != null && pos.length >= 3 && cp.isInside(pos[0], pos[1], pos[2])) {
                                stats.addCapture();
                            }
                        }
                    }
                }
                if (cp.getOwner() != FiskTagTeam.NONE && elapsedTicks % 20 == 0) {
                    addTeamScore(cp.getOwner(), 1);
                }
            }
        }

        checkEndConditions();
        return respawned;
    }

    public HitResult recordHit(UUID attackerId, UUID victimId, boolean headshot, float damage) {
        if (state != State.ACTIVE) {
            return HitResult.rejected("Match is not active");
        }
        if (attackerId.equals(victimId)) {
            return HitResult.rejected("Self-hit ignored");
        }
        FiskTagPlayerStats attacker = players.get(attackerId);
        FiskTagPlayerStats victim = players.get(victimId);
        if (attacker == null || victim == null) {
            return HitResult.rejected("Player not in match");
        }
        if (!attacker.isAlive() || !victim.isAlive()) {
            return HitResult.rejected("Player is currently eliminated");
        }
        if (mode.isTeamBased() && attacker.getTeam() == victim.getTeam()) {
            return HitResult.rejected("Friendly fire disabled");
        }

        float effectiveDamage = Math.max(0.5f, damage);
        boolean eliminated = victim.applyDamage(effectiveDamage);
        int awarded = headshot ? 25 : 10;
        attacker.addPoints(awarded);

        if (eliminated) {
            int delay = mode.isSingleLifeElimination() ? 0 : RESPAWN_TICKS;
            victim.eliminate(delay);
            int killBonus = (headshot ? 50 : 0) + (attacker.getStreak() >= 2 ? 50 : 0);
            attacker.addKill(killBonus);
            awarded += 100 + killBonus;

            int teamGain = (mode == FiskTagGameMode.POINTS || mode == FiskTagGameMode.BOUNTYHUNT) ? 100 : 1;
            if (mode.isTeamBased()) {
                addTeamScore(attacker.getTeam(), teamGain);
            }
            lastFeedMessage = attacker.getPlayerName() + (headshot ? " [HEADSHOT] " : " tagged ") + victim.getPlayerName();
            checkEndConditions();
        } else {
            lastFeedMessage = attacker.getPlayerName() + " hit " + victim.getPlayerName();
        }

        return new HitResult(true, eliminated, headshot, effectiveDamage, awarded, lastFeedMessage);
    }

    private void addTeamScore(FiskTagTeam team, int delta) {
        teamScores.put(team, teamScores.getOrDefault(team, 0) + delta);
    }

    private void checkEndConditions() {
        if (state != State.ACTIVE) return;

        if (remainingTicks <= 0) {
            stop();
            return;
        }

        int limit = mode.getDefaultScoreLimit();
        if (limit > 0) {
            if (mode.isTeamBased()) {
                if (getTeamScore(FiskTagTeam.RED) >= limit || getTeamScore(FiskTagTeam.BLUE) >= limit) {
                    stop();
                    return;
                }
            } else {
                for (FiskTagPlayerStats p : players.values()) {
                    if (p.getKills() >= limit) {
                        stop();
                        return;
                    }
                }
            }
        }

        if (mode.isSingleLifeElimination() && mode.isTeamBased()) {
            boolean anyRedTotal = false;
            boolean anyBlueTotal = false;
            boolean anyRedAlive = false;
            boolean anyBlueAlive = false;
            for (FiskTagPlayerStats p : players.values()) {
                if (p.getTeam() == FiskTagTeam.RED) {
                    anyRedTotal = true;
                    if (p.isAlive()) anyRedAlive = true;
                } else if (p.getTeam() == FiskTagTeam.BLUE) {
                    anyBlueTotal = true;
                    if (p.isAlive()) anyBlueAlive = true;
                }
            }
            if (anyRedTotal && anyBlueTotal && (!anyRedAlive || !anyBlueAlive)) {
                if (anyRedAlive) addTeamScore(FiskTagTeam.RED, 1);
                if (anyBlueAlive) addTeamScore(FiskTagTeam.BLUE, 1);
                stop();
            }
        }
    }

    public WinResult evaluateWinner() {
        int red = getTeamScore(FiskTagTeam.RED);
        int blue = getTeamScore(FiskTagTeam.BLUE);

        if (!mode.isTeamBased()) {
            FiskTagPlayerStats top = players.values().stream()
                    .max(Comparator.comparingInt(FiskTagPlayerStats::getKills)
                            .thenComparingInt(FiskTagPlayerStats::getPoints))
                    .orElse(null);
            return new WinResult(FiskTagTeam.NONE, top != null ? top.getPlayerId() : null, top == null, red, blue);
        }

        if (red == blue) {
            return new WinResult(FiskTagTeam.NONE, null, true, red, blue);
        }
        FiskTagTeam winner = red > blue ? FiskTagTeam.RED : FiskTagTeam.BLUE;
        return new WinResult(winner, null, false, red, blue);
    }
}
