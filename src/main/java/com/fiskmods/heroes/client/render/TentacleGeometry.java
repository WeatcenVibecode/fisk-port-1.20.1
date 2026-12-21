package com.fiskmods.heroes.client.render;

import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Exact quadratic Bezier geometry for articulated suit tentacles (Doctor Octopus),
 * matching the 1.7.10 {@code EffectTentacles} math (coordinates in model pixels, 1/16 block, Y down, -Z forward).
 */
public final class TentacleGeometry {
    private static final int CURVE_SAMPLES = 48;

    private TentacleGeometry() {}

    /**
     * Converts a pack-script tentacle vector (Y up, +Z forward) to model space (Y down, -Z forward).
     */
    public static Vec3 scriptToModel(double x, double y, double z) {
        return new Vec3(x, -y, -z);
    }

    /**
     * Computes the exact 1.7.10 {@code EffectTentacles} quadratic Bezier control point:
     * {@code control = base + direction * max(1.5, log(distBlocks * 2.5))}.
     */
    public static Vec3 computeControlPoint(Vec3 basePx, Vec3 dirPx, Vec3 tipPx) {
        double distBlocks = basePx.distanceTo(tipPx) / 16.0;
        double scale = Math.max(1.5, Math.log(Math.max(0.05, distBlocks) * 2.5));
        return basePx.add(dirPx.scale(scale));
    }

    /** Evaluates a quadratic Bezier point at {@code t} in {@code [0, 1]}. */
    public static Vec3 bezier(Vec3 p0, Vec3 p1, Vec3 p2, double t) {
        double inv = 1.0 - t;
        return p0.scale(inv * inv).add(p1.scale(2.0 * inv * t)).add(p2.scale(t * t));
    }

    /**
     * Samples {@code segments + 1} points along the quadratic Bezier curve from {@code base}
     * through {@code control} to {@code tip}, matching 1.7.10 {@code EffectTentacles.renderTentacle}.
     */
    public static List<Vec3> sampleBezier(Vec3 base, Vec3 control, Vec3 tip, int segments) {
        int n = Math.max(1, segments);
        List<Vec3> pts = new ArrayList<>(n + 1);
        for (int i = 0; i <= n; i++) {
            pts.add(bezier(base, control, tip, (double) i / n));
        }
        return pts;
    }

    /**
     * Builds the resting X-arch chain (used by unit tests and fallback idle pose when no explicit tip is provided).
     * Uses the exact 1.7.10 Doc Ock idle tip offset and {@code EffectTentacles} Bezier control point.
     */
    public static List<Vec3> buildChain(Vec3 base, Vec3 dir, double segmentLength, int maxSegments,
                                        double deploy, double time, int index) {
        List<Vec3> joints = new ArrayList<>();
        double length = segmentLength * maxSegments * Math.max(0.0, Math.min(1.0, deploy));
        if (length < segmentLength || dir.lengthSqr() < 1.0e-9) {
            return joints;
        }
        double side = (index % 2 == 0) ? 1.0 : -1.0;
        boolean upper = index < 2;
        double swayX = Math.sin(time * 0.09 + index * 1.7) * 1.2;
        double swayY = Math.cos(time * 0.07 + index * 2.3) * 1.0;
        double swayZ = Math.sin(time * 0.05 + index * 0.9) * 1.1;

        Vec3 idleTip = new Vec3(
                side * (upper ? 12.5 : 11.5) + swayX,
                (upper ? -2.5 : 15.0) + swayY,
                (upper ? -6.5 : -5.0) + swayZ
        );
        Vec3 control = computeControlPoint(base, dir, idleTip);

        double f = Math.max(0.0, Math.min(1.0, deploy));
        if (f < 1.0) {
            idleTip = bezier(base, control, idleTip, f);
            control = base.add(control.subtract(base).scale(Math.min(1.0, f * 1.25)));
        }

        // Dense arc-length resampling to keep segment spacing uniform
        Vec3[] curve = new Vec3[CURVE_SAMPLES + 1];
        double[] cumulative = new double[CURVE_SAMPLES + 1];
        for (int i = 0; i <= CURVE_SAMPLES; i++) {
            curve[i] = bezier(base, control, idleTip, (double) i / CURVE_SAMPLES);
            cumulative[i] = i == 0 ? 0.0 : cumulative[i - 1] + curve[i].distanceTo(curve[i - 1]);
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
            double frac = span < 1.0e-9 ? 0.0 : (wanted - cumulative[i - 1]) / span;
            joints.add(curve[i - 1].add(curve[i].subtract(curve[i - 1]).scale(Math.max(0.0, Math.min(1.0, frac)))));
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
     * Chain reaching from {@code base} to exactly {@code target} (jab, grab, strike poses).
     */
    public static List<Vec3> buildReachChain(Vec3 base, Vec3 target, double segmentLength, int maxSegments) {
        List<Vec3> joints = new ArrayList<>();
        double dist = target.distanceTo(base);
        if (dist < 1.0e-6) {
            return joints;
        }
        int n = (int) Math.max(1, Math.min(maxSegments, Math.ceil(dist / segmentLength)));
        Vec3 control = base.add(target).scale(0.5).add(0.0, -0.08 * dist, 0.0);
        Vec3[] curve = new Vec3[CURVE_SAMPLES + 1];
        double[] cumulative = new double[CURVE_SAMPLES + 1];
        for (int i = 0; i <= CURVE_SAMPLES; i++) {
            curve[i] = bezier(base, control, target, (double) i / CURVE_SAMPLES);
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
            double frac = span < 1.0e-9 ? 0.0 : (wanted - cumulative[i - 1]) / span;
            joints.add(curve[i - 1].add(curve[i].subtract(curve[i - 1]).scale(Math.max(0.0, Math.min(1.0, frac)))));
        }
        return joints;
    }

    /** Distance between two consecutive joints. */
    public static double spacing(List<Vec3> joints, int segment) {
        return joints.get(segment + 1).distanceTo(joints.get(segment));
    }

    /** Inverse of the model-to-world transform used for entity-body anchors. */
    public static Vec3 worldToModel(Vec3 deltaFromFeet, float bodyYawDeg) {
        double theta = Math.toRadians(180.0 - bodyYawDeg);
        double cos = Math.cos(theta);
        double sin = Math.sin(theta);
        double lx = deltaFromFeet.x * cos - deltaFromFeet.z * sin;
        double lz = deltaFromFeet.x * sin + deltaFromFeet.z * cos;
        return new Vec3(-lx * 16.0, 24.0 - deltaFromFeet.y * 16.0, lz * 16.0);
    }
}
