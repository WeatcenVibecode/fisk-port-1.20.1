package com.fiskmods.heroes.client.render;

import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure geometry for articulated suit tentacles (Doctor Octopus). All coordinates are in model pixels
 * (1/16 block) in the space of the anchor body part; the Y axis points DOWN (Minecraft model space).
 */
public final class TentacleGeometry {
    private static final int CURVE_SAMPLES = 48;

    private TentacleGeometry() {}

    /**
     * Converts a pack-script tentacle vector (Y up, Z towards the front) to model space (Y down, front is -Z).
     */
    public static Vec3 scriptToModel(double x, double y, double z) {
        return new Vec3(x, -y, -z);
    }

    /**
     * Builds the joint positions of one tentacle: a gently arching curve leaving {@code base} along {@code dir},
     * resampled so that consecutive joints are exactly {@code segmentLength} apart.
     *
     * @param deploy 0..1 deploy progress; the chain grows from the base and has no segments at 0
     * @return {@code n + 1} joints for {@code n <= maxSegments} segments, or an empty list if less than one segment fits
     */
    public static List<Vec3> buildChain(Vec3 base, Vec3 dir, double segmentLength, int maxSegments,
                                        double deploy, double time, int index) {
        List<Vec3> joints = new ArrayList<>();
        double length = segmentLength * maxSegments * Math.max(0.0, Math.min(1.0, deploy));
        if (length < segmentLength || dir.lengthSqr() < 1.0e-9) {
            return joints;
        }
        Vec3 d = dir.normalize();
        double swayX = Math.sin(time * 0.09 + index * 1.7) * 0.12 * length;
        double swayY = Math.cos(time * 0.07 + index * 2.3) * 0.10 * length;
        double swayZ = Math.sin(time * 0.05 + index * 0.9) * 0.12 * length;

        // Form curved X-shaped arches around the player's back matching 1.7.10 Doctor Octopus
        double sideSign = (index % 2 == 0) ? 1.0 : -1.0;
        double archY = (index < 2) ? -0.45 * length : 0.22 * length;
        Vec3 control = base.add(d.scale(length * 0.58)).add(sideSign * length * 0.24, archY, length * 0.18);
        Vec3 tip = base.add(d.scale(length * 0.48)).add(sideSign * length * 0.34 + swayX, archY * 0.5 + swayY, -length * 0.22 + swayZ);

        // Dense sampling of the quadratic Bezier.
        Vec3[] curve = new Vec3[CURVE_SAMPLES + 1];
        double[] cumulative = new double[CURVE_SAMPLES + 1];
        for (int i = 0; i <= CURVE_SAMPLES; i++) {
            double t = (double) i / CURVE_SAMPLES;
            double inv = 1.0 - t;
            curve[i] = base.scale(inv * inv).add(control.scale(2.0 * inv * t)).add(tip.scale(t * t));
            cumulative[i] = i == 0 ? 0.0 : cumulative[i - 1] + curve[i].distanceTo(curve[i - 1]);
        }
        // Stretch the curve about the base so that its arc length equals the wanted length.
        double scale = length / Math.max(1.0e-6, cumulative[CURVE_SAMPLES]);
        for (int i = 0; i <= CURVE_SAMPLES; i++) {
            curve[i] = base.add(curve[i].subtract(base).scale(scale));
            cumulative[i] *= scale;
        }

        joints.add(base);
        int segment = 1;
        int i = 1;
        while (segment <= maxSegments && i <= CURVE_SAMPLES) {
            double wanted = segment * segmentLength;
            if (wanted > cumulative[CURVE_SAMPLES] + 1.0e-6) {
                break;
            }
            while (i < CURVE_SAMPLES && cumulative[i] < wanted) {
                i++;
            }
            double span = cumulative[i] - cumulative[i - 1];
            double f = span < 1.0e-9 ? 0.0 : (wanted - cumulative[i - 1]) / span;
            joints.add(curve[i - 1].add(curve[i].subtract(curve[i - 1]).scale(Math.max(0.0, Math.min(1.0, f)))));
            segment++;
        }
        return joints;
    }

    /** Tip of the rest pose: the last joint of {@link #buildChain}. */
    public static Vec3 restTip(Vec3 base, Vec3 dir, double segmentLength, int maxSegments, double deploy, double time, int index) {
        List<Vec3> joints = buildChain(base, dir, segmentLength, maxSegments, deploy, time, index);
        return joints.isEmpty() ? base : joints.get(joints.size() - 1);
    }

    /**
     * Chain reaching from {@code base} to exactly {@code target} (jab, grab, strike poses): a slightly arched curve
     * split into {@code n = clamp(ceil(dist / segmentLength), 1, maxSegments)} equal segments. If the target is
     * farther than the rest length the segments stretch (see {@link #spacing}).
     */
    public static List<Vec3> buildReachChain(Vec3 base, Vec3 target, double segmentLength, int maxSegments) {
        List<Vec3> joints = new ArrayList<>();
        double dist = target.distanceTo(base);
        if (dist < 1.0e-6) {
            return joints;
        }
        int n = (int) Math.max(1, Math.min(maxSegments, Math.ceil(dist / segmentLength)));
        Vec3 control = base.add(target).scale(0.5).add(0.0, -0.08 * dist, 0.0); // arch upwards (model -Y)
        Vec3[] curve = new Vec3[CURVE_SAMPLES + 1];
        double[] cumulative = new double[CURVE_SAMPLES + 1];
        for (int i = 0; i <= CURVE_SAMPLES; i++) {
            double t = (double) i / CURVE_SAMPLES;
            double inv = 1.0 - t;
            curve[i] = base.scale(inv * inv).add(control.scale(2.0 * inv * t)).add(target.scale(t * t));
            cumulative[i] = i == 0 ? 0.0 : cumulative[i - 1] + curve[i].distanceTo(curve[i - 1]);
        }
        joints.add(base);
        int i = 1;
        for (int k = 1; k <= n; k++) {
            double wanted = cumulative[CURVE_SAMPLES] * k / n;
            while (i < CURVE_SAMPLES && cumulative[i] < wanted) {
                i++;
            }
            double span = cumulative[i] - cumulative[i - 1];
            double f = span < 1.0e-9 ? 0.0 : (wanted - cumulative[i - 1]) / span;
            joints.add(curve[i - 1].add(curve[i].subtract(curve[i - 1]).scale(Math.max(0.0, Math.min(1.0, f)))));
        }
        return joints;
    }

    /** Distance between two consecutive joints. */
    public static double spacing(List<Vec3> joints, int segment) {
        return joints.get(segment + 1).distanceTo(joints.get(segment));
    }

    /** Inverse of the model-to-world transform used for entity-body anchors (see ParticleEmitterMath.worldPosition). */
    public static Vec3 worldToModel(Vec3 deltaFromFeet, float bodyYawDeg) {
        double theta = Math.toRadians(180.0 - bodyYawDeg);
        double cos = Math.cos(theta);
        double sin = Math.sin(theta);
        double lx = deltaFromFeet.x * cos - deltaFromFeet.z * sin;
        double lz = deltaFromFeet.x * sin + deltaFromFeet.z * cos;
        return new Vec3(-lx * 16.0, 24.0 - deltaFromFeet.y * 16.0, lz * 16.0);
    }
}
