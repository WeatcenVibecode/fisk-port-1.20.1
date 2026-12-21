package com.fiskmods.heroes.client.render.effect;

import com.fiskmods.heroes.client.pack.RenderScriptObjects;
import com.fiskmods.heroes.client.render.AdditiveVertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

import javax.annotation.Nullable;

/**
 * Renders curved retractable shields, blades, MK50 Crab Cannon shells, and pure emissive energy shields
 * using the exact hierarchical spine-and-sides tree from 1.7.10 {@code ModelRetractableShield}.
 *
 * <p>Because each side wing is a child transform of its spine segment, curving along both X (pitch/Z)
 * and Y (yaw/Y) wraps the clamshell petals smoothly around the forearm without tearing or clipping.</p>
 */
public final class ShieldEffectRenderer {
    private static final float PX = 1.0f / 16.0f;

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
        int center = large ? 5 : 1; // 1.7.10: this.center = centerArg - 1
        int widthPx = segments * 4 + 2;
        float texW = 32.0f;
        float texH = large ? 32.0f : 16.0f;
        while (texW < widthPx * 2) texW *= 2.0f;
        while (texH < rows * 2) texH *= 2.0f;

        float unfold = (float) Mth.clamp(call.unfold(), 0.0, 1.0);
        float curveXDeg = (float) call.curveX() / Math.max(1, rows - 2);
        float curveYDeg = (float) call.curveY() / Math.max(1, segments);

        poseStack.pushPose();
        // Exact 1.7.10 ModelRetractableShield orientation: NO extra YP(90) rotation!
        // The spine sits in the Y-Z plane with front faces pointing along +X.

