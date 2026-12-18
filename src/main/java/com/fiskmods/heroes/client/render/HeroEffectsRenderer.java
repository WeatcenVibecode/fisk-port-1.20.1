package com.fiskmods.heroes.client.render;

import com.fiskmods.fsk.FskEvalContext;
import com.fiskmods.heroes.client.animation.HeroPoseEvaluator;
import com.fiskmods.heroes.client.model.MeshDefinition;
import com.fiskmods.heroes.client.model.ShapeModelDefinition;
import com.fiskmods.heroes.client.model.TabulaModel;
import com.fiskmods.heroes.client.pack.HeroRenderer;
import com.fiskmods.heroes.client.pack.RenderEntityProxy;
import com.fiskmods.heroes.client.pack.RenderScriptObjects;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Renders FiskHeroes script-driven 3D armor attachments: Tabula models, dynamic capes, wings,
 * shields/blades, booster flames, shapes (mandalas/glyphs), and armor overlays.
 */
public final class HeroEffectsRenderer {
    private static final ResourceLocation WHITE_TEX = new ResourceLocation("minecraft", "textures/misc/white.png");
    private static final Map<TabulaModel, TabulaModel.BakedTabulaModel> BAKED_CACHE = new WeakHashMap<>();

    private HeroEffectsRenderer() {}

    public static void renderEffects(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            @javax.annotation.Nullable HumanoidModel<?> model,
            HeroRenderer heroRenderer,
            RenderEntityProxy entityProxy,
            String renderLayer,
            boolean isFirstPersonArm,
            float timeTicks
    ) {
        List<RenderScriptObjects.EffectDrawCall> calls = heroRenderer.renderEffects(entityProxy, renderLayer, isFirstPersonArm);
        for (RenderScriptObjects.EffectDrawCall call : calls) {
            renderSingleEffect(poseStack, buffers, packedLight, model, heroRenderer, entityProxy, call, timeTicks, false);
            if (call.mirror()) {
                renderSingleEffect(poseStack, buffers, packedLight, model, heroRenderer, entityProxy, call, timeTicks, true);
            }
        }
    }

