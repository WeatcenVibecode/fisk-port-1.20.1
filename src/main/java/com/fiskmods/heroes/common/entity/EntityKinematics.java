package com.fiskmods.heroes.common.entity;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure kinematic and geometric bounds helpers for articulated tentacles and
 * spherical shadow domes.
 */
public final class EntityKinematics {
    private EntityKinematics() {}

    /**
     * Computes local shoulder/back mounting offset matching {@code mechanical_smart_arms.json},
     * rotated by the owner's body yaw in degrees.
     */
    public static Vec3 computeShoulderOffset(int tentacleIndex, float yawDegrees) {
        double localX;
        double localY;
        double localZ;
        switch (Math.floorMod(tentacleIndex, 4)) {
            case 0 -> { localX = 0.7; localY = 1.45; localZ = -0.35; }
            case 1 -> { localX = -0.7; localY = 1.45; localZ = -0.35; }
            case 2 -> { localX = 0.65; localY = 0.85; localZ = -0.3; }
            default -> { localX = -0.65; localY = 0.85; localZ = -0.3; }
        }
        double rad = Math.toRadians(yawDegrees);
        double cos = Math.cos(rad);
        double sin = Math.sin(rad);
        double rotX = localX * cos - localZ * sin;
        double rotZ = localX * sin + localZ * cos;
        return new Vec3(rotX, localY, rotZ);
    }

    /**
     * Clamps {@code desiredTip} within a sphere of radius {@code maxReach} centered at {@code base}.
     */
    public static Vec3 clampToReach(Vec3 base, Vec3 desiredTip, double maxReach) {
        Vec3 delta = desiredTip.subtract(base);
        double dist = delta.length();
        if (dist <= maxReach || dist < 1e-6) {
            return desiredTip;
        }
        return base.add(delta.scale(maxReach / dist));
    }

    /**
     * Generates {@code segmentCount + 1} articulated joint positions along a quadratic Bezier
     * curve from {@code base} through {@code midControl} to {@code tip}.
     */
    public static List<Vec3> computeArticulatedSegments(Vec3 base, Vec3 tip, Vec3 midControl, int segmentCount) {
        int count = Math.max(2, segmentCount);
        List<Vec3> points = new ArrayList<>(count + 1);
        for (int i = 0; i <= count; i++) {
            double t = (double) i / count;
            double inv = 1.0 - t;
            double x = inv * inv * base.x + 2.0 * inv * t * midControl.x + t * t * tip.x;
            double y = inv * inv * base.y + 2.0 * inv * t * midControl.y + t * t * tip.y;
            double z = inv * inv * base.z + 2.0 * inv * t * midControl.z + t * t * tip.z;
            points.add(new Vec3(x, y, z));
        }
        return points;
    }

    /**
     * Computes the instantaneous dome radius with smooth formation ramp-up and
     * dissolution shrink at the start and end of its lifetime.
     */
    public static float computeEffectiveRadius(float maxRadius, int ageTicks, int durationTicks, int transitionTicks) {
        if (ageTicks < 0 || ageTicks >= durationTicks || durationTicks <= 0) {
            return 0.0f;
        }
        int ramp = Math.max(1, Math.min(transitionTicks, durationTicks / 2));
        if (ageTicks < ramp) {
            return maxRadius * ((float) ageTicks / ramp);
        }
        int remaining = durationTicks - ageTicks;
        if (remaining < ramp) {
            return maxRadius * ((float) remaining / ramp);
        }
        return maxRadius;
    }

    /**
     * Exact spherical inclusion check for a point inside a sphere.
     */
    public static boolean isPointInsideSphere(Vec3 center, float radius, Vec3 point) {
        if (radius <= 0.0f) {
            return false;
        }
        return center.distanceToSqr(point) <= (double) radius * radius;
    }

    /**
     * Exact sphere-vs-AABB intersection check for entity bounding boxes.
     */
    public static boolean isBoxIntersectingSphere(Vec3 center, float radius, AABB box) {
        if (radius <= 0.0f) {
            return false;
        }
        double cx = Math.max(box.minX, Math.min(center.x, box.maxX));
        double cy = Math.max(box.minY, Math.min(center.y, box.maxY));
        double cz = Math.max(box.minZ, Math.min(center.z, box.maxZ));
        double dx = cx - center.x;
        double dy = cy - center.y;
        double dz = cz - center.z;
        return (dx * dx + dy * dy + dz * dz) <= (double) radius * radius;
    }
}