        if (baseTex != null) {
            VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(baseTex));
            renderTreePass(poseStack, vc, segments, rows, center, widthPx, texW, texH, unfold, curveXDeg, curveYDeg, alpha, packedLight, 0.0f, true);
        }
        if (lightsTex != null) {
            // Pure emissive shields (e.g. MK50 cannon_inner, MK85 energy shield) use fullbright translucent
            // so cyan/gold hues don't clip to flat white against the bright sky like additive blending does.
            VertexConsumer lvc = (baseTex == null)
                    ? buffers.getBuffer(RenderType.entityTranslucent(lightsTex))
                    : AdditiveVertexConsumer.of(buffers, lightsTex);
            renderTreePass(poseStack, lvc, segments, rows, center, widthPx, texW, texH, unfold, curveXDeg, curveYDeg, alpha, 0xF000F0, 0.002f, baseTex == null);
        }
        poseStack.popPose();
    }

    private static void renderTreePass(
            PoseStack poseStack,
            VertexConsumer vc,
            int segments,
            int rows,
            int center,
            int widthPx,
            float texW,
            float texH,
            float unfold,
            float curveXDeg,
            float curveYDeg,
            float alpha,
            int light,
            float xBias,
            boolean doubleSided
    ) {
        int halfRows = rows - center;
        float[] fArr = new float[rows];
        for (int r = 0; r < rows; r++) {
            float raw = (r < center)
                    ? (unfold * halfRows - center + r + 1.0f)
                    : (unfold * halfRows - r + center);
            fArr[r] = Mth.clamp(raw, 0.0f, 1.0f);
        }

        // Render center spine segment and its side wings
        if (center >= 0 && center < rows) {
            poseStack.pushPose();
            renderSpineAndSides(poseStack, vc, center, center, segments, widthPx, texW, texH, fArr[center], curveYDeg, alpha, light, xBias, doubleSided);
            poseStack.popPose();
        }

        // Traverse UP from center-1 down to 0 (matching 1.7.10 spine[r].addChild(spine[r-1]))
        poseStack.pushPose();
        for (int r = center - 1; r >= 0; r--) {
            float f = fArr[r];
            float yOff = (-2.0f * f) + (r == center - 1 ? 2.0f : 0.0f);
            poseStack.translate(0.0f, yOff * PX, 0.0f);
            if (r != center - 1) {
                poseStack.mulPose(Axis.ZP.rotationDegrees(curveXDeg * f));
            }
            renderSpineAndSides(poseStack, vc, r, center, segments, widthPx, texW, texH, f, curveYDeg, alpha, light, xBias, doubleSided);
        }
        poseStack.popPose();

        // Traverse DOWN from center+1 up to rows-1 (matching 1.7.10 spine[r-1].addChild(spine[r]))
        poseStack.pushPose();
        for (int r = center + 1; r < rows; r++) {
            float f = fArr[r];
            float yOff = 2.0f * f;
            poseStack.translate(0.0f, yOff * PX, 0.0f);
            poseStack.mulPose(Axis.ZP.rotationDegrees(-curveXDeg * f));
            renderSpineAndSides(poseStack, vc, r, center, segments, widthPx, texW, texH, f, curveYDeg, alpha, light, xBias, doubleSided);
        }
        poseStack.popPose();
    }

    private static void renderSpineAndSides(
            PoseStack poseStack,
            VertexConsumer vc,
            int r,
            int center,
            int segments,
            int widthPx,
            float texW,
            float texH,
            float f,
            float curveYDeg,
            float alpha,
            int light,
            float xBias,
            boolean doubleSided
    ) {
        float yTopPx = (r < center) ? -2.0f : 0.0f;
        float invF = 1.0f - f;
        int spineU = segments * 2;
        int vPx = r * 2;

        // Draw spine box (z: -1..1 px, y: yTopPx..yTopPx+2 px)
        drawShieldCell(vc, poseStack.last().pose(), xBias, yTopPx, -1.0f, 2.0f, 2.0f, spineU, vPx, widthPx, texW, texH, alpha, light, doubleSided);

        // Draw left (side=0, sideSign=-1) and right (side=1, sideSign=+1) wing chains hierarchically
        for (int side = 0; side < 2; side++) {
            int sideSign = side * 2 - 1;
            poseStack.pushPose();
            for (int s = 0; s < segments; s++) {
                float zOff = (s == 0 ? sideSign : 0.0f) - (2.0f * sideSign * f);
                float xOff = 0.1f * invF;
                poseStack.translate(xOff * PX, 0.0f, zOff * PX);
                poseStack.mulPose(Axis.YP.rotationDegrees(-curveYDeg * sideSign * f));

                float zStartPx = -side * 2.0f;
                int uPx = segments * 2 + sideSign * (s + 1) * 2;
                drawShieldCell(vc, poseStack.last().pose(), xBias, yTopPx, zStartPx, 2.0f, 2.0f, uPx, vPx, widthPx, texW, texH, alpha, light, doubleSided);
            }
            poseStack.popPose();
        }
    }

    private static void drawShieldCell(
            VertexConsumer vc,
            Matrix4f mat,
            float xBias,
            float yPx,
            float zPx,
            float wPx,
            float hPx,
            int uPx,
            int vPx,
            int widthPx,
            float texW,
            float texH,
            float alpha,
            int light,
            boolean doubleSided
    ) {
        float halfT = doubleSided ? 0.0005f : 0.0f; // 1.7.10 cells are flat; a visible offset opens seams between bent segments
        float xF = halfT + xBias;
        float xB = -halfT - xBias;
        float y0 = yPx * PX;
        float y1 = (yPx + hPx) * PX;
        float z0 = zPx * PX;
        float z1 = (zPx + wPx) * PX;

        // Front face (facing +X in local space)
        float u0 = uPx / texW;
        float u1 = (uPx + wPx) / texW;
        float v0 = vPx / texH;
        float v1 = (vPx + hPx) / texH;
        EffectRenderUtil.drawTexturedQuad(vc, mat,
                xF, y0, z1,
                xF, y1, z1,
                xF, y1, z0,
                xF, y0, z0,
                u0, v0, u1, v1, 1f, 1f, 1f, alpha, light);

        // Back face (facing -X in local space, shifted by +widthPx in texture atlas matching 1.7.10)
        if (doubleSided) {
            float bu0 = (uPx + widthPx) / texW;
            float bu1 = (uPx + widthPx + wPx) / texW;
            EffectRenderUtil.drawTexturedQuad(vc, mat,
                    xB, y0, z0,
                    xB, y1, z0,
                    xB, y1, z1,
                    xB, y0, z1,
                    bu1, v0, bu0, v1, 1f, 1f, 1f, alpha, light);
        }
    }
}
