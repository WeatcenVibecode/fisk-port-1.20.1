package com.fiskmods.fisktag;

import javax.annotation.Nullable;
import java.util.Locale;

/**
 * Supported FiskTag mini-game modes matching {@code configurations/default.json}.
 */
public enum FiskTagGameMode {
    DEATHMATCH("deathmatch", true, false, false, 25),
    ELIMINATION("elimination", true, false, true, 0),
    TEAMSWAP("teamswap", true, false, false, 20),
    JOHNWICK("johnwick", true, false, true, 0),
    CONTROLLER("controller", true, true, false, 100),
    KINGOFTHEHILL("kingofthehill", true, true, false, 100),
    POINTS("points", true, false, false, 1500),
    RESURGENCE("resurgence", true, false, false, 25),
    SHUFFLE("shuffle", true, false, false, 25),
    LUCKOFTHEDRAW("luckofthedraw", true, false, false, 25),
    FREEFORALL("freeforall", false, false, false, 15),
    BOUNTYHUNT("bountyhunt", true, false, false, 1500);

    private final String id;
    private final boolean teamBased;
    private final boolean usesControlPoints;
    private final boolean singleLifeElimination;
    private final int defaultScoreLimit;

    FiskTagGameMode(String id, boolean teamBased, boolean usesControlPoints, boolean singleLifeElimination, int defaultScoreLimit) {
        this.id = id;
        this.teamBased = teamBased;
        this.usesControlPoints = usesControlPoints;
        this.singleLifeElimination = singleLifeElimination;
        this.defaultScoreLimit = defaultScoreLimit;
    }

    public String getId() {
        return id;
    }

    public boolean isTeamBased() {
        return teamBased;
    }

    public boolean usesControlPoints() {
        return usesControlPoints;
    }

    public boolean isSingleLifeElimination() {
        return singleLifeElimination;
    }

    public int getDefaultScoreLimit() {
        return defaultScoreLimit;
    }

    public String getTranslationKey() {
        return "fisktag.ingame.gamemode." + id;
    }

    @Nullable
    public static FiskTagGameMode fromId(@Nullable String raw) {
        if (raw == null || raw.isBlank()) return null;
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        for (FiskTagGameMode mode : values()) {
            if (mode.id.equals(normalized)) {
                return mode;
            }
        }
        return null;
    }
}
