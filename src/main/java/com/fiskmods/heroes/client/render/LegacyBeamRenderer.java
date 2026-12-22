package com.fiskmods.heroes.client.render;

import com.fiskmods.heroes.client.model.BeamModelDefinition;
import com.fiskmods.heroes.client.model.RenderAssetsRegistry;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.Random;

/**
 * 1:1 port of the original 1.7.10 {@code BeamRendererLaser} and {@code BeamRendererLightning}: stacked additive boxes
 * ("bloom" layers of growing size and {@code strength / layers} opacity) around an optional solid core, the laser's travelling
 * pulse and spin, and the jagged lightning strands.
 */
public final class LegacyBeamRenderer {
    private static final ResourceLocation BEAM_TEXTURE = new ResourceLocation("fiskheroes", "textures/entity/beam.png");
    private static final ResourceLocation WHITE_TEXTURE = new ResourceLocation("minecraft", "textures/misc/white.png");

    private LegacyBeamRenderer() {}

    /** One bloom layer (or the core) of a beam: extra size in pixels, opacity and whether it is the core. */
    public record Layer(double size, float alpha, boolean core) {}

    /** Original layer loop: {@code alpha = strength / layers}, {@code size = (i / layers)^dropoff * spread}, last layer is the core. */
    public static Layer[] layers(int baseLayers, boolean hasBloom, float strength, float spread, float dropoff, float quality,
                                 boolean hasCore) {
        int layers = hasBloom ? Math.max((int) Math.floor(baseLayers * (double) quality), 2) : 1;
        float alpha = hasBloom ? 1.0f / layers * strength : 1.0f;
        Layer[] out = new Layer[hasCore ? layers : layers - 1];
        for (int i = 1; i <= layers; i++) {
            if (i == layers) {
                if (hasCore) {
                    out[i - 1] = new Layer(0.0, 1.0f, true);
                }
            } else {
                out[i - 1] = new Layer(Math.pow((double) i / layers, dropoff) * spread, alpha, false);
            }
        }
        return out;
    }

    /**
     * Renders every aspect of {@code def} from {@code src} to {@code dst} (both in the pose stack's space, in blocks).
     *
     * @param widthPx  beam size from the constellation entry, in pixels
     * @param alpha    modifier timer (0..1), fades the whole beam in and out
     * @param time     entity age in ticks including the partial tick
     * @param scale    blocks per pixel (original {@code entityScale / 16})
     */
    public static void render(PoseStack poseStack, MultiBufferSource buffers, BeamModelDefinition def, int rgb,
                              float widthPx, float heightPx, Vec3 src, Vec3 dst, float alpha, float time, long seed, float scale) {
        render(poseStack, buffers, def, rgb, widthPx, heightPx, src, dst, alpha, time, seed, scale, Taper.NONE, 0);
    }

    /** Multipliers of a beam's two ends (original {@code opacity0/1} and {@code scale0/1}), for shot tracers. */
    public record Taper(float startAlpha, float endAlpha, float startWidth, float endWidth) {
        public static final Taper NONE = new Taper(1.0f, 1.0f, 1.0f, 1.0f);
    }

    public static void render(PoseStack poseStack, MultiBufferSource buffers, BeamModelDefinition def, int rgb, float widthPx,
                              float heightPx, Vec3 src, Vec3 dst, Taper taper, float time, long seed, float scale) {
        render(poseStack, buffers, def, rgb, widthPx, heightPx, src, dst, 1.0f, time, seed, scale, taper, 0);
    }

    private static void render(PoseStack poseStack, MultiBufferSource buffers, BeamModelDefinition def, int rgb, float widthPx,
                               float heightPx, Vec3 src, Vec3 dst, float alpha, float time, long seed, float scale, Taper taper,
                               int depth) {
        if (def == null || alpha <= 0.0f) return;
        if (def.getParent() != null && depth < 4) {
            render(poseStack, buffers, RenderAssetsRegistry.getBeam(def.getParent().toString()), rgb, widthPx, heightPx, src, dst,
                    alpha, time, seed, scale, taper, depth + 1);
        }
        Vec3 delta = dst.subtract(src);
        double dist = delta.length();
        if (dist < 1.0e-3) return;
        boolean fancy = Minecraft.getInstance().options.graphicsMode().get() != GraphicsStatus.FAST;

        poseStack.pushPose();
        poseStack.translate(src.x, src.y, src.z);
        Vec3 dir = delta.scale(1.0 / dist);
        poseStack.mulPose(new Quaternionf().rotationTo(0.0f, 0.0f, 1.0f, (float) dir.x, (float) dir.y, (float) dir.z));

        for (int i = 0; i < def.getAspects().size(); i++) {
            BeamModelDefinition.Aspect a = def.getAspects().get(i);
            BeamModelDefinition.Extra x = def.getExtra(i);
            float w = widthPx * a.scale();
            float h = heightPx * a.scale();
            float opacity0 = alpha * a.opacity() * taper.startAlpha();
            float opacity1 = alpha * x.opacityEnd() * taper.endAlpha();
            if ("LINE".equalsIgnoreCase(a.type())) {
                line(poseStack, buffers, a, x, rgb, w, h, dist, opacity0, opacity1, scale, 6 + (fancy ? 10 : 0));
            } else if ("LIGHTNING".equalsIgnoreCase(a.type())) {
                lightning(poseStack, buffers, a, x, rgb, w, h, a.scale(), dist, opacity0, opacity1, time, seed, scale,
                        3 + (fancy ? 4 : 0));
            } else {
                laser(poseStack, buffers, a, x, rgb, w, h, dist, opacity0, opacity1, time, scale, 6 + (fancy ? 10 : 0),
                        taper.startWidth(), taper.endWidth());
            }
        }
        poseStack.popPose();
    }

