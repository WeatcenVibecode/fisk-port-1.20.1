package com.fiskmods.heroes.common.projectile;

import net.minecraft.world.phys.Vec3;

/**
 * Pure deterministic physics and math helpers for superhero projectiles
 * (trick arrows, energy blasts, grappling hooks, and boomerang shields).
 */
public final class ProjectilePhysics {
    private ProjectilePhysics() {}

    /**
     * Returns yaw offsets in degrees for a 3-arrow fan volley.
     */
    public static float[] computeTripleYawOffsets(float spreadDegrees) {
        return new float[]{-spreadDegrees, 0.0f, spreadDegrees};
    }

    /**
     * Computes a grapple pull vector from shooter position toward anchor position.
     */
    public static Vec3 computeTrickArrowGrapplePull(Vec3 shooterPos, Vec3 anchorPos, double strength) {
        Vec3 delta = anchorPos.subtract(shooterPos);
        double dist = delta.length();
        if (dist < 1e-4) {
            return Vec3.ZERO;
        }
        Vec3 dir = delta.scale(1.0 / dist);
        double scaled = Math.min(strength, Math.max(0.45, dist * 0.14));
        return dir.scale(scaled).add(0.0, 0.18, 0.0);
    }

    /**
     * Computes splash damage with linear radial falloff, clamped to [0, baseDamage].
     */
    public static float computeAoeDamage(float baseDamage, double distance, float radius) {
        if (radius <= 0.0f || distance >= radius || baseDamage <= 0.0f) {
            return 0.0f;
        }
        double factor = Math.max(0.0, 1.0 - (distance / radius));
        return (float) (baseDamage * (0.25 + 0.75 * factor));
    }

    public static float unpackRed(int rgb) {
        return ((rgb >> 16) & 0xFF) / 255.0f;
    }

    public static float unpackGreen(int rgb) {
        return ((rgb >> 8) & 0xFF) / 255.0f;
    }

    public static float unpackBlue(int rgb) {
        return (rgb & 0xFF) / 255.0f;
    }

    /**
     * Computes a zip-pull velocity vector pulling {@code moverPos} toward {@code anchorPos}.
     */
    public static Vec3 computeGrapplePullVelocity(Vec3 moverPos, Vec3 anchorPos, double pullSpeed) {
        Vec3 diff = anchorPos.subtract(moverPos);
        double dist = diff.length();
        if (dist < 1e-4) {
            return Vec3.ZERO;
        }
        double speed = Math.min(pullSpeed, dist * 0.35);
        return diff.scale(speed / dist);
    }

    /**
     * Applies a taut-rope pendulum velocity projection so the swinging entity does not
     * stretch beyond {@code ropeLength} while preserving tangential momentum.
     */
    public static Vec3 computePendulumConstraint(Vec3 ownerPos, Vec3 ownerVel, Vec3 anchorPos, double ropeLength) {
        Vec3 fromAnchor = ownerPos.subtract(anchorPos);
        double dist = fromAnchor.length();
        if (dist <= ropeLength || dist < 1e-4) {
            return ownerVel;
        }
        Vec3 radial = fromAnchor.scale(1.0 / dist);
        double outwardSpeed = ownerVel.dot(radial);
        Vec3 constrained = outwardSpeed > 0.0
                ? ownerVel.subtract(radial.scale(outwardSpeed))
                : ownerVel;
        double excess = dist - ropeLength;
        return constrained.subtract(radial.scale(Math.min(0.4, excess * 0.15)));
    }

    /**
     * Reflects velocity across a surface normal with restitution damping.
     */
    public static Vec3 computeReflectionVelocity(Vec3 velocity, Vec3 normal, double restitution) {
        double normLenSq = normal.lengthSqr();
        if (normLenSq < 1e-8) {
            return velocity.scale(-restitution);
        }
        Vec3 unitNormal = normal.scale(1.0 / Math.sqrt(normLenSq));
        double dot = velocity.dot(unitNormal);
        return velocity.subtract(unitNormal.scale(2.0 * dot)).scale(restitution);
    }

    /**
     * Computes the homing boomerang return velocity toward the owner's chest/eye position.
     */
    public static Vec3 computeReturnVelocity(Vec3 shieldPos, Vec3 ownerTargetPos, double speed) {
        Vec3 delta = ownerTargetPos.subtract(shieldPos);
        double dist = delta.length();
        if (dist < 1e-5) {
            return Vec3.ZERO;
        }
        return delta.scale(Math.min(speed, dist) / dist);
    }

    /**
     * Returns true when the returning shield is close enough to be caught by its owner.
     */
    public static boolean shouldCatch(Vec3 shieldPos, Vec3 ownerTargetPos, double catchRadius) {
        return shieldPos.distanceToSqr(ownerTargetPos) <= catchRadius * catchRadius;
    }
}