    private static void renderSingleEffect(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            HumanoidModel<?> model,
            HeroRenderer heroRenderer,
            RenderEntityProxy entityProxy,
            RenderScriptObjects.EffectDrawCall call,
            float timeTicks,
            boolean mirroredPass
    ) {
        if (call.opacity() <= 0.005 || call.unfold() <= 0.005 || call.progress() <= 0.005) {
            return;
        }

        poseStack.pushPose();
        if (!call.ignoreAnchor() && model != null) {
            String anchorName = mirroredPass ? mirrorAnchor(call.anchor()) : call.anchor();
            ModelPart anchorPart = resolveAnchorPart(model, anchorName);
            if (anchorPart != null) {
                anchorPart.translateAndRotate(poseStack);
            }
        }

        float xSign = mirroredPass ? 1.0f : -1.0f;
        float rotSign = mirroredPass ? -1.0f : 1.0f;
        poseStack.translate(call.offsetX() * xSign / 16.0f, call.offsetY() / 16.0f, call.offsetZ() / 16.0f);
        if (call.rotX() != 0 || call.rotY() != 0 || call.rotZ() != 0) {
            poseStack.mulPose(Axis.XP.rotationDegrees((float) call.rotX()));
            poseStack.mulPose(Axis.YP.rotationDegrees((float) call.rotY() * rotSign));
            poseStack.mulPose(Axis.ZP.rotationDegrees((float) call.rotZ() * rotSign));
        }
        float sx = (float) (call.scaleX() == 0.0 ? 1.0 : call.scaleX()) * (mirroredPass ? -1.0f : 1.0f);
        float sy = (float) (call.scaleY() == 0.0 ? 1.0 : call.scaleY());
        float sz = (float) (call.scaleZ() == 0.0 ? 1.0 : call.scaleZ());
        if (sx != 1.0f || sy != 1.0f || sz != 1.0f) {
            poseStack.scale(sx, sy, sz);
        }

        ResourceLocation baseTex = heroRenderer.resolveTextureKey(call.baseTextureKey());
        if (baseTex != null) {
            baseTex = DynamicTxTextureManager.resolve(baseTex, entityProxy);
        }
        ResourceLocation lightsTex = heroRenderer.resolveTextureKey(call.lightsTextureKey());
        if (lightsTex != null) {
            lightsTex = DynamicTxTextureManager.resolve(lightsTex, entityProxy);
        }
        float alpha = (float) Math.max(0.0, Math.min(1.0, call.opacity()));

        switch (call.type()) {
            case "fiskheroes:model" -> renderTabulaEffect(poseStack, buffers, packedLight, baseTex, lightsTex, call, entityProxy, alpha);
            case "fiskheroes:cape" -> renderCapeEffect(poseStack, buffers, packedLight, baseTex, call, entityProxy, alpha);
            case "fiskheroes:wings", "fiskheroes:wingsuit" -> renderWingsEffect(poseStack, buffers, packedLight, baseTex, lightsTex, call, alpha);
            case "fiskheroes:shield" -> renderShieldEffect(poseStack, buffers, packedLight, baseTex, lightsTex, call, alpha);
            case "fiskheroes:opening_mask", "fiskheroes:ears", "fiskheroes:antennae" ->
                    renderPanelEffect(poseStack, buffers, packedLight, baseTex, lightsTex, call, alpha);
            case "fiskheroes:booster" -> renderBoosterEffect(poseStack, buffers, call, timeTicks, alpha);
            case "fiskheroes:lines" -> renderShapeLinesEffect(poseStack, buffers, call, alpha);
            case "fiskheroes:overlay", "fiskheroes:glowerlay", "fiskheroes:arm_overlay", "fiskheroes:chest" ->
                    renderOverlayPass(poseStack, buffers, packedLight, model, baseTex, lightsTex, alpha);
            default -> {
                // Other auxiliary effects (metal_heat, vibration) handled cleanly
            }
        }

        poseStack.popPose();
    }

