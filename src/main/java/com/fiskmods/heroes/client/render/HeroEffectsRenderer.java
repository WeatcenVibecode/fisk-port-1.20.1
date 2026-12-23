package com.fiskmods.heroes.client.render;

import com.fiskmods.heroes.client.pack.HeroRenderer;
import com.fiskmods.heroes.client.pack.RenderEntityProxy;
import com.fiskmods.heroes.client.pack.RenderScriptObjects;
import com.fiskmods.heroes.client.render.effect.BeamEffectRenderer;
import com.fiskmods.heroes.client.render.effect.CapeWingsEffectRenderer;
import com.fiskmods.heroes.client.render.effect.EffectRenderUtil;
import com.fiskmods.heroes.client.render.effect.MaskOverlayEffectRenderer;
import com.fiskmods.heroes.client.render.effect.ModelDetailsEffectRenderer;
import com.fiskmods.heroes.client.render.effect.ShieldEffectRenderer;
import com.fiskmods.heroes.common.data.IHeroData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Thin dispatcher for FiskHeroes script-driven 3D armor attachments.
 * Individual effect renderers live under {@code com.fiskmods.heroes.client.render.effect},
 * mirroring the modular structure of the original 1.7.10 {@code HeroEffect*} classes.
 */
public final class HeroEffectsRenderer {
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
            if (isFirstPersonArm && isThirdPersonOnlyEffect(call)) {
                continue;
            }
            if (isFirstPersonArm && call.ignoreAnchor()) {
                // Camera-centered effects (e.g. Mysterio's big charging rune) render in onRenderHand camera space
                continue;
            }
            renderSingleEffect(poseStack, buffers, packedLight, model, heroRenderer, entityProxy, renderLayer, call, timeTicks, false, isFirstPersonArm);
            if (call.mirror() && !isFirstPersonArm) {
                renderSingleEffect(poseStack, buffers, packedLight, model, heroRenderer, entityProxy, renderLayer, call, timeTicks, true, false);
            }
        }
    }

    /** Wings hang on the body, so the arm pass draws them its own way (original {@code HeroEffectWings}). */
    public static void renderFirstPersonWings(PoseStack poseStack, MultiBufferSource buffers, int packedLight,
                                              HeroRenderer heroRenderer, RenderEntityProxy entityProxy,
                                              ModelPart rightArm) {
        for (RenderScriptObjects.EffectDrawCall call : heroRenderer.renderEffects(entityProxy, "CHESTPLATE", true)) {
            if (!"fiskheroes:wings".equals(call.type()) || call.opacity() <= 0.005) {
                continue;
            }
            ResourceLocation base = EffectRenderUtil.resolveAvailableTexture(heroRenderer, entityProxy, call.baseTextureKey());
            if (base == null) {
                continue;
            }
            com.fiskmods.heroes.client.render.effect.FalconWingsRenderer.renderFirstPerson(poseStack, buffers, packedLight,
                    base, EffectRenderUtil.resolveAvailableTexture(heroRenderer, entityProxy, call.lightsTextureKey()),
                    (float) Math.max(0.0, Math.min(1.0, call.shieldUnfold())),
                    (float) Math.max(0.0, Math.min(1.0, call.opacity())), rightArm);
        }
    }

    public static void renderCameraCenteredFirstPersonEffects(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            @Nullable HumanoidModel<?> model,
            HeroRenderer heroRenderer,
            RenderEntityProxy entityProxy,
            String renderLayer,
            float timeTicks
    ) {
        List<RenderScriptObjects.EffectDrawCall> calls = heroRenderer.renderEffects(entityProxy, renderLayer, true);
        for (RenderScriptObjects.EffectDrawCall call : calls) {
            if (!call.ignoreAnchor() || isThirdPersonOnlyEffect(call)) {
                continue;
            }
            // 1.7.10 {@code RenderPlayerHand.renderFromQueue}: half a block ahead of the camera, in model space
            poseStack.pushPose();
            poseStack.translate(0.0f, 0.0f, -0.5f);
            poseStack.mulPose(Axis.XP.rotationDegrees(180.0f));
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0f));
            renderSingleEffect(poseStack, buffers, packedLight, model, heroRenderer, entityProxy, renderLayer, call, timeTicks, false, true);
            poseStack.popPose();
        }
    }

    /** Renders mirrored left-arm effects (e.g. Mysterio's left green glyph) when drawing the raised offhand in first-person. */
    public static void renderMirroredArmEffects(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            @Nullable HumanoidModel<?> model,
            HeroRenderer heroRenderer,
            RenderEntityProxy entityProxy,
            String renderLayer,
            float timeTicks
    ) {
        List<RenderScriptObjects.EffectDrawCall> calls = heroRenderer.renderEffects(entityProxy, renderLayer, true);
        for (RenderScriptObjects.EffectDrawCall call : calls) {
            if (!call.mirror() || call.ignoreAnchor() || isThirdPersonOnlyEffect(call)) {
                continue;
            }
            renderSingleEffect(poseStack, buffers, packedLight, model, heroRenderer, entityProxy, renderLayer, call, timeTicks, true, true);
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
        BeamEffectRenderer.renderActiveBeams(poseStack, buffers, model, heroRenderer, entity, data, entityProxy, isFirstPersonArm, timeTicks);
    }

    @Nullable
    public static ModelPart resolveAnchorPart(@Nullable HumanoidModel<?> model, String anchor) {
        return EffectRenderUtil.resolveAnchorPart(model, anchor);
    }

    private static boolean isThirdPersonOnlyEffect(RenderScriptObjects.EffectDrawCall call) {
        return switch (call.type()) {
            case "fiskheroes:cape", "fiskheroes:wings", "fiskheroes:wingsuit",
                 "fiskheroes:opening_mask", "fiskheroes:ears", "fiskheroes:antennae",
                 "fiskheroes:chest", "fiskheroes:vibration" -> true;
            default -> false;
        };
    }

    private static void renderSingleEffect(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            @Nullable HumanoidModel<?> model,
            HeroRenderer heroRenderer,
            RenderEntityProxy entityProxy,
            String renderLayer,
            RenderScriptObjects.EffectDrawCall call,
            float timeTicks,
            boolean mirroredPass,
            boolean isFirstPersonArm
    ) {
        if ("fiskheroes:opening_mask".equals(call.type())) {
            if (call.opacity() <= 0.005 || model == null || mirroredPass) {
                return;
            }
            ResourceLocation baseTex = EffectRenderUtil.resolveAvailableTexture(heroRenderer, entityProxy, call.baseTextureKey());
            ResourceLocation lightsTex = EffectRenderUtil.resolveAvailableTexture(heroRenderer, entityProxy, call.lightsTextureKey());
            float alpha = (float) Math.max(0.0, Math.min(1.0, call.opacity()));
            MaskOverlayEffectRenderer.renderOpeningMaskEffect(poseStack, buffers, packedLight, model, baseTex, lightsTex, call, alpha);
            return;
        }

        // Folded wings are still there (the original drew them at any timer)
        boolean wings = "fiskheroes:wings".equals(call.type());
        if (call.opacity() <= 0.005 || !wings && call.unfold() <= 0.005 || call.progress() <= 0.005) {
            return;
        }

        ResourceLocation baseTex = EffectRenderUtil.resolveAvailableTexture(heroRenderer, entityProxy, call.baseTextureKey());
        ResourceLocation lightsTex = EffectRenderUtil.resolveAvailableTexture(heroRenderer, entityProxy, call.lightsTextureKey());
        ResourceLocation layerTex = baseTex != null ? baseTex : EffectRenderUtil.resolveLayerTexture(heroRenderer, entityProxy, renderLayer);
        float alpha = (float) Math.max(0.0, Math.min(1.0, call.opacity()));

        // Full-body / part-space effects must render WITHOUT extra anchorPart.translateAndRotate
        switch (call.type()) {
            case "fiskheroes:overlay", "fiskheroes:glowerlay" -> {
                if (!mirroredPass) {
                    MaskOverlayEffectRenderer.renderOverlayPass(poseStack, buffers, packedLight, model, baseTex, lightsTex, alpha,
                            "fiskheroes:glowerlay".equals(call.type()));
                }
                return;
            }
            case "fiskheroes:arm_overlay" -> {
                if (!mirroredPass) {
                    MaskOverlayEffectRenderer.renderArmOverlayPass(poseStack, buffers, packedLight, model, baseTex, lightsTex, call, alpha);
                }
                return;
            }
            case "fiskheroes:metal_heat" -> {
                if (!mirroredPass) {
                    MaskOverlayEffectRenderer.renderMetalHeatPass(poseStack, buffers, model, layerTex, alpha);
                }
                return;
            }
            case "fiskheroes:vibration" -> {
                if (!mirroredPass) {
                    ResourceLocation vibLights = lightsTex != null ? lightsTex : EffectRenderUtil.resolveLayerLightsTexture(heroRenderer, entityProxy, renderLayer);
                    MaskOverlayEffectRenderer.renderVibrationPass(poseStack, buffers, packedLight, model, layerTex, vibLights, alpha, timeTicks);
                }
                return;
            }
            default -> {}
        }

        poseStack.pushPose();
        if (!call.ignoreAnchor() && model != null) {
            String anchorName = mirroredPass ? EffectRenderUtil.mirrorAnchor(call.anchor()) : call.anchor();
            ModelPart anchorPart = EffectRenderUtil.resolveAnchorPart(model, anchorName);
            if (anchorPart != null) {
                anchorPart.translateAndRotate(poseStack);
            }
        }

        // Exact 1.7.10 AbstractHeroEffectPositioned$Renderer.renderAll contract (verified via javap):
        //   Default RotationOrder is XYZ (NOT ZYX). HeroEffectShield inherits this directly!
        //   Normal pass:   translate(-ox/16, oy/16, oz/16) -> rotate X(+rx), Y(+ry), Z(+rz) -> scale
        //   Mirrored pass: translate(+ox/16, oy/16, oz/16) -> rotate X(+rx), Y(-ry), Z(-rz)
        //                  -> MirrorScalingMode.ROTATED: rotateY(180) -> scale
        float xSign = mirroredPass ? 1.0f : -1.0f;
        float rotSign = mirroredPass ? -1.0f : 1.0f;
        poseStack.translate(call.offsetX() * xSign / 16.0f, call.offsetY() / 16.0f, call.offsetZ() / 16.0f);
        if (call.rotX() != 0) {
            poseStack.mulPose(Axis.XP.rotationDegrees((float) call.rotX()));
        }
        if (call.rotY() != 0) {
            poseStack.mulPose(Axis.YP.rotationDegrees((float) call.rotY() * rotSign));
        }
        if (call.rotZ() != 0) {
            poseStack.mulPose(Axis.ZP.rotationDegrees((float) call.rotZ() * rotSign));
        }
        if (mirroredPass) {
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0f));
        }
        float sx = (float) (call.scaleX() == 0.0 ? 1.0 : call.scaleX());
        float sy = (float) (call.scaleY() == 0.0 ? 1.0 : call.scaleY());
        float sz = (float) (call.scaleZ() == 0.0 ? 1.0 : call.scaleZ());
        if (sx != 1.0f || sy != 1.0f || sz != 1.0f) {
            poseStack.scale(sx, sy, sz);
        }

        switch (call.type()) {
            case "fiskheroes:model" -> ModelDetailsEffectRenderer.renderTabulaEffect(poseStack, buffers, packedLight, baseTex, lightsTex, call, entityProxy, alpha);
            case "fiskheroes:cape" -> CapeWingsEffectRenderer.renderCapeEffect(poseStack, buffers, packedLight, baseTex, lightsTex, call, entityProxy, alpha);
            case "fiskheroes:wings" -> {
                // One model holds both wings: the mirrored pass has nothing to add
                if (!mirroredPass && baseTex != null && entityProxy != null && entityProxy.wearer() != null) {
                    com.fiskmods.heroes.client.render.effect.FalconWingsRenderer.render(poseStack, buffers, packedLight,
                            baseTex, lightsTex, entityProxy.wearer(), (float) Math.max(0.0, Math.min(1.0, call.unfold())),
                            (float) Math.max(0.0, Math.min(1.0, call.shieldUnfold())), alpha);
                }
            }
            case "fiskheroes:wingsuit" ->
                    CapeWingsEffectRenderer.renderWingsEffect(poseStack, buffers, packedLight, baseTex, lightsTex, call, alpha, "fiskheroes:wingsuit".equals(call.type()));
            case "fiskheroes:shield" -> ShieldEffectRenderer.renderShieldEffect(poseStack, buffers, packedLight, baseTex, lightsTex, call, alpha);
            case "fiskheroes:chest" -> ModelDetailsEffectRenderer.renderChestEffect(poseStack, buffers, packedLight, layerTex, lightsTex, call, alpha);
            case "fiskheroes:ears" -> ModelDetailsEffectRenderer.renderEarsEffect(poseStack, buffers, packedLight, layerTex, lightsTex, call, alpha);
            case "fiskheroes:antennae" -> ModelDetailsEffectRenderer.renderAntennaeEffect(poseStack, buffers, packedLight, layerTex, lightsTex, call, alpha);
            case "fiskheroes:booster" -> ModelDetailsEffectRenderer.renderBoosterEffect(poseStack, buffers, call,
                    entityProxy.motionInterpolated().length(), timeTicks, alpha);
            case "fiskheroes:lines" -> BeamEffectRenderer.renderShapeLinesEffect(poseStack, buffers, call, timeTicks, alpha);
            default -> {}
        }

        poseStack.popPose();
    }
}
