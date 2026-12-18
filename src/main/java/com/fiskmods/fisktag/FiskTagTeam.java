package com.fiskmods.fisktag;

import javax.annotation.Nullable;
import java.util.Locale;

/**
 * Teams in FiskTag laser-tag matches.
 */
public enum FiskTagTeam {
    RED("red", "fisktag.team.red", 0xFFFF5555, 0xFFFF1100, 0xFFFFAA15),
    BLUE("blue", "fisktag.team.blue", 0xFF5555FF, 0xFF0011FF, 0xFF65DAF2),
    NONE("none", "fisktag.team.none", 0xFFAAAAAA, 0xFF00FFAA, 0xFFFFFFFF);

    private final String id;
    private final String translationKey;
    private final int uiColor;
    private final int gameColor;
    private final int ammoColor;

    FiskTagTeam(String id, String translationKey, int uiColor, int gameColor, int ammoColor) {
        this.id = id;
        this.translationKey = translationKey;
        this.uiColor = uiColor;
        this.gameColor = gameColor;
        this.ammoColor = ammoColor;
    }

    public String getId() {
        return id;
    }

    public String getTranslationKey() {
        return translationKey;
    }

    public int getUiColor() {
        return uiColor;
    }

    public int getGameColor() {
        return gameColor;
    }

    public int getAmmoColor() {
        return ammoColor;
    }

    @Nullable
    public static FiskTagTeam fromId(@Nullable String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return switch (raw.trim().toLowerCase(Locale.ROOT)) {
            case "red" -> RED;
            case "blue" -> BLUE;
            case "none", "spectator" -> NONE;
            default -> null;
        };
    }
}
