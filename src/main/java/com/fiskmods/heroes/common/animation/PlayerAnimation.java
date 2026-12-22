package com.fiskmods.heroes.common.animation;

/** The one-off and looping body animations of 1.7.10's {@code Animation} enum, keyed by the renderer's event name. */
public enum PlayerAnimation {
    SWING_DEFAULT("WEBSWING_DEFAULT", true),
    SWING_RIGHT("WEBSWING_RIGHT", true),
    SWING_LEFT("WEBSWING_LEFT", true),
    WEB_ZIP("WEBSWING_ZIP", false),
    SWING_LEAP("WEBSWING_LEAP", false),
    SWING_DIVE("WEBSWING_DIVE", true),
    SWING_TRICK("WEBSWING_TRICK_DEFAULT", false),
    SWING_TRICK_RIGHT("WEBSWING_TRICK_RIGHT", false),
    SWING_TRICK_LEFT("WEBSWING_TRICK_LEFT", false),
    SWING_SHOOT_RIGHT("WEBSWING_SHOOT_RIGHT", false),
    SWING_SHOOT_LEFT("WEBSWING_SHOOT_LEFT", false),
    WEB_SHOOT_RIGHT("WEBSHOOTER_SHOOT_RIGHT", false),
    WEB_SHOOT_LEFT("WEBSHOOTER_SHOOT_LEFT", false),
    WALL_CRAWL("WALL_CRAWL", true),
    CEILING_CRAWL("CEILING_CRAWL", true),
    FLIGHT_DIVE("FLIGHT_DIVE", true),
    FLIGHT_DIVE_ROLL("FLIGHT_DIVE_ROLL", false);

    public final String key;
    /** Holds its pose after reaching full strength, and fades out instead of vanishing when stopped. */
    public final boolean persist;

    PlayerAnimation(String key, boolean persist) {
        this.key = key;
        this.persist = persist;
    }

    public boolean isSwing() {
        return this == SWING_DEFAULT || this == SWING_RIGHT || this == SWING_LEFT;
    }
}
