package com.fiskmods.heroes.client.render;

import com.fiskmods.fsk.FskEvalContext;
import com.fiskmods.heroes.client.animation.HeroPoseEvaluator;
import com.fiskmods.heroes.client.model.BeamModelDefinition;
import com.fiskmods.heroes.client.model.MeshDefinition;
import com.fiskmods.heroes.client.model.ShapeModelDefinition;
import com.fiskmods.heroes.client.model.TabulaModel;
import com.fiskmods.heroes.client.pack.HeroRenderer;
import com.fiskmods.heroes.client.pack.RenderEntityProxy;
import com.fiskmods.heroes.client.pack.RenderScriptObjects;
import com.fiskmods.heroes.common.data.IHeroData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4f;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Renders FiskHeroes script-driven 3D armor attachments: Tabula models, opening masks,
 * dynamic double-sided capes with lights, wings, curved shields/blades, booster flames,
 * mandalas/cannon energy lines, bound beams, and armor overlays.
 */
public final class HeroEffectsRenderer {
    private static final ResourceLocation WHITE_TEX = new ResourceLocation("minecraft", "textures/misc/white.png");
    private static final Map<TabulaModel, TabulaModel.BakedTabulaModel> BAKED_CACHE = new WeakHashMap<>();

    private HeroEffectsRenderer() {}

