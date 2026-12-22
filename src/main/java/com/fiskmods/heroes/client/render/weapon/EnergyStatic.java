package com.fiskmods.heroes.client.render.weapon;

import com.fiskmods.heroes.client.render.FiskRenderTypes;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.Random;

/** Original {@code SHRenderHooks.renderEnergyStatic}: a jagged, glowing spark between two points of a weapon. */
final class EnergyStatic {
    private static final ResourceLocation WHITE = new ResourceLocation("minecraft", "textures/misc/white.png");
    private static final int LAYERS = 8;

    private final Random current;
    private final Random previous;
    private final float partial;

    /** The random stream changes every tick and is eased between ticks, as the original {@code RandFunc}. */
    EnergyStatic(int tick, float partial) {
        this.current = new Random(tick * 44133L);
        this.previous = new Random((tick - 1) * 44133L);
        this.partial = partial;
    }

    private float next() {
        float c = current.nextFloat();
        float p = previous.nextFloat();
        return (p + (c - p) * partial) * 2 - 1;
    }

    void draw(PoseStack pose, MultiBufferSource buffers, Vec3 src, Vec3 dst, float width, float inner, float intensity,
              int segments, int rgb, float alpha, float bounds) {
        bounds /= 16;
        Vec3 line = dst.subtract(src);
        float length = (float) line.length();
        pose.pushPose();
        // The original draws from -src to -dst: its models are built mirrored
        pose.translate(-src.x, -src.y, -src.z);
        pose.mulPose(new Quaternionf().rotationTo(0, 1, 0, (float) (-line.x / length), (float) (-line.y / length),
                (float) (-line.z / length)));
        Vec3 from = Vec3.ZERO;
        for (int i = 0; i < segments; i++) {
            Vec3 to = new Vec3(0, length, 0);
            if (i < segments - 1) {
                float angle = (float) Math.toRadians(90 * intensity) * (1 - (float) i / segments);
                to = new Vec3(0, (i + 1) * length / segments, 0)
                        .xRot(next() * angle).yRot(next() * angle).zRot(next() * angle);
            }
            to = new Vec3(Mth.clamp(to.x, -bounds, bounds), Mth.clamp(to.y, 0, length), Mth.clamp(to.z, -bounds, bounds));
            segment(pose, buffers, from, to, width, inner, rgb, alpha);
            from = to;
        }
        pose.popPose();
    }

    /** Original {@code drawLightningLine}: faint coloured shells around a white core. */
    private static void segment(PoseStack pose, MultiBufferSource buffers, Vec3 from, Vec3 to, float width, float inner,
                                int rgb, float alpha) {
        Vec3 line = to.subtract(from);
        float length = (float) line.length();
        if (length < 1.0e-4f) {
            return;
        }
        pose.pushPose();
        pose.translate(from.x, from.y, from.z);
        pose.mulPose(new Quaternionf().rotationTo(0, 0, 1, (float) (line.x / length), (float) (line.y / length),
                (float) (line.z / length)));
        for (int layer = 0; layer <= LAYERS; layer++) {
            boolean core = layer == LAYERS;
            float size = inner * 0.6f + (core ? 0 : width * layer * layer * (0.125f / LAYERS));
            box(pose, buffers.getBuffer(FiskRenderTypes.beamAdditive(WHITE, core)), size / 48, length,
                    core ? 0xFFFFFF : rgb, core ? Math.max(alpha - 0.2f, 0) : alpha * 0.5f / LAYERS);
        }
        pose.popPose();
    }

    private static void box(PoseStack pose, VertexConsumer out, float w, float length, int rgb, float alpha) {
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        float[][] corners = {{w, -w}, {w, w}, {-w, w}, {-w, -w}};
        for (int i = 0; i < 4; i++) {
            float[] a = corners[i];
            float[] b = corners[(i + 1) % 4];
            float[][] quad = {{a[0], a[1], 0}, {b[0], b[1], 0}, {b[0], b[1], length}, {a[0], a[1], length}};
            for (float[] v : quad) {
                out.vertex(m, v[0], v[1], v[2])
                        .color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, (int) (alpha * 255))
                        .uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0xF000F0).normal(n, 0, 1, 0)
                        .endVertex();
            }
        }
    }
}
