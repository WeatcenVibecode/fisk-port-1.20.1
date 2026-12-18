package com.fiskmods.heroes.client.render;

import com.fiskmods.heroes.client.model.BeamModelDefinition;
import com.fiskmods.heroes.client.model.TrailModelDefinition;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Renders 3D energy beams, force-field spheres, and speedster lightning/blur trails.
 */
public final class BeamTrailRenderer {
    private static final ResourceLocation WHITE_TEX = new ResourceLocation("minecraft", "textures/misc/white.png");
    private static final Map<UUID, Deque<TrailSample>> TRAIL_HISTORY = new ConcurrentHashMap<>();

    public record TrailSample(Vec3 pos, long tick) {}

    private BeamTrailRenderer() {}

    public static void recordTrailSample(UUID entityId, Vec3 pos, long gameTick, int maxAgeTicks) {
        Deque<TrailSample> deque = TRAIL_HISTORY.computeIfAbsent(entityId, id -> new ArrayDeque<>());
        TrailSample last = deque.peekLast();
        if (last == null || last.pos().distanceToSqr(pos) > 0.02) {
            deque.addLast(new TrailSample(pos, gameTick));
        }
        Iterator<TrailSample> it = deque.iterator();
        while (it.hasNext()) {
            if (gameTick - it.next().tick() > maxAgeTicks) {
                it.remove();
            } else {
                break;
            }
        }
        if (deque.isEmpty()) {
            TRAIL_HISTORY.remove(entityId);
        }
    }

    public static void clearTrail(UUID entityId) {
        TRAIL_HISTORY.remove(entityId);
    }

