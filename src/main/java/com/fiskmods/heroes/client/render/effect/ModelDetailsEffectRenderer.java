package com.fiskmods.heroes.client.render.effect;

import com.fiskmods.heroes.client.model.TabulaModel;
import com.fiskmods.heroes.client.pack.RenderEntityProxy;
import com.fiskmods.heroes.client.pack.RenderScriptObjects;
import com.fiskmods.heroes.client.render.AdditiveVertexConsumer;
import com.fiskmods.heroes.client.render.BeamTrailRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

import javax.annotation.Nullable;

/**
 * Renders Tabula 3D attachments, female chest prism, ears, antennae, and booster flames
 * (corresponding to 1.7.10 HeroEffectModel, HeroEffectChest, HeroEffectEars, HeroEffectAntennae, HeroEffectBooster).
 */
public final class ModelDetailsEffectRenderer {
    private ModelDetailsEffectRenderer() {}

    public static void renderTabulaEffect(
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
        TabulaModel.BakedTabulaModel baked = EffectRenderUtil.getOrBake(call.model().definition);
        baked.resetPoses();
        EffectRenderUtil.evaluateTabulaAnimations(baked, call.animations(), entityProxy);

        if (baseTex != null) {
            VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(baseTex));
            baked.getRoot().render(poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, alpha);
        }
        if (lightsTex != null) {
            VertexConsumer vc = AdditiveVertexConsumer.of(buffers, lightsTex);
            baked.getRoot().render(poseStack, vc, 0xF000F0, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, alpha);
        }
    }

    public static void renderChestEffect(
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
        float hw = 4.0f / 16.0f;
        float h = 4.0f / 16.0f;
        float extrudeDepth = Math.max(0.5f, (float) call.extrude()) * 1.5f / 16.0f;
        float u0 = 20.0f / 64.0f, u1 = 28.0f / 64.0f;
        float v0 = 20.0f / 64.0f, v1 = 24.0f / 64.0f;

        poseStack.pushPose();
        poseStack.translate(0.0f, (float) ((call.yOffset() + 2.0) / 16.0), -2.0f / 16.0f);
        poseStack.mulPose(Axis.XP.rotationDegrees(-28.0f));
        Matrix4f mat = poseStack.last().pose();

        if (baseTex != null) {
            VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(baseTex));
            drawChestPrism(vc, mat, hw, h, extrudeDepth, u0, v0, u1, v1, alpha, packedLight, 0.0f);
        }
        if (lightsTex != null) {
            VertexConsumer lvc = AdditiveVertexConsumer.of(buffers, lightsTex);
            drawChestPrism(lvc, mat, hw, h, extrudeDepth, u0, v0, u1, v1, alpha, 0xF000F0, 0.001f);
        }
        poseStack.popPose();
    }

    private static void drawChestPrism(
            VertexConsumer vc,
            Matrix4f mat,
            float hw,
            float h,
            float d,
            float u0,
            float v0,
            float u1,
            float v1,
            float alpha,
            int light,
            float bias
    ) {
        float zFront = -d - bias;
        float zBack = bias;
        // Front contoured face
        EffectRenderUtil.drawTexturedQuad(vc, mat, -hw, 0f, zFront, -hw, h, zFront, hw, h, zFront, hw, 0f, zFront,
                u0, v0, u1, v1, 1f, 1f, 1f, alpha, light);
        // Back face
        EffectRenderUtil.drawTexturedQuad(vc, mat, hw, 0f, zBack, hw, h, zBack, -hw, h, zBack, -hw, 0f, zBack,
                u1, v0, u0, v1, 1f, 1f, 1f, alpha, light);
        // Top & bottom caps
        EffectRenderUtil.drawTexturedQuad(vc, mat, -hw, 0f, zBack, -hw, 0f, zFront, hw, 0f, zFront, hw, 0f, zBack,
                u0, v0, u1, v0 + 0.01f, 1f, 1f, 1f, alpha, light);
        EffectRenderUtil.drawTexturedQuad(vc, mat, -hw, h, zFront, -hw, h, zBack, hw, h, zBack, hw, h, zFront,
                u0, v1 - 0.01f, u1, v1, 1f, 1f, 1f, alpha, light);
        // Left & right sides
        EffectRenderUtil.drawTexturedQuad(vc, mat, -hw, 0f, zBack, -hw, h, zBack, -hw, h, zFront, -hw, 0f, zFront,
                u0, v0, u0 + 0.01f, v1, 1f, 1f, 1f, alpha, light);
        EffectRenderUtil.drawTexturedQuad(vc, mat, hw, 0f, zFront, hw, h, zFront, hw, h, zBack, hw, 0f, zBack,
                u1 - 0.01f, v0, u1, v1, 1f, 1f, 1f, alpha, light);
    }

    public static void renderEarsEffect(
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
        float w = 2.5f / 16.0f;
        float h = 5.0f / 16.0f;
        boolean customTex = call.baseTextureKey() != null;
        float u0 = customTex ? 0.0f : (8.0f / 64.0f);
        float u1 = customTex ? 1.0f : (16.0f / 64.0f);
        float v0 = 0.0f;
        float v1 = customTex ? 1.0f : (8.0f / 64.0f);

        for (int side : new int[]{-1, 1}) {
            poseStack.pushPose();
            poseStack.translate(side * (4.0f / 16.0f - (float) call.inset()), -6.0f / 16.0f, 0.0f);
            if (call.angle() != 0.0) {
                poseStack.mulPose(Axis.ZP.rotationDegrees(side * (float) call.angle()));
            }
            Matrix4f mat = poseStack.last().pose();
            if (baseTex != null) {
                VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(baseTex));
                EffectRenderUtil.drawTexturedQuad(vc, mat, -w * 0.5f, -h, 0f, -w * 0.5f, 0f, 0f, w * 0.5f, 0f, 0f, w * 0.5f, -h, 0f,
                        u0, v0, u1, v1, 1f, 1f, 1f, alpha, packedLight);
                EffectRenderUtil.drawTexturedQuad(vc, mat, w * 0.5f, -h, 0f, w * 0.5f, 0f, 0f, -w * 0.5f, 0f, 0f, -w * 0.5f, -h, 0f,
                        u1, v0, u0, v1, 1f, 1f, 1f, alpha, packedLight);
            }
            if (lightsTex != null) {
                VertexConsumer lvc = AdditiveVertexConsumer.of(buffers, lightsTex);
                EffectRenderUtil.drawTexturedQuad(lvc, mat, -w * 0.5f, -h, 0.001f, -w * 0.5f, 0f, 0.001f, w * 0.5f, 0f, 0.001f, w * 0.5f, -h, 0.001f,
                        u0, v0, u1, v1, 1f, 1f, 1f, alpha, 0xF000F0);
                EffectRenderUtil.drawTexturedQuad(lvc, mat, w * 0.5f, -h, -0.001f, w * 0.5f, 0f, -0.001f, -w * 0.5f, 0f, -0.001f, -w * 0.5f, -h, -0.001f,
                        u1, v0, u0, v1, 1f, 1f, 1f, alpha, 0xF000F0);
            }
            poseStack.popPose();
        }
    }

    public static void renderAntennaeEffect(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            @Nullable ResourceLocation baseTex,
            @Nullable ResourceLocation lightsTex,
            RenderScriptObjects.EffectDrawCall call,
            float alpha
    ) {
        ResourceLocation tex = baseTex != null ? baseTex : EffectRenderUtil.WHITE_TEX;
        float w = 0.8f / 16.0f;
        float h = 5.5f / 16.0f * (float) call.unfold();
        float tilt = call.angle() != 0.0 ? (float) call.angle() : 20.0f;
        boolean customTex = call.baseTextureKey() != null;
        float u0 = customTex ? 0.0f : (8.0f / 64.0f);
        float u1 = customTex ? 1.0f : (10.0f / 64.0f);
        float v0 = 0.0f;
        float v1 = customTex ? 1.0f : (8.0f / 64.0f);

        for (int side : new int[]{-1, 1}) {
            poseStack.pushPose();
            poseStack.translate(side * 2.5f / 16.0f, -8.0f / 16.0f, -2.5f / 16.0f);
            poseStack.mulPose(Axis.XP.rotationDegrees(tilt));
            poseStack.mulPose(Axis.ZP.rotationDegrees(side * 8.0f));
            Matrix4f mat = poseStack.last().pose();

            VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(tex));
            EffectRenderUtil.drawTexturedQuad(vc, mat, -w * 0.5f, -h, 0f, -w * 0.5f, 0f, 0f, w * 0.5f, 0f, 0f, w * 0.5f, -h, 0f,
                    u0, v0, u1, v1, 1f, 1f, 1f, alpha, packedLight);
            EffectRenderUtil.drawTexturedQuad(vc, mat, w * 0.5f, -h, 0f, w * 0.5f, 0f, 0f, -w * 0.5f, 0f, 0f, -w * 0.5f, -h, 0f,
                    u1, v0, u0, v1, 1f, 1f, 1f, alpha, packedLight);

            if (lightsTex != null) {
                VertexConsumer lvc = AdditiveVertexConsumer.of(buffers, lightsTex);
                EffectRenderUtil.drawTexturedQuad(lvc, mat, -w * 0.5f, -h, 0.001f, -w * 0.5f, 0f, 0.001f, w * 0.5f, 0f, 0.001f, w * 0.5f, -h, 0.001f,
                        u0, v0, u1, v1, 1f, 1f, 1f, alpha, 0xF000F0);
                EffectRenderUtil.drawTexturedQuad(lvc, mat, w * 0.5f, -h, -0.001f, w * 0.5f, 0f, -0.001f, -w * 0.5f, 0f, -0.001f, -w * 0.5f, -h, -0.001f,
                        u1, v0, u0, v1, 1f, 1f, 1f, alpha, 0xF000F0);
            }
            poseStack.popPose();
        }
    }

    public static void renderBoosterEffect(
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
}