    private static void renderTabulaEffect(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            @Nullable ResourceLocation baseTex,
            @Nullable ResourceLocation lightsTex,
            RenderScriptObjects.EffectDrawCall call,
            RenderEntityProxy entityProxy,
            float alpha
    ) {
        if (call.model() == null || call.model().definition == null) {
            return;
        }
        TabulaModel.BakedTabulaModel baked = BAKED_CACHE.computeIfAbsent(call.model().definition, TabulaModel::bake);
        baked.resetPoses();

        if (!call.animations().isEmpty()) {
            FskEvalContext ctx = new FskEvalContext();
            HeroPoseEvaluator.evaluateAnimations(List.copyOf(call.animations()), entityProxy, ctx);
            HeroPoseEvaluator.applyToNamedParts(ctx, baked.getPartsByName());
        }

        if (baseTex != null) {
            VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(baseTex));
            baked.getRoot().render(poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, alpha);
        }
        if (lightsTex != null) {
            VertexConsumer vc = buffers.getBuffer(RenderType.eyes(lightsTex));
            baked.getRoot().render(poseStack, vc, 0xF000F0, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, alpha);
        }
    }

    private static void renderCapeEffect(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            @Nullable ResourceLocation baseTex,
            RenderScriptObjects.EffectDrawCall call,
            RenderEntityProxy entityProxy,
            float alpha
    ) {
        ResourceLocation tex = baseTex != null ? baseTex : WHITE_TEX;
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(tex));
        Matrix4f mat = poseStack.last().pose();

        int widthPx = 10;
        int lenPx = Math.max(8, (int) Math.round(call.length()));
        if (call.mesh() != null && call.mesh().definition != null) {
            MeshDefinition.EvaluatedGrid grid = call.mesh().definition.evaluate(entityProxy, call.mesh().lastData, widthPx, lenPx);
            MeshDefinition.MeshVertex[][] verts = grid.vertices();
            for (int r = 0; r < grid.rows(); r++) {
                float v0 = (float) r / grid.rows();
                float v1 = (float) (r + 1) / grid.rows();
                for (int c = 0; c < grid.cols(); c++) {
                    float u0 = (float) c / grid.cols();
                    float u1 = (float) (c + 1) / grid.cols();
                    MeshDefinition.MeshVertex a = verts[r][c];
                    MeshDefinition.MeshVertex b = verts[r + 1][c];
                    MeshDefinition.MeshVertex d = verts[r + 1][c + 1];
                    MeshDefinition.MeshVertex e = verts[r][c + 1];
                    drawTexturedQuad(vc, mat,
                            (float) a.vertX / 16f, (float) a.vertY / 16f, (float) (a.vertZ / 16f + 0.14),
                            (float) b.vertX / 16f, (float) b.vertY / 16f, (float) (b.vertZ / 16f + 0.14),
                            (float) d.vertX / 16f, (float) d.vertY / 16f, (float) (d.vertZ / 16f + 0.14),
                            (float) e.vertX / 16f, (float) e.vertY / 16f, (float) (e.vertZ / 16f + 0.14),
                            u0, v0, u1, v1, 1f, 1f, 1f, alpha, packedLight);
                }
            }
        } else {
            float hw = 5.0f / 16.0f;
            float hl = lenPx / 16.0f;
            drawTexturedQuad(vc, mat, -hw, 0f, 0.14f, -hw, hl, 0.18f, hw, hl, 0.18f, hw, 0f, 0.14f,
                    0f, 0f, 1f, 1f, 1f, 1f, 1f, alpha, packedLight);
        }
    }

    private static void renderWingsEffect(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            @Nullable ResourceLocation baseTex,
            @Nullable ResourceLocation lightsTex,
            RenderScriptObjects.EffectDrawCall call,
            float alpha
    ) {
        float unfold = (float) Math.max(0.0, Math.min(1.0, call.unfold()));
        float span = 1.4f * unfold;
        float height = 0.85f;
        ResourceLocation tex = baseTex != null ? baseTex : WHITE_TEX;

        for (int side : new int[]{-1, 1}) {
            poseStack.pushPose();
            poseStack.translate(side * 0.12f, 0.1f, 0.16f);
            poseStack.mulPose(Axis.YP.rotationDegrees(side * (15f - 10f * unfold)));
            Matrix4f mat = poseStack.last().pose();
            VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(tex));
            drawTexturedQuad(vc, mat,
                    0f, 0f, 0f,
                    0f, height, 0f,
                    side * span, height * 0.9f, 0.12f,
                    side * span, -0.05f, 0.08f,
                    0f, 0f, 1f, 1f, 1f, 1f, 1f, alpha, packedLight);
            if (lightsTex != null) {
                VertexConsumer lvc = buffers.getBuffer(RenderType.eyes(lightsTex));
                drawTexturedQuad(lvc, mat,
                        0f, 0f, 0.002f,
                        0f, height, 0.002f,
                        side * span, height * 0.9f, 0.122f,
                        side * span, -0.05f, 0.082f,
                        0f, 0f, 1f, 1f, 1f, 1f, 1f, alpha, 0xF000F0);
            }
            poseStack.popPose();
        }
    }

    private static void renderShieldEffect(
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

        double stepRadX = Math.toRadians(call.curveX() * unfold) / rows;
        double stepRadY = Math.toRadians(call.curveY() * unfold) / Math.max(1, segments);

        float[] rowY = new float[rows + 1];
        float[] rowZ = new float[rows + 1];
        // Build vertical spine outward from centerRow
        float curY = -cell * 0.5f;
        float curZ = 0.0f;
        double pitch = 0.0;
        rowY[centerRow] = curY;
        rowZ[centerRow] = curZ;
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
        // Build horizontal wings outward from center spine column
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
            lz -= (float) (cell * Math.sin(yawL));
            colX[c] = lx;
            colZ[c] = lz;
        }
        float rx = colX[segments + 1];
        float rz = 0.0f;
        double yawR = 0.0;
        for (int c = segments + 2; c <= cols; c++) {
            yawR += stepRadY;
            rx += (float) (cell * Math.cos(yawR));
            rz -= (float) (cell * Math.sin(yawR));
            colX[c] = rx;
            colZ[c] = rz;
        }

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(90.0f));
        Matrix4f mat = poseStack.last().pose();

        if (baseTex != null) {
            VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(baseTex));
            drawCurvedShieldGrid(vc, mat, rows, cols, texW, texH, rowY, rowZ, colX, colZ, alpha, packedLight, 0.0f);
        }
        if (lightsTex != null) {
            VertexConsumer lvc = buffers.getBuffer(RenderType.eyes(lightsTex));
            drawCurvedShieldGrid(lvc, mat, rows, cols, texW, texH, rowY, rowZ, colX, colZ, alpha, 0xF000F0, 0.001f);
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
            float zBias
    ) {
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

                // Front and back faces so shields/blades/backpacks never vanish from behind
                drawTexturedQuad(vc, mat, x0, y0, z00, x0, y1, z10, x1, y1, z11, x1, y0, z01, u0, v0, u1, v1, 1f, 1f, 1f, alpha, light);
                drawTexturedQuad(vc, mat, x1, y0, z01, x1, y1, z11, x0, y1, z10, x0, y0, z00, u1, v0, u0, v1, 1f, 1f, 1f, alpha, light);
            }
        }
    }

    private static void renderPanelEffect(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            @Nullable ResourceLocation baseTex,
            @Nullable ResourceLocation lightsTex,
            RenderScriptObjects.EffectDrawCall call,
            float alpha
    ) {
        float w = (float) (call.large() ? 0.55f : 0.35f) * (float) call.unfold();
        float h = (float) (call.large() ? 0.55f : 0.35f) * (float) call.unfold();
        Matrix4f mat = poseStack.last().pose();
        if (baseTex != null) {
            VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(baseTex));
            drawTexturedQuad(vc, mat, -w * 0.5f, -h * 0.5f, 0f, -w * 0.5f, h * 0.5f, 0f, w * 0.5f, h * 0.5f, 0f, w * 0.5f, -h * 0.5f, 0f,
                    0f, 0f, 1f, 1f, 1f, 1f, 1f, alpha, packedLight);
        }
        if (lightsTex != null) {
            VertexConsumer vc = buffers.getBuffer(RenderType.eyes(lightsTex));
            drawTexturedQuad(vc, mat, -w * 0.5f, -h * 0.5f, 0.002f, -w * 0.5f, h * 0.5f, 0.002f, w * 0.5f, h * 0.5f, 0.002f, w * 0.5f, -h * 0.5f, 0.002f,
                    0f, 0f, 1f, 1f, 1f, 1f, 1f, alpha, 0xF000F0);
        }
    }

    private static void renderBoosterEffect(
            PoseStack poseStack,
            MultiBufferSource buffers,
            RenderScriptObjects.EffectDrawCall call,
            float timeTicks,
            float alpha
    ) {
        float prog = (float) Math.max(0.0, Math.min(1.0, call.progress()));
        if (prog <= 0.01f) return;
        float w = (float) Math.max(0.04f, call.width() * 0.04f * prog);
        float h = (float) Math.max(0.08f, call.height() * 0.06f * prog * (0.9f + 0.1f * Math.sin(timeTicks * 0.9f)));
        poseStack.pushPose();
        poseStack.mulPose(Axis.XP.rotationDegrees(90.0f));
        BeamTrailRenderer.renderBeam(poseStack, buffers, null, call.colorRgb(), h, w * 12f, w * 12f, timeTicks);
        poseStack.popPose();
    }

    private static void renderShapeLinesEffect(
            PoseStack poseStack,
            MultiBufferSource buffers,
            RenderScriptObjects.EffectDrawCall call,
            float alpha
    ) {
        if (call.shape() == null || call.shape().definition == null) return;
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE_TEX));
        Matrix4f mat = poseStack.last().pose();
        int rgb = call.colorRgb();
        float r = ((rgb >> 16) & 0xFF) / 255f;
        float g = ((rgb >> 8) & 0xFF) / 255f;
        float b = (rgb & 0xFF) / 255f;
        float prog = (float) call.progress();

        for (ShapeModelDefinition.ShapeEntry entry : call.shape().definition.getShapes()) {
            int sides = Math.max(3, entry.sides());
            float rad = entry.radius() * prog * 0.5f;
            float thick = 0.015f;
            for (int i = 0; i < sides; i++) {
                double a0 = 2.0 * Math.PI * i / sides;
                double a1 = 2.0 * Math.PI * (i + 1) / sides;
                float x0 = (float) (Math.cos(a0) * rad);
                float y0 = (float) (Math.sin(a0) * rad);
                float x1 = (float) (Math.cos(a1) * rad);
                float y1 = (float) (Math.sin(a1) * rad);
                drawTexturedQuad(vc, mat,
                        x0, y0, -thick,
                        x0, y0, thick,
                        x1, y1, thick,
                        x1, y1, -thick,
                        0f, 0f, 1f, 1f, r, g, b, alpha, 0xF000F0);
            }
        }
    }

    private static void renderOverlayPass(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            @javax.annotation.Nullable HumanoidModel<?> model,
            @Nullable ResourceLocation baseTex,
            @Nullable ResourceLocation lightsTex,
            float alpha
    ) {
        if (model == null) {
            return;
        }
        if (baseTex != null) {
            VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(baseTex));
            model.renderToBuffer(poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, alpha);
        }
        if (lightsTex != null) {
            VertexConsumer vc = buffers.getBuffer(RenderType.eyes(lightsTex));
            model.renderToBuffer(poseStack, vc, 0xF000F0, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, alpha);
        }
    }

    private static String mirrorAnchor(String anchor) {
        return switch (anchor) {
            case "rightArm" -> "leftArm";
            case "leftArm" -> "rightArm";
            case "rightLeg" -> "leftLeg";
            case "leftLeg" -> "rightLeg";
            default -> anchor;
        };
    }

    @Nullable
    public static ModelPart resolveAnchorPart(@Nullable HumanoidModel<?> model, String anchor) {
        if (model == null) return null;
        return switch (anchor) {
            case "head" -> model.head;
            case "body" -> model.body;
            case "rightArm" -> model.rightArm;
            case "leftArm" -> model.leftArm;
            case "rightLeg" -> model.rightLeg;
            case "leftLeg" -> model.leftLeg;
            default -> model.body;
        };
    }

    private static void drawTexturedQuad(
            VertexConsumer vc,
            Matrix4f mat,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            float u0, float v0, float u1, float v1,
            float r, float g, float b, float a,
            int light
    ) {
        vc.vertex(mat, x0, y0, z0).color(r, g, b, a).uv(u0, v0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(0f, 0f, 1f).endVertex();
        vc.vertex(mat, x1, y1, z1).color(r, g, b, a).uv(u0, v1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(0f, 0f, 1f).endVertex();
        vc.vertex(mat, x2, y2, z2).color(r, g, b, a).uv(u1, v1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(0f, 0f, 1f).endVertex();
        vc.vertex(mat, x3, y3, z3).color(r, g, b, a).uv(u1, v0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(0f, 0f, 1f).endVertex();
    }
}