    /**
     * Original {@code BeamRendererLine}: GL lines {@code (width + height + 2 * bloom) * scale * 400} pixels wide, twice that in
     * first person. The pose's Z axis runs along the beam and {@code scale} is blocks per pixel of the original.
     */
    private static void line(PoseStack poseStack, MultiBufferSource buffers, BeamModelDefinition.Aspect a,
                             BeamModelDefinition.Extra x, int rgb, float w, float h, double dist, float opacity0, float opacity1,
                             float scale, int baseLayers) {
        float view = Minecraft.getInstance().options.getCameraType().isFirstPerson() ? 800.0f : 400.0f;
        if (!x.hasBloom()) {
            segment(poseStack, buffers, rgb, (w + h) * scale * view, (float) dist, opacity0, opacity1);
            return;
        }
        for (Layer layer : layers(baseLayers, true, a.bloomStrength(), a.bloomSpread(), a.bloomDropoff(), a.bloomQuality(), true)) {
            float alpha = layer.core() ? 1.0f : layer.alpha();
            float width = (float) (w + h + layer.size() * 2.0) * scale * view;
            segment(poseStack, buffers, rgb, width, (float) dist, alpha * opacity0, alpha * opacity1);
        }
    }

    private static void segment(PoseStack poseStack, MultiBufferSource buffers, int rgb, float width, float length,
                                float alpha0, float alpha1) {
        // Quarter-pixel steps keep the number of line render types small
        VertexConsumer vc = buffers.getBuffer(FiskRenderTypes.beamLine(Math.max(1, Math.round(width * 4.0f)) / 4.0f));
        Matrix4f mat = poseStack.last().pose();
        Matrix3f normal = poseStack.last().normal();
        int r = rgb >> 16 & 255;
        int g = rgb >> 8 & 255;
        int b = rgb & 255;
        vc.vertex(mat, 0.0f, 0.0f, 0.0f).color(r, g, b, (int) (Mth.clamp(alpha0, 0.0f, 1.0f) * 255))
                .normal(normal, 0.0f, 0.0f, 1.0f).endVertex();
        vc.vertex(mat, 0.0f, 0.0f, length).color(r, g, b, (int) (Mth.clamp(alpha1, 0.0f, 1.0f) * 255))
                .normal(normal, 0.0f, 0.0f, 1.0f).endVertex();
    }

    private static void laser(PoseStack poseStack, MultiBufferSource buffers, BeamModelDefinition.Aspect a,
                              BeamModelDefinition.Extra x, int rgb, float w, float h, double dist, float opacity0, float opacity1,
                              float time, float scale, int baseLayers, float startWidth, float endWidth) {
        poseStack.pushPose();
        if (a.spin() != 0.0f) {
            poseStack.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(time * a.spin()));
        }
        float bScale = x.hasBloom() && a.bloomScaleToSize() ? Math.min(w, h) : 1.0f;
        float t = (float) Math.floor(time * 0.1f) - time * 0.2f;
        boolean pulse = a.pulseFrequency() > 0.0f;

