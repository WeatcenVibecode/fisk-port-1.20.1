package com.fiskmods.heroes.client.render.effect;

import com.fiskmods.heroes.client.pack.RenderScriptObjects;
import com.fiskmods.heroes.client.render.AdditiveVertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;
import java.util.Locale;

/**
 * Renders opening masks, full-body/arm overlays, metal heat glow, and speedster vibration blur
 * (corresponding to 1.7.10 HeroEffectOpeningMask, HeroEffectOverlay, HeroEffectGlowerlay,
 * HeroEffectArmOverlay, HeroEffectMetalHeat, HeroEffectVibration).
 */
public final class MaskOverlayEffectRenderer {
    private MaskOverlayEffectRenderer() {}

    public static void renderOpeningMaskEffect(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            HumanoidModel<?> model,
            @Nullable ResourceLocation baseTex,
            @Nullable ResourceLocation lightsTex,
            RenderScriptObjects.EffectDrawCall call,
            float alpha
    ) {
        ModelPart anchorPart = EffectRenderUtil.resolveAnchorPart(model, call.anchor());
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
                VertexConsumer lvc = AdditiveVertexConsumer.of(buffers, lightsTex);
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

    public static void renderOverlayPass(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            @Nullable HumanoidModel<?> model,
            @Nullable ResourceLocation baseTex,
            @Nullable ResourceLocation lightsTex,
            float alpha,
            boolean emissiveBase
    ) {
        if (model == null) {
            return;
        }
        poseStack.pushPose();
        poseStack.scale(1.004f, 1.004f, 1.004f);
        if (baseTex != null) {
            int light = emissiveBase ? 0xF000F0 : packedLight;
            VertexConsumer vc = emissiveBase
                    ? AdditiveVertexConsumer.of(buffers, baseTex)
                    : buffers.getBuffer(RenderType.entityTranslucent(baseTex));
            model.renderToBuffer(poseStack, vc, light, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, alpha);
        }
        if (lightsTex != null) {
            if (lightsTex.getPath().contains("mysterio_mask")) {
                // Keep Mysterio's fishbowl mask translucent (never additive white blowout) during open/close animation
                VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(lightsTex));
                model.renderToBuffer(poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, alpha * 0.85f);
            } else {
                VertexConsumer vc = AdditiveVertexConsumer.of(buffers, lightsTex);
                model.renderToBuffer(poseStack, vc, 0xF000F0, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, alpha);
            }
        }
        poseStack.popPose();
    }

    public static void renderArmOverlayPass(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            @Nullable HumanoidModel<?> model,
            @Nullable ResourceLocation baseTex,
            @Nullable ResourceLocation lightsTex,
            RenderScriptObjects.EffectDrawCall call,
            float alpha
    ) {
        if (model == null || (baseTex == null && lightsTex == null)) {
            return;
        }
        String sideUpper = call.side() != null ? call.side().toUpperCase(Locale.ROOT) : "BOTH";
        boolean renderRight = "BOTH".equals(sideUpper) || "RIGHT".equals(sideUpper);
        boolean renderLeft = "BOTH".equals(sideUpper) || "LEFT".equals(sideUpper);

        poseStack.pushPose();
        poseStack.scale(1.006f, 1.006f, 1.006f);
        if (baseTex != null) {
            VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(baseTex));
            renderSelectedArmParts(poseStack, vc, packedLight, model, renderRight, renderLeft, alpha);
        }
        if (lightsTex != null) {
            VertexConsumer lvc = AdditiveVertexConsumer.of(buffers, lightsTex);
            renderSelectedArmParts(poseStack, lvc, 0xF000F0, model, renderRight, renderLeft, alpha);
        }
        poseStack.popPose();
    }

    private static void renderSelectedArmParts(
            PoseStack poseStack,
            VertexConsumer vc,
            int light,
            HumanoidModel<?> model,
            boolean renderRight,
            boolean renderLeft,
            float alpha
    ) {
        if (renderRight) {
            model.rightArm.render(poseStack, vc, light, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, alpha);
            if (model instanceof PlayerModel<?> pm && pm.rightSleeve.visible) {
                pm.rightSleeve.render(poseStack, vc, light, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, alpha);
            }
        }
        if (renderLeft) {
            model.leftArm.render(poseStack, vc, light, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, alpha);
            if (model instanceof PlayerModel<?> pm && pm.leftSleeve.visible) {
                pm.leftSleeve.render(poseStack, vc, light, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, alpha);
            }
        }
    }

    public static void renderMetalHeatPass(
            PoseStack poseStack,
            MultiBufferSource buffers,
            @Nullable HumanoidModel<?> model,
            @Nullable ResourceLocation tex,
            float alpha
    ) {
        if (model == null || alpha <= 0.005f) {
            return;
        }
        ResourceLocation targetTex = tex != null ? tex : EffectRenderUtil.WHITE_TEX;
        float r = 1.0f;
        float g = 0.25f + 0.45f * alpha;
        float b = 0.04f;
        poseStack.pushPose();
        poseStack.scale(1.006f, 1.006f, 1.006f);
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(targetTex));
        model.renderToBuffer(poseStack, vc, 0xF000F0, OverlayTexture.NO_OVERLAY, r, g, b, alpha);
        poseStack.popPose();
    }

    public static void renderVibrationPass(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            @Nullable HumanoidModel<?> model,
            @Nullable ResourceLocation baseTex,
            @Nullable ResourceLocation lightsTex,
            float alpha,
            float timeTicks
    ) {
        if (model == null || (baseTex == null && lightsTex == null)) {
            return;
        }
        final int count = 5;
        final float step = 0.2f;
        final float amp = 0.075f;
        final float freq = 18.0f;
        final float ghostAlpha = Math.max(0.05f, (1.0f / count) * alpha);

        for (int i = 0; i < count; i++) {
            double t = (timeTicks - i * step) * freq;
            double dx = Math.sin(t) * amp;
            double dz = -Math.cos(t * 2.0) * amp * 0.5;
            poseStack.pushPose();
            poseStack.translate(dx, 0.0, dz);
            if (baseTex != null) {
                VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(baseTex));
                model.renderToBuffer(poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, ghostAlpha);
            }
            if (lightsTex != null) {
                VertexConsumer lvc = AdditiveVertexConsumer.of(buffers, lightsTex);
                model.renderToBuffer(poseStack, lvc, 0xF000F0, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, ghostAlpha);
            }
            poseStack.popPose();
        }
    }
}
