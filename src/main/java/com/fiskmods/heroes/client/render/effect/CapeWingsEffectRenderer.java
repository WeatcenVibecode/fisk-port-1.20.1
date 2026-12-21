package com.fiskmods.heroes.client.render.effect;

import com.fiskmods.heroes.client.model.MeshDefinition;
import com.fiskmods.heroes.client.pack.RenderEntityProxy;
import com.fiskmods.heroes.client.pack.RenderScriptObjects;
import com.fiskmods.heroes.client.render.AdditiveVertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

import javax.annotation.Nullable;

/**
 * Renders dynamic double-sided capes and unfolding wings / wingsuits
 * (corresponding to 1.7.10 HeroEffectCape, HeroEffectWings, HeroEffectWingsuit).
 */
public final class CapeWingsEffectRenderer {
    private static float smoothedMotion = 0.0f;

    private CapeWingsEffectRenderer() {}

    public static void renderCapeEffect(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            @Nullable ResourceLocation baseTex,
            @Nullable ResourceLocation lightsTex,
            RenderScriptObjects.EffectDrawCall call,
            RenderEntityProxy entityProxy,
            float alpha
    ) {
        if (baseTex == null && lightsTex == null) {
            baseTex = EffectRenderUtil.WHITE_TEX;
        }
        int widthPx = Math.max(2, (int) Math.round(call.width() > 1.0 ? call.width() : 10.0));
        int lenPx = Math.max(8, (int) Math.round(call.length() > 1.0 ? call.length() : 24.0));
        float uWidth = widthPx / 64.0f;
        float vHeight = lenPx / 32.0f;

        poseStack.pushPose();
        // Smooth motion magnitude across frames so idle <-> walk transitions are fluid and never snap
        float rawMotion = (float) entityProxy.motionInterpolated().length();
        smoothedMotion += (rawMotion - smoothedMotion) * 0.10f;
        float smoothMotion = smoothedMotion;

        // Keep the cape flush against the shoulders (no Z push-away), lifting it UP smoothly via tilt angle
        // when moving so swinging arms and legs never clip through.
        float walkLift = Math.min(48.0f, smoothMotion * 210.0f);
        float tiltDeg = 6.0f + Math.max(walkLift, Math.min(72.0f, smoothMotion * 115.0f));
        poseStack.translate(0.0f, -0.02f, 0.165f);
        poseStack.mulPose(Axis.XP.rotationDegrees(tiltDeg));
        Matrix4f mat = poseStack.last().pose();

        MeshDefinition.EvaluatedGrid grid = (call.mesh() != null && call.mesh().definition != null)
                ? call.mesh().definition.evaluate(entityProxy, call.mesh().lastData, widthPx, lenPx)
                : null;

        if (baseTex != null) {
            VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(baseTex));
            drawCapePass(vc, mat, grid, widthPx, lenPx, uWidth, vHeight, alpha, packedLight, 0.0f);
        }
        if (lightsTex != null) {
            VertexConsumer lvc = AdditiveVertexConsumer.of(buffers, lightsTex);
            drawCapePass(lvc, mat, grid, widthPx, lenPx, uWidth, vHeight, alpha, 0xF000F0, 0.001f);
        }
        poseStack.popPose();
    }

    private static void drawCapePass(
            VertexConsumer vc,
            Matrix4f mat,
            @Nullable MeshDefinition.EvaluatedGrid grid,
            int widthPx,
            int lenPx,
            float uWidth,
            float vHeight,
            float alpha,
            int light,
            float zBias
    ) {
        if (grid != null) {
            MeshDefinition.MeshVertex[][] verts = grid.vertices();
            for (int r = 0; r < grid.rows(); r++) {
                float v0 = vHeight * ((float) r / grid.rows());
                float v1 = vHeight * ((float) (r + 1) / grid.rows());
                for (int c = 0; c < grid.cols(); c++) {
                    float u0 = uWidth * ((float) c / grid.cols());
                    float u1 = uWidth * ((float) (c + 1) / grid.cols());
                    MeshDefinition.MeshVertex a = verts[r][c];
                    MeshDefinition.MeshVertex b = verts[r + 1][c];
                    MeshDefinition.MeshVertex d = verts[r + 1][c + 1];
                    MeshDefinition.MeshVertex e = verts[r][c + 1];

                    float ax = (float) -a.vertX, ay = (float) a.vertY, az = (float) a.vertZ;
                    float bx = (float) -b.vertX, by = (float) b.vertY, bz = (float) b.vertZ;
                    float dx = (float) -d.vertX, dy = (float) d.vertY, dz = (float) d.vertZ;
                    float ex = (float) -e.vertX, ey = (float) e.vertY, ez = (float) e.vertZ;

                    // Front face [0..uWidth]
                    EffectRenderUtil.drawTexturedQuad(vc, mat,
                            ax, ay, az - zBias,
                            bx, by, bz - zBias,
                            dx, dy, dz - zBias,
                            ex, ey, ez - zBias,
                            u0, v0, u1, v1, 1f, 1f, 1f, alpha, light);
                    // Back face [uWidth..2*uWidth] with reversed winding
                    EffectRenderUtil.drawTexturedQuad(vc, mat,
                            ex, ey, ez + zBias,
                            dx, dy, dz + zBias,
                            bx, by, bz + zBias,
                            ax, ay, az + zBias,
                            u0 + uWidth, v0, u1 + uWidth, v1, 1f, 1f, 1f, alpha, light);
                }
            }
        } else {
            float hw = widthPx / 32.0f;
            float hl = lenPx / 16.0f;
            EffectRenderUtil.drawTexturedQuad(vc, mat,
                    -hw, 0f, -zBias,
                    -hw, hl, -zBias,
                    hw, hl, -zBias,
                    hw, 0f, -zBias,
                    0f, 0f, uWidth, vHeight, 1f, 1f, 1f, alpha, light);
            EffectRenderUtil.drawTexturedQuad(vc, mat,
                    hw, 0f, zBias,
                    hw, hl, zBias,
                    -hw, hl, zBias,
                    -hw, 0f, zBias,
                    uWidth, 0f, uWidth * 2f, vHeight, 1f, 1f, 1f, alpha, light);
        }
    }

    public static void renderWingsEffect(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            @Nullable ResourceLocation baseTex,
            @Nullable ResourceLocation lightsTex,
            RenderScriptObjects.EffectDrawCall call,
            float alpha,
            boolean isWingsuit
    ) {
        float unfold = (float) Math.max(0.0, Math.min(1.0, call.unfold()));
        float span = (isWingsuit ? 0.45f : 1.4f) * unfold;
        float height = isWingsuit ? 0.45f : 0.85f;
        ResourceLocation tex = baseTex != null ? baseTex : EffectRenderUtil.WHITE_TEX;

        for (int side : new int[]{-1, 1}) {
            poseStack.pushPose();
            if (isWingsuit) {
                poseStack.translate(side * 0.25f, 0.14f, 0.0f);
                poseStack.mulPose(Axis.YP.rotationDegrees(side * 8.0f));
            } else {
                poseStack.translate(side * 0.12f, 0.1f, 0.16f);
                poseStack.mulPose(Axis.YP.rotationDegrees(side * (15f - 10f * unfold)));
            }
            Matrix4f mat = poseStack.last().pose();
            float zOff = isWingsuit ? 0.0f : 0.12f;
            float zBot = isWingsuit ? 0.0f : 0.08f;

            VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(tex));
            EffectRenderUtil.drawTexturedQuad(vc, mat,
                    0f, 0f, 0f,
                    0f, height, 0f,
                    side * span, height * 0.9f, zOff,
                    side * span, -0.05f, zBot,
                    0f, 0f, 1f, 1f, 1f, 1f, 1f, alpha, packedLight);
            // Reverse winding for back face
            EffectRenderUtil.drawTexturedQuad(vc, mat,
                    side * span, -0.05f, zBot,
                    side * span, height * 0.9f, zOff,
                    0f, height, 0f,
                    0f, 0f, 0f,
                    1f, 0f, 0f, 1f, 1f, 1f, 1f, alpha, packedLight);

            if (lightsTex != null) {
                VertexConsumer lvc = AdditiveVertexConsumer.of(buffers, lightsTex);
                EffectRenderUtil.drawTexturedQuad(lvc, mat,
                        0f, 0f, 0.002f,
                        0f, height, 0.002f,
                        side * span, height * 0.9f, zOff + 0.002f,
                        side * span, -0.05f, zBot + 0.002f,
                        0f, 0f, 1f, 1f, 1f, 1f, 1f, alpha, 0xF000F0);
                EffectRenderUtil.drawTexturedQuad(lvc, mat,
                        side * span, -0.05f, zBot - 0.002f,
                        side * span, height * 0.9f, zOff - 0.002f,
                        0f, height, -0.002f,
                        0f, 0f, -0.002f,
                        1f, 0f, 0f, 1f, 1f, 1f, 1f, alpha, 0xF000F0);
            }
            poseStack.popPose();
        }
    }
}