    public static void renderEffects(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            @Nullable HumanoidModel<?> model,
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

    public static void renderActiveBeams(
            PoseStack poseStack,
            MultiBufferSource buffers,
            @Nullable HumanoidModel<?> model,
            HeroRenderer heroRenderer,
            @Nullable LivingEntity entity,
            IHeroData data,
            RenderEntityProxy entityProxy,
            boolean isFirstPersonArm,
            float timeTicks
    ) {
        boolean energyProj = data.getBoolean("fiskheroes:energy_projection");
        boolean chargedBeam = data.getBoolean("fiskheroes:beam_shooting");
        boolean heatVision = data.getBoolean("fiskheroes:heat_vision");
        if (!energyProj && !chargedBeam && !heatVision) {
            return;
        }

        if (energyProj) {
            renderBoundBeamProperty(poseStack, buffers, model, heroRenderer.findProperty("fiskheroes:energy_projection"), entityProxy, isFirstPersonArm, timeTicks, 24.0f);
        }
        if (chargedBeam) {
            renderBoundBeamProperty(poseStack, buffers, model, heroRenderer.findProperty("fiskheroes:charged_beam"), entityProxy, isFirstPersonArm, timeTicks, 32.0f);
        }
        if (heatVision) {
            renderBoundBeamProperty(poseStack, buffers, model, heroRenderer.findProperty("fiskheroes:heat_vision"), entityProxy, isFirstPersonArm, timeTicks, 28.0f);
        }
    }

    private static void renderBoundBeamProperty(
            PoseStack poseStack,
            MultiBufferSource buffers,
            @Nullable HumanoidModel<?> model,
            @Nullable RenderScriptObjects.RenderProperty prop,
            RenderEntityProxy entityProxy,
            boolean isFirstPersonArm,
            float timeTicks,
            float beamLength
    ) {
        if (prop == null || prop.constellation == null || !prop.isConditionMet(entityProxy)) {
            return;
        }
        BeamModelDefinition beamDef = prop.beamRenderer != null ? prop.beamRenderer.definition : null;
        int rgb = prop.color.rgb;
        String defaultAnchor = prop.anchor.bone;

        for (Map<String, Object> entry : prop.constellation.beams) {
            String anchor = entry.get("anchor") instanceof String s ? s : defaultAnchor;
            if (isFirstPersonArm && !"rightArm".equals(anchor) && !"leftArm".equals(anchor) && !entry.containsKey("firstPerson")) {
                continue;
            }
            double[] off = toDoubleTriple(entry.get(isFirstPersonArm && entry.containsKey("firstPerson") ? "firstPerson" : "offset"), 0.0);
            double[] size = toDoubleTriple(entry.get("size"), 1.5);

            poseStack.pushPose();
            if (!isFirstPersonArm && model != null) {
                ModelPart part = resolveAnchorPart(model, anchor);
                if (part != null) {
                    part.translateAndRotate(poseStack);
                }
            }
            poseStack.translate(-off[0] / 16.0f, off[1] / 16.0f, off[2] / 16.0f);
            if ("rightArm".equals(anchor) || "leftArm".equals(anchor)) {
                poseStack.mulPose(Axis.XP.rotationDegrees(-90.0f));
            }
            BeamTrailRenderer.renderBeam(poseStack, buffers, beamDef, rgb, beamLength, (float) size[0], (float) size[1], timeTicks);
            poseStack.popPose();
        }
    }

    private static void renderSingleEffect(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            @Nullable HumanoidModel<?> model,
            HeroRenderer heroRenderer,
            RenderEntityProxy entityProxy,
            RenderScriptObjects.EffectDrawCall call,
            float timeTicks,
            boolean mirroredPass
    ) {
        if ("fiskheroes:opening_mask".equals(call.type())) {
            if (call.opacity() <= 0.005 || model == null || mirroredPass) {
                return;
            }
            ResourceLocation baseTex = resolveAvailableTexture(heroRenderer, entityProxy, call.baseTextureKey());
            ResourceLocation lightsTex = resolveAvailableTexture(heroRenderer, entityProxy, call.lightsTextureKey());
            float alpha = (float) Math.max(0.0, Math.min(1.0, call.opacity()));
            renderOpeningMaskEffect(poseStack, buffers, packedLight, model, baseTex, lightsTex, call, alpha);
            return;
        }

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
        // 1.7.10 AbstractHeroEffectPositioned applies RotationOrder.ZYX
        if (call.rotZ() != 0) {
            poseStack.mulPose(Axis.ZP.rotationDegrees((float) call.rotZ() * rotSign));
        }
        if (call.rotY() != 0) {
            poseStack.mulPose(Axis.YP.rotationDegrees((float) call.rotY() * rotSign));
        }
        if (call.rotX() != 0) {
            poseStack.mulPose(Axis.XP.rotationDegrees((float) call.rotX()));
        }
        float sx = (float) (call.scaleX() == 0.0 ? 1.0 : call.scaleX()) * (mirroredPass ? -1.0f : 1.0f);
        float sy = (float) (call.scaleY() == 0.0 ? 1.0 : call.scaleY());
        float sz = (float) (call.scaleZ() == 0.0 ? 1.0 : call.scaleZ());
        if (sx != 1.0f || sy != 1.0f || sz != 1.0f) {
            poseStack.scale(sx, sy, sz);
        }

        ResourceLocation baseTex = resolveAvailableTexture(heroRenderer, entityProxy, call.baseTextureKey());
        ResourceLocation lightsTex = resolveAvailableTexture(heroRenderer, entityProxy, call.lightsTextureKey());
        float alpha = (float) Math.max(0.0, Math.min(1.0, call.opacity()));

        switch (call.type()) {
            case "fiskheroes:model" -> renderTabulaEffect(poseStack, buffers, packedLight, baseTex, lightsTex, call, entityProxy, alpha);
            case "fiskheroes:cape" -> renderCapeEffect(poseStack, buffers, packedLight, baseTex, lightsTex, call, entityProxy, alpha);
            case "fiskheroes:wings", "fiskheroes:wingsuit" -> renderWingsEffect(poseStack, buffers, packedLight, baseTex, lightsTex, call, alpha);
            case "fiskheroes:shield" -> renderShieldEffect(poseStack, buffers, packedLight, baseTex, lightsTex, call, alpha);
            case "fiskheroes:ears", "fiskheroes:antennae" ->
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

    @Nullable
    private static ResourceLocation resolveAvailableTexture(
            HeroRenderer heroRenderer,
            RenderEntityProxy entityProxy,
            @Nullable String textureKey
    ) {
        ResourceLocation tex = heroRenderer.resolveTextureKey(textureKey);
        if (tex == null) {
            return null;
        }
        tex = DynamicTxTextureManager.resolve(tex, entityProxy);
        if (DynamicTxTextureManager.isGenerated(tex)) {
            return tex;
        }
        ResourceManager rm = Minecraft.getInstance().getResourceManager();
        return rm.getResource(tex).isPresent() ? tex : null;
    }

    private static void renderOpeningMaskEffect(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            HumanoidModel<?> model,
            @Nullable ResourceLocation baseTex,
            @Nullable ResourceLocation lightsTex,
            RenderScriptObjects.EffectDrawCall call,
            float alpha
    ) {
        ModelPart anchorPart = resolveAnchorPart(model, call.anchor());
        if (anchorPart == null || (baseTex == null && lightsTex == null)) {
            return;
        }
        ModelPart outerPart = "head".equals(call.anchor()) ? model.hat : null;

        float p = (float) Math.max(0.0, Math.min(1.0, call.progress()));
        float f1 = 1.0f - (float) Math.cos(p * (Math.PI / 2.0));
        float f2 = (float) Math.sin(p * (Math.PI / 2.0));
        float scale = 1.0f + 0.002f * p;

        float ax = anchorPart.x, ay = anchorPart.y, az = anchorPart.z;
        float arx = anchorPart.xRot, ary = anchorPart.yRot, arz = anchorPart.zRot;
        boolean aVis = anchorPart.visible;

        float ox = 0, oy = 0, oz = 0, orx = 0, ory = 0, orz = 0;
        boolean oVis = false;
        if (outerPart != null) {
            ox = outerPart.x; oy = outerPart.y; oz = outerPart.z;
            orx = outerPart.xRot; ory = outerPart.yRot; orz = outerPart.zRot;
            oVis = outerPart.visible;
        }

        poseStack.pushPose();
        anchorPart.translateAndRotate(poseStack);
        try {
            anchorPart.x = 0f; anchorPart.y = 0f; anchorPart.z = 0f;
            anchorPart.xRot = 0f; anchorPart.yRot = 0f; anchorPart.zRot = 0f;
            anchorPart.visible = true;
            if (outerPart != null) {
                outerPart.x = 0f; outerPart.y = 0f; outerPart.z = 0f;
                outerPart.xRot = 0f; outerPart.yRot = 0f; outerPart.zRot = 0f;
                outerPart.visible = true;
            }

            if (p > 0.001f) {
                poseStack.translate(
                        f2 * (float) call.offsetX() / 16.0f,
                        f1 * (float) call.offsetY() / 16.0f,
                        f2 * (float) call.offsetZ() / 16.0f
                );
                if (call.rotZ() != 0) poseStack.mulPose(Axis.ZP.rotationDegrees(p * (float) call.rotZ()));
                if (call.rotY() != 0) poseStack.mulPose(Axis.YP.rotationDegrees(p * (float) call.rotY()));
                if (call.rotX() != 0) poseStack.mulPose(Axis.XP.rotationDegrees(p * (float) call.rotX()));
                poseStack.scale(scale, scale, scale);
            }

            if (baseTex != null) {
                VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(baseTex));
                anchorPart.render(poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, alpha);
                if (outerPart != null) {
                    outerPart.render(poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, alpha);
                }
            }
            if (lightsTex != null) {
                VertexConsumer lvc = buffers.getBuffer(RenderType.eyes(lightsTex));
                anchorPart.render(poseStack, lvc, 0xF000F0, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, alpha);
                if (outerPart != null) {
                    outerPart.render(poseStack, lvc, 0xF000F0, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, alpha);
                }
            }
        } finally {
            anchorPart.x = ax; anchorPart.y = ay; anchorPart.z = az;
            anchorPart.xRot = arx; anchorPart.yRot = ary; anchorPart.zRot = arz;
            anchorPart.visible = aVis;
            if (outerPart != null) {
                outerPart.x = ox; outerPart.y = oy; outerPart.z = oz;
                outerPart.xRot = orx; outerPart.yRot = ory; outerPart.zRot = orz;
                outerPart.visible = oVis;
            }
            poseStack.popPose();
        }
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
            for (Map.Entry<String, ModelPart> partEntry : baked.getPartsByName().entrySet()) {
                String boneName = partEntry.getKey();
                if (boneName.contains("#")) continue;
                ModelPart part = partEntry.getValue();
                ctx.set(boneName + "_rotX", part.xRot);
                ctx.set(boneName + "_rotY", part.yRot);
                ctx.set(boneName + "_rotZ", part.zRot);
                ctx.set(boneName + "_posX", part.x);
                ctx.set(boneName + "_posY", part.y);
                ctx.set(boneName + "_posZ", part.z);
            }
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
            @Nullable ResourceLocation lightsTex,
            RenderScriptObjects.EffectDrawCall call,
            RenderEntityProxy entityProxy,
            float alpha
    ) {
        if (baseTex == null && lightsTex == null) {
            baseTex = WHITE_TEX;
        }
        int widthPx = Math.max(2, (int) Math.round(call.width() > 1.0 ? call.width() : 10.0));
        int lenPx = Math.max(8, (int) Math.round(call.length() > 1.0 ? call.length() : 24.0));
        float uWidth = widthPx / 64.0f;
        float vHeight = lenPx / 32.0f;

        poseStack.pushPose();
        // Exact 1.7.10 CapeRenderHandler attachment offset and slight natural tilt
        poseStack.translate(0.0f, -0.02f, 0.1575f);
        float tiltDeg = 6.0f + (float) Math.min(60.0, entityProxy.motionInterpolated().length() * 80.0);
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
            VertexConsumer lvc = buffers.getBuffer(RenderType.eyes(lightsTex));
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
                    drawTexturedQuad(vc, mat,
                            ax, ay, az - zBias,
                            bx, by, bz - zBias,
                            dx, dy, dz - zBias,
                            ex, ey, ez - zBias,
                            u0, v0, u1, v1, 1f, 1f, 1f, alpha, light);
                    // Back face [uWidth..2*uWidth] with reversed winding
                    drawTexturedQuad(vc, mat,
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
            drawTexturedQuad(vc, mat,
                    -hw, 0f, -zBias,
                    -hw, hl, -zBias,
                    hw, hl, -zBias,
                    hw, 0f, -zBias,
                    0f, 0f, uWidth, vHeight, 1f, 1f, 1f, alpha, light);
            drawTexturedQuad(vc, mat,
                    hw, 0f, zBias,
                    hw, hl, zBias,
                    -hw, hl, zBias,
                    -hw, 0f, zBias,
                    uWidth, 0f, uWidth * 2f, vHeight, 1f, 1f, 1f, alpha, light);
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
        if (call.shape() == null) return;
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE_TEX));
        Matrix4f mat = poseStack.last().pose();
        int rgb = call.colorRgb();
        float r = ((rgb >> 16) & 0xFF) / 255f;
        float g = ((rgb >> 8) & 0xFF) / 255f;
        float b = (rgb & 0xFF) / 255f;
        float prog = (float) call.progress();

        if (call.shape().definition != null) {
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

        for (Map<String, Object> line : call.shape().boundLines) {
            double[] start = toDoubleTriple(line.get("start"), 0.0);
            double[] end = toDoubleTriple(line.get("end"), 0.0);
            double[] size = toDoubleTriple(line.get("size"), 1.0);
            float sx = (float) (-start[0] * prog / 16.0);
            float sy = (float) (start[1] * prog / 16.0);
            float sz = (float) (start[2] * prog / 16.0);
            float ex = (float) (-end[0] * prog / 16.0);
            float ey = (float) (end[1] * prog / 16.0);
            float ez = (float) (end[2] * prog / 16.0);
            float hw = (float) Math.max(0.01, size[0] * 0.025 * prog);
            float hh = (float) Math.max(0.01, size[1] * 0.025 * prog);

            drawTexturedQuad(vc, mat, sx, sy - hh, sz, sx, sy + hh, sz, ex, ey + hh, ez, ex, ey - hh, ez,
                    0f, 0f, 1f, 1f, r, g, b, alpha, 0xF000F0);
            drawTexturedQuad(vc, mat, sx - hw, sy, sz, sx + hw, sy, sz, ex + hw, ey, ez, ex - hw, ey, ez,
                    0f, 0f, 1f, 1f, r, g, b, alpha, 0xF000F0);
        }
    }

    private static double[] toDoubleTriple(@Nullable Object raw, double def) {
        double[] out = new double[]{def, def, def};
        if (raw instanceof List<?> list) {
            for (int i = 0; i < Math.min(3, list.size()); i++) {
                if (list.get(i) instanceof Number n) {
                    out[i] = n.doubleValue();
                }
            }
        } else if (raw instanceof double[] arr) {
            System.arraycopy(arr, 0, out, 0, Math.min(3, arr.length));
        }
        return out;
    }

    private static void renderOverlayPass(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            @Nullable HumanoidModel<?> model,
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
