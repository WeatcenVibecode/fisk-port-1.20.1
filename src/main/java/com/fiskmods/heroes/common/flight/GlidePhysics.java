package com.fiskmods.heroes.common.flight;

import com.google.gson.JsonObject;

import javax.annotation.Nullable;

/** The motion formulas of the original {@code ModifierGliding.moveEntityWithHeading}, free of entity state. */
public final class GlidePhysics {
    /** Original {@code PowerProperty.GLIDING}, {@code IS_POWERED}, {@code CAN_JUMP_ACTIVATE} and {@code BOOST_SPEED}. */
    public record Config(float speed, float lift, float gravity, float stall, boolean powered, boolean controlled,
                         boolean jumpActivate, float boostSpeed) {
        public static Config fromJson(@Nullable JsonObject json) {
            JsonObject glide = json != null && json.get("gliding") != null && json.get("gliding").isJsonObject()
                    ? json.getAsJsonObject("gliding") : new JsonObject();
            return new Config(number(glide, "speed", 1.0f), number(glide, "lift", 1.0f), number(glide, "gravity", 1.0f),
                    number(glide, "stall", 0.0f), bool(json, "isPowered", false), bool(json, "isControlled", false),
                    bool(json, "canJumpActivate", true), number(json, "boostSpeed", 0.2f));
        }

        private static float number(@Nullable JsonObject o, String key, float def) {
            return o != null && o.has(key) ? o.get(key).getAsFloat() : def;
        }

        private static boolean bool(@Nullable JsonObject o, String key, boolean def) {
            return o != null && o.has(key) ? o.get(key).getAsBoolean() : def;
        }
    }

    /**
     * @param speed   horizontal speed the collision check compares against
     * @param gravity effective gravity factor after stalling; the fall distance stays zero while falling slower than
     *                half of it
     */
    public record Step(double speed, boolean resetFall) {}

    private GlidePhysics() {}

    /** Updates {@code m} (motion x, y, z) in place for one tick, before the entity is moved. */
    public static Step step(double[] m, double lookX, double lookY, double lookZ, float pitchDegrees, boolean boosting,
                            Config cfg) {
        double prevMotionY = m[1];
        float speed = cfg.speed();
        float lift = cfg.lift();
        float gravity = cfg.gravity();
        float stall = cfg.stall();
        float pitch = pitchDegrees * 0.01745329f;
        float cosPitch = (float) Math.cos(pitch);

        if (cfg.powered() && boosting) {
            double drag = 0.98;
            double thrust = cfg.boostSpeed();
            if (pitch < 0.0f) {
                thrust += (1.0f - cosPitch) * 0.1;
            }
            m[0] = m[0] * drag + lookX * thrust;
            m[1] = m[1] * drag + lookY * thrust;
            m[2] = m[2] * drag + lookZ * thrust;
        }

        double vel = Math.sqrt(m[0] * m[0] + m[2] * m[2]);
        if (stall > 0.0f) {
            double v0 = Math.min(vel / 2.0, 1.0);
            lift = (float) (lift * (1.0 - (1.0 - v0) * stall));
            gravity = (float) (gravity * (stall * (1.0 - v0) + 1.0));
        }
        boolean resetFall = prevMotionY > -0.5 * gravity;

        m[1] -= 0.08 - cosPitch * cosPitch * (0.08 - 0.02 * gravity);
        if (cosPitch > 0.0f) {
            if (m[1] < 0.0) {
                double d = m[1] * -0.1 * cosPitch;
                m[1] += d * cosPitch;
                m[0] += lookX * d;
                m[2] += lookZ * d;
            }
            if (pitch < 0.0f) {
                double d = vel * (float) Math.sin(pitch) * 0.04 * lift;
                m[1] -= d * 3.2;
                m[0] += lookX * d / cosPitch * speed;
                m[2] += lookZ * d / cosPitch * speed;
            }
            m[0] += (lookX / cosPitch * vel - m[0]) * 0.1 * speed;
            m[2] += (lookZ / cosPitch * vel - m[2]) * 0.1 * speed;
        }
        m[0] *= 0.99;
        m[1] *= 0.98;
        m[2] *= 0.99;
        return new Step(vel, resetFall);
    }
}