    public static void renderBeam(
            PoseStack poseStack,
            MultiBufferSource buffers,
            @Nullable BeamModelDefinition def,
            int tintRgb,
            float length,
            float width,
            float height,
            float timeTicks
    ) {
        if (length <= 0.001f) return;

        final float PIXEL = 1.0f / 16.0f;
        Matrix4f mat = poseStack.last().pose();

        float aspectScale = 1.0f;
        float pulseMod = 1.0f;
        float alpha = 0.9f;
        boolean hasCore = true;
        int coreRgb = tintRgb;
        float bloomStrength = 0.8f;
        float bloomSpread = 3.0f;
        float bloomDropoff = 1.0f;
        boolean bloomScaleToSize = false;

        if (def != null && !def.getAspects().isEmpty()) {
            BeamModelDefinition.Aspect aspect = def.getAspects().get(0);
            alpha = Math.max(0.1f, Math.min(1.0f, aspect.opacity()));
            aspectScale = Math.max(0.1f, aspect.scale());
            hasCore = aspect.hasCore();
            if (aspect.pulseFrequency() > 0f) {
                float rawPulse = 1.0f + aspect.pulseSize() * (float) Math.sin(timeTicks * aspect.pulseFrequency());
                pulseMod = Math.max(0.65f, Math.min(1.35f, rawPulse));
            }
            if (hasCore) {
                coreRgb = aspect.coreColor();
            }
            if (aspect.bloomStrength() > 0f) {
                bloomStrength = aspect.bloomStrength();
            }
            if (aspect.bloomSpread() > 0f) {
                bloomSpread = aspect.bloomSpread();
            }
            if (aspect.bloomDropoff() > 0f) {
                bloomDropoff = aspect.bloomDropoff();
            }
            bloomScaleToSize = aspect.bloomScaleToSize();
        }

        float hw = Math.max(0.01f, width * PIXEL * 0.5f * aspectScale * pulseMod);
        float hh = Math.max(0.01f, height * PIXEL * 0.5f * aspectScale * pulseMod);

        if (hasCore) {
            VertexConsumer coreVc = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE_TEX));
            drawBeamBox(coreVc, mat, hw, hh, length, coreRgb, alpha);
        }

        VertexConsumer bloomVc = buffers.getBuffer(RenderType.eyes(WHITE_TEX));
        float sizeFactor = bloomScaleToSize ? Math.min(width, height) : 1.0f;
        for (int i = 1; i <= 4; i++) {
            float t = i / 4.0f;
            float spreadPx = (float) Math.pow(t, Math.max(0.5f, bloomDropoff)) * Math.min(bloomSpread, 10.0f) * sizeFactor;
            float bhw = hw + spreadPx * PIXEL * 0.5f;
            float bhh = hh + spreadPx * PIXEL * 0.5f;
            float shellAlpha = Math.max(0.03f, Math.min(0.28f, alpha * Math.max(0.25f, bloomStrength) * (1.15f - t * 0.75f) / 4.0f));
            drawBeamBox(bloomVc, mat, bhw, bhh, length, tintRgb, shellAlpha);
        }
    }

    private static void drawBeamBox(VertexConsumer vc, Matrix4f mat, float hw, float hh, float len, int rgb, float alpha) {
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        int a = Math.max(1, Math.min(255, (int) (alpha * 255f)));

        // Four sides along -Z forward axis
        quad(vc, mat, -hw, -hh, 0, -hw, hh, 0, -hw, hh, -len, -hw, -hh, -len, r, g, b, a);
        quad(vc, mat, hw, hh, 0, hw, -hh, 0, hw, -hh, -len, hw, hh, -len, r, g, b, a);
        quad(vc, mat, -hw, hh, 0, hw, hh, 0, hw, hh, -len, -hw, hh, -len, r, g, b, a);
        quad(vc, mat, hw, -hh, 0, -hw, -hh, 0, -hw, -hh, -len, hw, -hh, -len, r, g, b, a);
    }

    public static void renderSpeedsterTrail(
            PoseStack poseStack,
            MultiBufferSource buffers,
            UUID entityId,
            TrailModelDefinition trail,
            Vec3 cameraPos,
            long gameTick,
            float partialTick
    ) {
        Deque<TrailSample> samples = TRAIL_HISTORY.get(entityId);
        if (samples == null || samples.size() < 2) {
            return;
        }

        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE_TEX));
        poseStack.pushPose();
        poseStack.translate(-cameraPos.x, -cameraPos.y, -cameraPos.z);
        Matrix4f mat = poseStack.last().pose();

        int color = trail.getLightningColor();
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        int maxAge = Math.max(1, trail.getFade());
        int strands = Math.max(1, Math.min(6, trail.getLightningDensity()));
        float differ = Math.max(0.05f, trail.getLightningDiffer());

        TrailSample[] arr = samples.toArray(new TrailSample[0]);
        for (int s = 0; s < strands; s++) {
            double yOff = 0.25 + (s / (double) strands) * 1.3;
            for (int i = 0; i < arr.length - 1; i++) {
                TrailSample p0 = arr[i];
                TrailSample p1 = arr[i + 1];
                float age = (gameTick + partialTick - p0.tick()) / maxAge;
                float fadeAlpha = Math.max(0.0f, 1.0f - age) * trail.getLightningOpacity();
                if (fadeAlpha <= 0.02f) continue;

                int a = Math.max(1, Math.min(255, (int) (fadeAlpha * 230f)));
                double jitter0 = Math.sin(i * 3.7 + s * 2.1 + gameTick * 0.4) * differ * 0.4;
                double jitter1 = Math.sin((i + 1) * 3.7 + s * 2.1 + gameTick * 0.4) * differ * 0.4;

                float x0 = (float) (p0.pos().x + jitter0);
                float y0 = (float) (p0.pos().y + yOff);
                float z0 = (float) (p0.pos().z - jitter0);
                float x1 = (float) (p1.pos().x + jitter1);
                float y1 = (float) (p1.pos().y + yOff);
                float z1 = (float) (p1.pos().z - jitter1);

                float w = 0.03f;
                quad(vc, mat, x0, y0 - w, z0, x0, y0 + w, z0, x1, y1 + w, z1, x1, y1 - w, z1, r, g, b, a);
                quad(vc, mat, x0 - w, y0, z0, x0 + w, y0, z0, x1 + w, y1, z1, x1 - w, y1, z1, r, g, b, a);
            }
        }
        poseStack.popPose();
    }

    public static void renderForceFieldSphere(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int rgb,
            float alpha,
            float radius,
            int slices,
            int stacks
    ) {
        if (alpha <= 0.005f || radius <= 0.01f) return;

        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(WHITE_TEX));
        Matrix4f mat = poseStack.last().pose();
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        int a = Math.max(1, Math.min(255, (int) (alpha * 255f)));

        int lat = Math.max(6, Math.min(18, stacks));
        int lon = Math.max(8, Math.min(24, slices));

        for (int i = 0; i < lat; i++) {
            double theta0 = Math.PI * i / lat;
            double theta1 = Math.PI * (i + 1) / lat;
            for (int j = 0; j < lon; j++) {
                double phi0 = 2.0 * Math.PI * j / lon;
                double phi1 = 2.0 * Math.PI * (j + 1) / lon;

                float x00 = (float) (radius * Math.sin(theta0) * Math.cos(phi0));
                float y00 = (float) (radius * Math.cos(theta0));
                float z00 = (float) (radius * Math.sin(theta0) * Math.sin(phi0));

                float x10 = (float) (radius * Math.sin(theta1) * Math.cos(phi0));
                float y10 = (float) (radius * Math.cos(theta1));
                float z10 = (float) (radius * Math.sin(theta1) * Math.sin(phi0));

                float x11 = (float) (radius * Math.sin(theta1) * Math.cos(phi1));
                float y11 = (float) (radius * Math.cos(theta1));
                float z11 = (float) (radius * Math.sin(theta1) * Math.sin(phi1));

                float x01 = (float) (radius * Math.sin(theta0) * Math.cos(phi1));
                float y01 = (float) (radius * Math.cos(theta0));
                float z01 = (float) (radius * Math.sin(theta0) * Math.sin(phi1));

                quad(vc, mat, x00, y00, z00, x10, y10, z10, x11, y11, z11, x01, y01, z01, r, g, b, a);
            }
        }
    }

    private static void quad(
            VertexConsumer vc,
            Matrix4f mat,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            int r, int g, int b, int a
    ) {
        vc.vertex(mat, x0, y0, z0).color(r, g, b, a).uv(0f, 0f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0xF000F0).normal(0f, 1f, 0f).endVertex();
        vc.vertex(mat, x1, y1, z1).color(r, g, b, a).uv(0f, 1f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0xF000F0).normal(0f, 1f, 0f).endVertex();
        vc.vertex(mat, x2, y2, z2).color(r, g, b, a).uv(1f, 1f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0xF000F0).normal(0f, 1f, 0f).endVertex();
        vc.vertex(mat, x3, y3, z3).color(r, g, b, a).uv(1f, 0f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0xF000F0).normal(0f, 1f, 0f).endVertex();
    }
}
