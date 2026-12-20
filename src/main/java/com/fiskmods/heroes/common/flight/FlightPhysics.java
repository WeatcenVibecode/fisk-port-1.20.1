package com.fiskmods.heroes.common.flight;

/**
 * Pure-math port of the controlled-flight movement from the original 1.7.10 mod
 * ({@code ModifierControlledFlight.handleHovering / handleBoost} and {@code SHHelper.doFlightCollision}).
 * Everything here works on plain doubles so it can be unit-tested without a running game; the entity glue lives in
 * {@link ControlledFlight}.
 */
public final class FlightPhysics {
    private FlightPhysics() {}

    /** Result of the hover pre-move step: new vertical velocity, the (pitch-reduced) forward input and the acceleration factor. */
    public record Hover(double motionY, float forward, float friction) {}

    /** Original {@code handleHovering}, everything before {@code moveFlying}. */
    public static Hover hoverPreMove(double motionY, float xRot, float forward, double baseSpeed, double boostSpeed,
                                     boolean sprinting, boolean canBoost, boolean inFluid, float scale, float gravity,
                                     int tickCount) {
        float f = (float) baseSpeed;
        if (sprinting && !canBoost) {
            f = (float) boostSpeed;
        }
        if (inFluid) {
            f *= 0.7f;
        }
        f = (float) (f * Math.pow(scale, 0.25));

        if (forward != 0.0f) {
            float pitch = (float) Math.sin(-(float) Math.toRadians(xRot));
            motionY += Math.abs(pitch) * pitch * forward * f + 0.08 * Math.min(gravity, 1.0f);
            motionY *= 0.95;
            forward *= 1.0f - Math.abs(pitch * pitch);
        } else {
            float f1 = Math.max(scale, 1.0f);
            if (motionY < -0.11f * f1) {
                motionY += 0.15f * f1;
            } else if (motionY > 0.001f * f1) {
                motionY -= 0.001f * f1;
            } else {
                float s = scale;
                if (s < 1.0f) {
                    s = (1.0f - s) / 2.0f;
                }
                motionY = (float) Math.sin(tickCount / 10.0f) * 0.025f * s;
            }
        }
        return new Hover(motionY, forward, f);
    }

    /** Original {@code handleHovering}, everything after {@code moveEntity}. Mutates {@code m} = {x, y, z}. */
    public static void hoverPostMove(double[] m, float gravity) {
        m[1] -= 0.08 * gravity;
        m[0] *= 0.91;
        m[2] *= 0.91;
        m[1] *= 0.98;
    }

    /**
     * Original {@code handleBoost}, everything before {@code moveEntity}. Mutates {@code m} and returns {@code vel}, the horizontal
     * speed after thrust and redirection (handed to the collision step afterwards).
     */
    public static double boostPreMove(double[] m, double lookX, double lookY, double lookZ, float xRot, double boostSpeed,
                                      boolean inFluid, float scale, float rollTimer, float rollSpeed, float rollDrag) {
        double speed = boostSpeed * Math.pow(scale, 0.25);
        double drag = inFluid ? 0.9 : 0.96;

        m[0] = m[0] * drag + lookX * speed;
        m[1] = m[1] * drag + lookY * speed;
        m[2] = m[2] * drag + lookZ * speed;
        double vel = Math.sqrt(m[0] * m[0] + m[2] * m[2]);
        float pitch = xRot * 0.01745329F;
        float cosPitch = (float) Math.cos(pitch);
        float sinPitch = (float) Math.sin(pitch);
        if (cosPitch > 0.0f) {
            m[0] += (lookX / cosPitch * vel - m[0]) * 0.1;
            m[2] += (lookZ / cosPitch * vel - m[2]) * 0.1;
        }
        if (sinPitch > 0.0f) {
            m[1] += (lookY / sinPitch * Math.abs(m[1]) - m[1]) * 0.1;
        }

        if (rollTimer != 0.0f) {
            float t = (float) Math.sin(rollTimer * (float) Math.PI);
            float f6 = 1.0f - rollDrag * Math.abs(t);
            m[0] *= f6;
            m[1] *= f6;
            m[2] *= f6;
            float amt = rollSpeed * t * (float) vel;
            float yaw = (float) (Math.atan2(m[2], m[0]) * 180.0 / Math.PI) - 90.0f;
            m[0] += amt * (float) Math.cos(yaw * (float) Math.PI / 180.0f);
            m[2] += amt * (float) Math.sin(yaw * (float) Math.PI / 180.0f);
        }
        return vel;
    }

    /** Original {@code handleBoost}, everything after {@code moveEntity} (before the collision step). */
    public static void boostPostMove(double[] m, double gravityAcceleration) {
        m[1] += gravityAcceleration;
        m[0] *= 0.99;
        m[1] *= 0.98;
        m[2] *= 0.99;
    }

    /** {@code ASMHooks.getEntityAcceleration(0, entity)}: {@code 0.08 - 0.08 * gravityFactor}. */
    public static double gravityAcceleration(float gravity) {
        return 0.08 - 0.08 * gravity;
    }

    /** Original: the fall distance is cleared while boosting unless the entity is diving steeply. */
    public static boolean boostResetsFallDistance(double motionY, double boostSpeed, float scale) {
        return motionY > -5.0 * boostSpeed * Math.pow(scale, 0.25);
    }

    /** Dive thrust multiplier applied to the horizontal motion every tick of {@code FLIGHT_DIVING}. */
    public static double diveFactor(float diveSpeedRetention) {
        return 1.0 + 0.0989f * diveSpeedRetention;
    }

    /** Original {@code ModifierControlledFlight.onUpdate} barrel-roll decay: move the timer 1/duration towards zero. */
    public static float rollDecay(float timer, int duration) {
        if (duration == 0) {
            return 0.0f;
        }
        float step = 1.0f / duration;
        if (timer > 0.0f) {
            return timer < step ? 0.0f : timer - step;
        }
        if (timer < 0.0f) {
            return -timer < step ? 0.0f : timer + step;
        }
        return timer;
    }

    /** {@code doFlightCollision}: damage for flying into a wall, given the speed before and after the move. {@code <= 0} means none. */
    public static float wallDamage(double velBefore, double velAfter) {
        return (float) ((velBefore - velAfter) * 10.0 - 3.0);
    }

    /** {@code doFlightCollision}: damage dealt to entities hit while flying at {@code speed}. {@code <= 0} means none. */
    public static float entityDamage(double speed) {
        return (float) speed * 5.0f - 2.0f;
    }
}
