package com.fiskmods.heroes.client.render.effect;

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
 * Renders curved retractable shields, blades, MK50 Crab Cannon shells, and pure emissive energy shields
 * (corresponding to 1.7.10 HeroEffectShield / ModelRetractableShield).
 */
public final class ShieldEffectRenderer {
    private ShieldEffectRenderer() {}

    public static void renderShieldEffect(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            @Nullable ResourceLocation baseTex,
            @Nullable ResourceLocation lightsTex,
            RenderScriptObjects.EffectDrawCall call,
            float alpha
    ) {
        if (baseTex == null && lightsTex == null) {
            return;
        }
        boolean large = call.large();
        int segments = large ? 3 : 2;
        int rows = large ? 11 : 6;
        int centerRow = large ? 5 : 1;
        int cols = segments * 2 + 1;
        float texW = 32.0f;
        float texH = large ? 32.0f : 16.0f;
        float unfold = (float) Math.max(0.0, Math.min(1.0, call.unfold()));
        float cell = (2.0f / 16.0f) * unfold;

        double stepRadX = Math.toRadians(call.curveX() * unfold) / Math.max(1, rows - 2);
        double stepRadY = Math.toRadians(call.curveY() * unfold) / Math.max(1, segments);

        float[] rowY = new float[rows + 1];
        float[] rowZ = new float[rows + 1];
        float curY = -cell * 0.5f;
        float curZ = 0.0f;
        double pitch = 0.0;
        rowY[centerRow] = curY;
        rowZ[centerRow] = curZ;
        // Match 1.7.10 ModelRetractableShield: both positive curveX and positive curveY
        // bend toward +X in world space (which is local +Z before the YP(90) rotation below).
        for (int r = centerRow - 1; r >= 0; r--) {
            pitch -= stepRadX;
            curY -= (float) (cell * Math.cos(pitch));
            curZ -= (float) (cell * Math.sin(pitch));
            rowY[r] = curY;
            rowZ[r] = curZ;
        }
        curY = -cell * 0.5f;
        curZ = 0.0f;
        pitch = 0.0;
        for (int r = centerRow; r < rows; r++) {
            if (r > centerRow) {
                pitch += stepRadX;
            }
            curY += (float) (cell * Math.cos(pitch));
            curZ += (float) (cell * Math.sin(pitch));
            rowY[r + 1] = curY;
            rowZ[r + 1] = curZ;
        }

        float[] colX = new float[cols + 1];
        float[] colZ = new float[cols + 1];
        colX[segments] = -cell * 0.5f;
        colZ[segments] = 0.0f;
        colX[segments + 1] = cell * 0.5f;
        colZ[segments + 1] = 0.0f;

        float lx = colX[segments];
        float lz = 0.0f;
        double yawL = 0.0;
        for (int c = segments - 1; c >= 0; c--) {
            yawL += stepRadY;
            lx -= (float) (cell * Math.cos(yawL));
            lz += (float) (cell * Math.sin(yawL));
            colX[c] = lx;
            colZ[c] = lz;
        }
        float rx = colX[segments + 1];
        float rz = 0.0f;
        double yawR = 0.0;
        for (int c = segments + 2; c <= cols; c++) {
            yawR += stepRadY;
            rx += (float) (cell * Math.cos(yawR));
            rz += (float) (cell * Math.sin(yawR));
            colX[c] = rx;
            colZ[c] = rz;
        }

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(90.0f));
        Matrix4f mat = poseStack.last().pose();

        if (baseTex != null) {
            VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(baseTex));
            drawCurvedShieldGrid(vc, mat, rows, cols, texW, texH, rowY, rowZ, colX, colZ, alpha, packedLight, 0.0f, true);
        }
        if (lightsTex != null) {
            // Pure emissive shields (e.g. MK50 cannon_inner, MK85 energy shield) use fullbright translucent
            // so cyan/gold hues don't clip to flat white against the bright sky like additive blending does.
            VertexConsumer lvc = (baseTex == null)
                    ? buffers.getBuffer(RenderType.entityTranslucent(lightsTex))
                    : AdditiveVertexConsumer.of(buffers, lightsTex);
            drawCurvedShieldGrid(lvc, mat, rows, cols, texW, texH, rowY, rowZ, colX, colZ, alpha, 0xF000F0, 0.001f, baseTex == null);
        }
        poseStack.popPose();
    }

    private static void drawCurvedShieldGrid(
            VertexConsumer vc,
            Matrix4f mat,
            int rows,
            int cols,
            float texW,
            float texH,
            float[] rowY,
            float[] rowZ,
            float[] colX,
            float[] colZ,
            float alpha,
            int light,
            float zBias,
            boolean doubleSided
    ) {
        // Give curved shields a slight physical thickness (matching 1.7.10 ModelRetractableShield 3D boxes)
        float halfT = doubleSided ? 0.014f : 0.0f;
        for (int r = 0; r < rows; r++) {
            float v0 = (r * 2.0f) / texH;
            float v1 = ((r + 1) * 2.0f) / texH;
            for (int c = 0; c < cols; c++) {
                float u0 = (c * 2.0f) / texW;
                float u1 = ((c + 1) * 2.0f) / texW;

                float x0 = colX[c];
                float x1 = colX[c + 1];
                float y0 = rowY[r];
                float y1 = rowY[r + 1];
                float z00 = rowZ[r] + colZ[c] + zBias;
                float z10 = rowZ[r + 1] + colZ[c] + zBias;
                float z11 = rowZ[r + 1] + colZ[c + 1] + zBias;
                float z01 = rowZ[r] + colZ[c + 1] + zBias;

                EffectRenderUtil.drawTexturedQuad(vc, mat, x0, y0, z00 + halfT, x0, y1, z10 + halfT, x1, y1, z11 + halfT, x1, y0, z01 + halfT, u0, v0, u1, v1, 1f, 1f, 1f, alpha, light);
                if (doubleSided) {
                    EffectRenderUtil.drawTexturedQuad(vc, mat, x1, y0, z01 - halfT, x1, y1, z11 - halfT, x0, y1, z10 - halfT, x0, y0, z00 - halfT, u1, v0, u0, v1, 1f, 1f, 1f, alpha, light);
                }
            }
        }
    }
}
