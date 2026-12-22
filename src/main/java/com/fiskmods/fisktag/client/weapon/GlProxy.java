package com.fiskmods.fisktag.client.weapon;

import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Quaternionf;

import javax.annotation.Nullable;

/** The {@code glProxy} a weapon script moves the model with; mirrored in X for the left hand (original {@code GLProxy}). */
public final class GlProxy {
    /** Used for the {@code "HUD"} call, where nothing is drawn. */
    public static final GlProxy NONE = new GlProxy(null, false);

    @Nullable private final PoseStack pose;
    private final boolean mirrored;

    GlProxy(@Nullable PoseStack pose, boolean mirrored) {
        this.pose = pose;
        this.mirrored = mirrored;
    }

    public void translate(double x, double y, double z) {
        if (pose != null) {
            pose.translate(mirrored ? -x : x, y, z);
        }
    }

    public void rotate(double angle, double x, double y, double z) {
        if (pose != null && (x != 0 || y != 0 || z != 0)) {
            org.joml.Vector3f axis = new org.joml.Vector3f((float) x, (float) (mirrored ? -y : y), (float) (mirrored ? -z : z)).normalize();
            pose.mulPose(new Quaternionf().rotationAxis((float) Math.toRadians(angle), axis));
        }
    }

    public void scale(double x, double y, double z) {
        if (pose != null) {
            pose.scale((float) x, (float) y, (float) z);
        }
    }

    public void scale(double factor) {
        scale(factor, factor, factor);
    }
}
