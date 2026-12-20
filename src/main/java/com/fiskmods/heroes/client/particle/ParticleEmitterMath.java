package com.fiskmods.heroes.client.particle;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** Pure helpers for pack particle emitters ({@code models/particles/emitters/*.json}). */
public final class ParticleEmitterMath {
    private ParticleEmitterMath() {}

    /** Pivot of a humanoid body part in model pixels (X right-negative, Y down from the 24px line). */
    public static double[] pivot(@Nullable String anchor) {
        if (anchor == null) {
            return new double[]{0, 0, 0};
        }
        return switch (anchor) {
            case "rightArm" -> new double[]{-5, 2, 0};
            case "leftArm" -> new double[]{5, 2, 0};
            case "rightLeg" -> new double[]{-1.9, 12, 0};
            case "leftLeg" -> new double[]{1.9, 12, 0};
            default -> new double[]{0, 0, 0}; // head, body, headwear
        };
    }

    public static String mirrorAnchor(@Nullable String anchor) {
        if (anchor == null) return null;
        return switch (anchor) {
            case "rightArm" -> "leftArm";
            case "leftArm" -> "rightArm";
            case "rightLeg" -> "leftLeg";
            case "leftLeg" -> "rightLeg";
            default -> anchor;
        };
    }

    /**
     * World position of a point given in the model space of {@code anchor}.
     *
     * @param feet        entity feet position
     * @param bodyYawDeg  body yaw in degrees
     * @param offsetPx    offset from the anchor pivot in model pixels
     * @param mirror      mirror the X axis of pivot and offset (used for the opposite side)
     */
    public static Vec3 worldPosition(Vec3 feet, float bodyYawDeg, @Nullable String anchor, double[] offsetPx, boolean mirror) {
        double[] p = pivot(anchor);
        double sign = mirror ? -1.0 : 1.0;
        double mx = sign * (p[0] + offsetPx[0]);
        double my = p[1] + offsetPx[1];
        double mz = p[2] + offsetPx[2];
        // Same transform as LivingEntityRenderer: rotateY(180 - yaw) after scale(-1, -1, 1).
        double lx = -mx / 16.0;
        double ly = (24.0 - my) / 16.0;
        double lz = mz / 16.0;
        double theta = Math.toRadians(180.0 - bodyYawDeg);
        double cos = Math.cos(theta);
        double sin = Math.sin(theta);
        double wx = lx * cos + lz * sin;
        double wz = -lx * sin + lz * cos;
        return feet.add(wx, ly, wz);
    }

    /** A value that is either a plain element or an object {@code {"tp": .., "fp": ..}}. */
    @Nullable
    public static JsonElement tpFp(@Nullable JsonElement el, boolean firstPerson) {
        if (el != null && el.isJsonObject()) {
            JsonObject o = el.getAsJsonObject();
            String key = firstPerson ? "fp" : "tp";
            if (o.has(key)) return o.get(key);
            return o.has("tp") ? o.get("tp") : o.get("fp");
        }
        return el;
    }

    public static double[] triple(@Nullable JsonElement el, double def) {
        double[] out = {def, def, def};
        if (el != null && el.isJsonArray()) {
            var arr = el.getAsJsonArray();
            for (int i = 0; i < 3 && i < arr.size(); i++) {
                out[i] = arr.get(i).getAsDouble();
            }
        }
        return out;
    }

    /** Fractional amounts become a probability for one extra particle. */
    public static int particleCount(double amount, double random01) {
        int whole = (int) Math.floor(Math.max(0.0, amount));
        double frac = Math.max(0.0, amount) - whole;
        return whole + (random01 < frac ? 1 : 0);
    }
}
