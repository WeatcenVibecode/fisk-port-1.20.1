package com.fiskmods.heroes.common.flight;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import javax.annotation.Nullable;

/**
 * Parsed {@code fiskheroes:controlled_flight} modifier properties (original {@code PowerProperty.SPEED, BOOST_SPEED, CAN_BOOST,
 * BARREL_ROLL / CAN_ROLL, DIVE_SPEED_RETENTION, COLLISION, KNOCKBACK}).
 */
public record FlightConfig(
        float speed,
        float boostSpeed,
        boolean canBoost,
        int rollDuration,
        float rollSpeed,
        float rollDrag,
        float diveSpeedRetention,
        boolean blocksStopFlying,
        boolean blocksTakeDamage,
        boolean entitiesStopFlying,
        boolean entitiesDealDamage,
        float knockback
) {
    /** Used when the hero has no enabled controlled_flight entry (original {@code PowerProperty.getOr(null, default)}). */
    public static final FlightConfig DEFAULTS = new FlightConfig(0.1f, 0.2f, true, 0, 0f, 0f, 0f,
            true, true, true, true, 0.75f);

    public static FlightConfig fromJson(@Nullable JsonObject json) {
        if (json == null) {
            return DEFAULTS;
        }
        float speed = number(json, "speed", 0.1f);
        float boostSpeed = number(json, "boostSpeed", 0.2f);
        boolean canBoost = bool(json, "canBoost", true);

        int rollDuration = 0;
        float rollSpeed = 0f;
        float rollDrag = 0f;
        JsonElement roll = json.get("barrelRoll");
        if (roll != null && roll.isJsonObject()) {
            JsonObject r = roll.getAsJsonObject();
            rollDuration = (int) number(r, "duration", 10f);
            rollSpeed = number(r, "speed", 0.15f);
            rollDrag = number(r, "drag", 0.06f);
        } else if (bool(json, "canRoll", false)) {
            rollDuration = 10;
            rollSpeed = 0.15f;
            rollDrag = 0.06f;
        }

        // Original SHHelper.doFlightCollision defaults to Collision.GLIDING (all true) when the property is absent,
        // and Collision.read starts from all-true for any key the JSON omits.
        boolean blocksStop = true;
        boolean blocksDamage = true;
        boolean entitiesStop = true;
        boolean entitiesDamage = true;
        JsonElement collision = json.get("collision");
        if (collision != null && collision.isJsonObject()) {
            JsonObject c = collision.getAsJsonObject();
            if (c.has("blocks") && c.get("blocks").isJsonObject()) {
                JsonObject b = c.getAsJsonObject("blocks");
                blocksStop = bool(b, "stopFlying", true);
                blocksDamage = bool(b, "takeDamage", true);
            }
            if (c.has("entities") && c.get("entities").isJsonObject()) {
                JsonObject e = c.getAsJsonObject("entities");
                entitiesStop = bool(e, "stopFlying", true);
                entitiesDamage = bool(e, "dealDamage", true);
            }
        }

        return new FlightConfig(speed, boostSpeed, canBoost, rollDuration, rollSpeed, rollDrag,
                number(json, "diveSpeedRetention", 0f),
                blocksStop, blocksDamage, entitiesStop, entitiesDamage,
                number(json, "knockback", 0.75f));
    }

    public boolean anyCollision() {
        return blocksStopFlying || blocksTakeDamage || entitiesStopFlying || entitiesDealDamage;
    }

    private static float number(JsonObject json, String key, float def) {
        JsonElement e = json.get(key);
        return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber() ? e.getAsFloat() : def;
    }

    private static boolean bool(JsonObject json, String key, boolean def) {
        JsonElement e = json.get(key);
        return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isBoolean() ? e.getAsBoolean() : def;
    }
}
