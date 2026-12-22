package com.fiskmods.heroes.common.projectile;

/** Utility belt gadgets that fly: launch speed and gravity of the original entity classes. */
public enum GadgetType {
    BATARANG("batarang", 3.5f, 0.03f),
    THROWING_STAR("throwing_star", 2.5f, 0.03f),
    GRENADE("grenade", 1.75f, 0.075f),
    FREEZE_GRENADE("freeze_grenade", 1.25f, 0.05f),
    SMOKE_PELLET("smoke_pellet", 1.25f, 0.025f);

    public final String id;
    public final float speed;
    public final float gravity;

    GadgetType(String id, float speed, float gravity) {
        this.id = id;
        this.speed = speed;
        this.gravity = gravity;
    }

    /** A blade sticks where it lands; the others burst or bounce. */
    public boolean isBlade() {
        return this == BATARANG || this == THROWING_STAR;
    }

    public static GadgetType byId(String path) {
        for (GadgetType type : values()) {
            if (type.id.equals(path)) {
                return type;
            }
        }
        return null;
    }
}
