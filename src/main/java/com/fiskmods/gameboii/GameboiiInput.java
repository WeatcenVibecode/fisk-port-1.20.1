package com.fiskmods.gameboii;

/**
 * Snapshot of directional and action button inputs for a single Gameboii tick.
 */
public record GameboiiInput(
        boolean up,
        boolean down,
        boolean left,
        boolean right,
        boolean jumpPressed,
        boolean actionPressed,
        boolean startPressed,
        boolean selectPressed
) {
    public static final GameboiiInput NONE = new GameboiiInput(false, false, false, false, false, false, false, false);

    public static GameboiiInput jump() {
        return new GameboiiInput(true, false, false, false, true, false, false, false);
    }

    public static GameboiiInput start() {
        return new GameboiiInput(false, false, false, false, false, false, true, false);
    }
}