        for (Layer layer : layers(baseLayers, x.hasBloom(), a.bloomStrength(), a.bloomSpread(), a.bloomDropoff(),
                a.bloomQuality(), a.hasCore())) {
            int color = layer.core() ? a.coreColor() : rgb;
            double halfW = (w + layer.size() * bScale) * scale / 2.0;
            double halfH = (h + layer.size() * bScale) * scale / 2.0;
            float minV = t * 2.0f;
            float maxV = (float) (dist / Math.max(1.0e-4, Math.min(halfW, halfH)) / 2.0) + minV;
            VertexConsumer vc = buffers.getBuffer(FiskRenderTypes.beamAdditive(BEAM_TEXTURE, layer.core()));
            Matrix4f mat = poseStack.last().pose();

            if (!layer.core() && pulse) {
                int segments = (int) Math.ceil(dist / Math.max(a.pulseLength(), 0.5) * 2.0);
                for (int seg = 0; seg < segments; seg++) {
                    double l0 = dist * seg / segments;
                    double l1 = dist * (seg + 1) / segments;
                    double d0 = pulseAt(a, seg, segments, scale, dist, time) * lerp(startWidth, endWidth, (float) seg / segments);
                    double d1 = pulseAt(a, seg + 1, segments, scale, dist, time)
                            * lerp(startWidth, endWidth, (seg + 1.0f) / segments);
                    float a0 = layer.alpha() * lerp(opacity0, opacity1, (float) seg / segments);
                    float a1 = layer.alpha() * lerp(opacity0, opacity1, (seg + 1.0f) / segments);
                    box(vc, mat, (float) (halfW * d0), (float) (halfH * d0), (float) l0, (float) (halfW * d1), (float) (halfH * d1),
                            (float) l1, color, a0, a1, minV, maxV, seg == 0, seg == segments - 1);
                }
            } else {
                box(vc, mat, (float) halfW * startWidth, (float) halfH * startWidth, 0.0f, (float) halfW * endWidth,
                        (float) halfH * endWidth, (float) dist, color,
                        layer.alpha() * opacity0, layer.alpha() * opacity1, minV, maxV, true, true);
            }
        }
        poseStack.popPose();
    }

    private static double pulseAt(BeamModelDefinition.Aspect a, int seg, int segments, float scale, double length, float time) {
        double phase = (time * a.pulseFrequency() - (double) seg / segments * length / scale / 16.0) / Math.max(1.0e-4, a.pulseLength());
        return 1.0 + Math.max(Math.sin(phase) * a.pulseSize(), 0.0);
    }

    private static void lightning(PoseStack poseStack, MultiBufferSource buffers, BeamModelDefinition.Aspect a,
                                  BeamModelDefinition.Extra x, int rgb, float w, float h, float beamScale, double dist,
                                  float opacity0, float opacity1, float time, long seed, float scale, int baseLayers) {
        int segs = x.segmentSpacing() > 0.0
                ? Math.max((int) Math.floor(dist / x.segmentSpacing() / (scale * 16.0f)), x.segmentsMin())
                : 3;
        float bScale = x.hasBloom() && a.bloomScaleToSize() ? Math.min(w, h) : 1.0f;
        Layer[] layers = layers(baseLayers, x.hasBloom(), a.bloomStrength(), a.bloomSpread(), a.bloomDropoff(),
                a.bloomQuality(), a.hasCore());
        // Original RandFunc: interpolate between the random streams of the previous and the current "change" step
        int tick = (int) Math.floor(time);
        float partial = time - tick;
        Random curr = new Random(seed + (long) (tick * x.changeRate()) * 44133L);
        Random prev = new Random(seed + (long) ((tick - 1L) * x.changeRate()) * 44133L);

        for (int i = 0; i < x.amount(); i++) {
            double[] from = {0, 0, 0};
            for (int seg = 0; seg < segs; seg++) {
                // Points are built in the original's frame (Y runs along the beam), then mapped to the pose's Z axis
                double[] to;
                if (seg < segs - 1) {
                    float f = (float) (Math.PI / 2 * x.intensity() * (1.0 - (double) seg / segs) / dist);
                    to = new double[]{0, (seg + 1) * dist / segs, 0};
                    rotateAroundX(to, jitter(curr, prev, partial) * f);
                    rotateAroundZ(to, jitter(curr, prev, partial) * f);
                } else {
                    to = new double[]{0, dist, 0};
                }
                if (x.bounds() != null) {
                    float unit = (w / beamScale + h / beamScale) / 2.0f * scale;
                    to[0] = clamp(to[0], -x.bounds()[0] * unit, x.bounds()[0] * unit);
                    to[2] = clamp(to[2], -x.bounds()[1] * unit, x.bounds()[1] * unit);
                }
                to[1] = clamp(to[1], 0.0, dist);

                double dx = to[0] - from[0];
                double dy = to[2] - from[2];
                double dz = to[1] - from[1];
                double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (length > 1.0e-5) {
                    poseStack.pushPose();
                    poseStack.translate(from[0], from[2], from[1]);
                    poseStack.mulPose(new Quaternionf().rotationTo(0.0f, 0.0f, 1.0f,
                            (float) (dx / length), (float) (dy / length), (float) (dz / length)));
                    Matrix4f mat = poseStack.last().pose();
                    for (Layer layer : layers) {
                        float halfW = (float) ((w + layer.size() * bScale) * scale / 2.0);
                        float halfH = (float) ((h + layer.size() * bScale) * scale / 2.0);
                        box(buffers.getBuffer(FiskRenderTypes.beamAdditive(WHITE_TEXTURE, layer.core())), mat,
                                halfW, halfH, 0.0f, halfW, halfH, (float) length, layer.core() ? a.coreColor() : rgb,
                                layer.alpha() * opacity0, layer.alpha() * opacity1, 0.0f, 1.0f,
                                layer.core() || seg == 0, layer.core() || seg == segs - 1);
                    }
                    poseStack.popPose();
                }
                from = to;
            }
        }
    }

    private static float jitter(Random curr, Random prev, float partial) {
        float c = curr.nextFloat();
        float p = prev.nextFloat();
        return (p + (c - p) * partial) * 2.0f - 1.0f;
    }

    /** 1.7.10 {@code Vec3.rotateAroundX}. */
    private static void rotateAroundX(double[] v, float angle) {
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        double y = v[1] * cos + v[2] * sin;
        double z = v[2] * cos - v[1] * sin;
        v[1] = y;
        v[2] = z;
    }

    /** 1.7.10 {@code Vec3.rotateAroundZ}. */
    private static void rotateAroundZ(double[] v, float angle) {
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        double x = v[0] * cos + v[1] * sin;
        double y = v[1] * cos - v[0] * sin;
        v[0] = x;
        v[1] = y;
    }

    private static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    /** A (possibly tapered) box from {@code z0} to {@code z1}; faces wound counter-clockwise seen from outside. */
    private static void box(VertexConsumer vc, Matrix4f m, float w0, float h0, float z0, float w1, float h1, float z1, int rgb,
                            float alpha0, float alpha1, float minV, float maxV, boolean capStart, boolean capEnd) {
        float r = ((rgb >> 16) & 0xFF) / 255.0f;
        float g = ((rgb >> 8) & 0xFF) / 255.0f;
        float b = (rgb & 0xFF) / 255.0f;
        float a0 = Math.max(0.0f, Math.min(1.0f, alpha0));
        float a1 = Math.max(0.0f, Math.min(1.0f, alpha1));
        // +X
        vert(vc, m, w0, -h0, z0, r, g, b, a0, 0, minV);
        vert(vc, m, w0, h0, z0, r, g, b, a0, 1, minV);
        vert(vc, m, w1, h1, z1, r, g, b, a1, 1, maxV);
        vert(vc, m, w1, -h1, z1, r, g, b, a1, 0, maxV);
        // -X
        vert(vc, m, -w0, h0, z0, r, g, b, a0, 0, minV);
        vert(vc, m, -w0, -h0, z0, r, g, b, a0, 1, minV);
        vert(vc, m, -w1, -h1, z1, r, g, b, a1, 1, maxV);
        vert(vc, m, -w1, h1, z1, r, g, b, a1, 0, maxV);
        // +Y
        vert(vc, m, w0, h0, z0, r, g, b, a0, 0, minV);
        vert(vc, m, -w0, h0, z0, r, g, b, a0, 1, minV);
        vert(vc, m, -w1, h1, z1, r, g, b, a1, 1, maxV);
        vert(vc, m, w1, h1, z1, r, g, b, a1, 0, maxV);
        // -Y
        vert(vc, m, -w0, -h0, z0, r, g, b, a0, 0, minV);
        vert(vc, m, w0, -h0, z0, r, g, b, a0, 1, minV);
        vert(vc, m, w1, -h1, z1, r, g, b, a1, 1, maxV);
        vert(vc, m, -w1, -h1, z1, r, g, b, a1, 0, maxV);
        if (capEnd) {
            vert(vc, m, -w1, -h1, z1, r, g, b, a1, 0, 0);
            vert(vc, m, w1, -h1, z1, r, g, b, a1, 0, 0);
            vert(vc, m, w1, h1, z1, r, g, b, a1, 0, 0);
            vert(vc, m, -w1, h1, z1, r, g, b, a1, 0, 0);
        }
        if (capStart) {
            vert(vc, m, -w0, h0, z0, r, g, b, a0, 0, 0);
            vert(vc, m, w0, h0, z0, r, g, b, a0, 0, 0);
            vert(vc, m, w0, -h0, z0, r, g, b, a0, 0, 0);
            vert(vc, m, -w0, -h0, z0, r, g, b, a0, 0, 0);
        }
    }

    private static void vert(VertexConsumer vc, Matrix4f m, float x, float y, float z, float r, float g, float b, float a,
                             float u, float v) {
        vc.vertex(m, x, y, z).color(r, g, b, a).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0xF000F0)
                .normal(0.0f, 1.0f, 0.0f).endVertex();
    }
}
