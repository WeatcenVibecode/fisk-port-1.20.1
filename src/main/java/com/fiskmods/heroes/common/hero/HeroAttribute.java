package com.fiskmods.heroes.common.hero;

import java.util.Locale;

public enum HeroAttribute {
    BASE_SPEED,
    BASE_SPEED_LEVELS,
    BOW_DRAWBACK,
    FALL_RESISTANCE,
    FISKTAG_ARMOR,
    FISKTAG_HEALTH,
    IMPACT_DAMAGE,
    JUMP_HEIGHT,
    KNOCKBACK,
    MAX_HEALTH,
    PUNCH_DAMAGE,
    SPRINT_SPEED,
    STEP_HEIGHT,
    WEAPON_DAMAGE;

    public static HeroAttribute fromName(String name) {
        if (name == null) {
            throw new IllegalArgumentException("Attribute name cannot be null");
        }
        return valueOf(name.trim().toUpperCase(Locale.ROOT));
    }
}
