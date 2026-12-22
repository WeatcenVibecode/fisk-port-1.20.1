package com.fiskmods.heroes.client.render.effect;

import com.fiskmods.heroes.client.render.FiskRenderTypes;
import com.fiskmods.heroes.client.model.TabulaModel;
import com.fiskmods.heroes.client.pack.RenderEntityProxy;
import com.fiskmods.heroes.client.pack.RenderScriptObjects;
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
            VertexConsumer vc = buffers.getBuffer(FiskRenderTypes.armorLights(lightsTex));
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
            VertexConsumer lvc = buffers.getBuffer(FiskRenderTypes.armorLights(lightsTex));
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
                VertexConsumer lvc = buffers.getBuffer(FiskRenderTypes.armorLights(lightsTex));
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
                VertexConsumer lvc = buffers.getBuffer(FiskRenderTypes.armorLights(lightsTex));
                EffectRenderUtil.drawTexturedQuad(lvc, mat, -w * 0.5f, -h, 0.001f, -w * 0.5f, 0f, 0.001f, w * 0.5f, 0f, 0.001f, w * 0.5f, -h, 0.001f,
                        u0, v0, u1, v1, 1f, 1f, 1f, alpha, 0xF000F0);
                EffectRenderUtil.drawTexturedQuad(lvc, mat, w * 0.5f, -h, -0.001f, w * 0.5f, 0f, -0.001f, -w * 0.5f, 0f, -0.001f, -w * 0.5f, -h, -0.001f,
                        u1, v0, u0, v1, 1f, 1f, 1f, alpha, 0xF000F0);
            }
            poseStack.popPose();
        }
    }

    /**
     * Port of the original {@code HeroEffectBooster.Renderer} + {@code SHRenderHooks.renderFire}: an animated two-layer flame made of
     * crossed quads, hanging from the nozzle (model +Y). Length grows with speed, width flutters; the pose stack is already in the
     * anchor bone's space with the effect's offset/rotation applied.
     */
    public static void renderBoosterEffect(
            PoseStack poseStack,
            MultiBufferSource buffers,
            RenderScriptObjects.EffectDrawCall call,
            double motionSpeed,
            float ticks,
            float alpha
    ) {
        float prog = (float) Math.max(0.0, Math.min(1.0, call.progress()));
        if (prog <= 0.0f) return;
        double vel = call.speedScale() > 0.0 ? Math.max(0.0, Math.min(8.0, motionSpeed)) * call.speedScale() : 0.0;
        double d = Math.sin(ticks * 3.0f) / 15.0;
        float length = (float) (curve(prog) * (vel * 2.0 + call.height()) - d / 3.0);
        float width = (float) ((1.0 + d * call.flutter()) * call.width() / 16.0);
        float a = (float) (alpha * Math.max(0.6, 1.0 - vel / 5.0));
        String pattern = call.icon() != null && !call.icon().pattern.isEmpty() ? call.icon().pattern : null;

        // renderFire: quads in a unit cell, then rotate 180 about X and scale by -width, i.e. (x, y, z) -> (-wx, wy, wz)
        VertexConsumer layer0 = buffers.getBuffer(RenderType.entityTranslucentEmissive(fireTexture(pattern, 0)));
        fireQuads(poseStack, layer0, FIRE_LAYER0, frameV(0, ticks), width, length, a);
        VertexConsumer layer1 = buffers.getBuffer(RenderType.entityTranslucentEmissive(fireTexture(pattern, 1)));
        fireQuads(poseStack, layer1, FIRE_LAYER1, frameV(1, ticks), width, length, a);
    }

    /** Original {@code SHRenderHooks.renderFire} with vanilla fire, {@code scale} wide and {@code scaleY} long. */
    public static void renderFire(PoseStack poseStack, MultiBufferSource buffers, float scale, float scaleY, float ticks,
                                  float alpha) {
        VertexConsumer layer0 = buffers.getBuffer(RenderType.entityTranslucentEmissive(fireTexture(null, 0)));
        fireQuads(poseStack, layer0, FIRE_LAYER0, frameV(0, ticks), -scale, scaleY, alpha);
        VertexConsumer layer1 = buffers.getBuffer(RenderType.entityTranslucentEmissive(fireTexture(null, 1)));
        fireQuads(poseStack, layer1, FIRE_LAYER1, frameV(1, ticks), -scale, scaleY, alpha);
    }

    private static double curve(double x) {
        return (Math.sin((x * 2.0 - 1.0) * Math.PI / 2.0) + 1.0) / 2.0;
    }

    private static ResourceLocation fireTexture(String pattern, int layer) {
        if (pattern == null) {
            return new ResourceLocation("minecraft", "textures/block/fire_" + layer + ".png");
        }
        ResourceLocation id = new ResourceLocation(String.format(pattern, layer));
        return new ResourceLocation(id.getNamespace(), "textures/icons/" + id.getPath() + ".png");
    }

    /** 32-frame vertical strips; the layer 0 {@code .mcmeta} of the original starts at frame 16. */
    private static float frameV(int layer, float ticks) {
        int frame = ((int) ticks + (layer == 0 ? 16 : 0)) & 31;
        return frame / 32.0f;
    }

    // Each row: x0, z0, x1, z1 of the bottom edge and x0, z0, x1, z1 of the top edge of one quad (unit cell, y 0..1).
    private static final float[][] FIRE_LAYER0 = {
            {0.2f, 0.5f, 0.2f, -0.5f, -0.3f, 0.5f, -0.3f, -0.5f},
            {-0.2f, -0.5f, -0.2f, 0.5f, 0.3f, -0.5f, 0.3f, 0.5f},
    };
    private static final float[][] FIRE_LAYER1 = {
            {0.5f, -0.3f, -0.5f, -0.3f, 0.5f, 0.3f, -0.5f, 0.3f},
            {-0.5f, 0.3f, 0.5f, 0.3f, -0.5f, -0.3f, 0.5f, -0.3f},
            {-0.5f, -0.4f, 0.5f, -0.4f, -0.5f, -0.5f, 0.5f, -0.5f},
            {0.5f, 0.4f, -0.5f, 0.4f, 0.5f, 0.5f, -0.5f, 0.5f},
    };

    private static void fireQuads(PoseStack poseStack, VertexConsumer out, float[][] quads, float v0, float width, float length, float alpha) {
        PoseStack.Pose pose = poseStack.last();
        float v1 = v0 + 1.0f / 32.0f;
        for (float[] q : quads) {
            fireVertex(pose, out, q[4] * -width, length * width, q[5] * width, 1.0f, v0, alpha);
            fireVertex(pose, out, q[0] * -width, 0.0f, q[1] * width, 1.0f, v1, alpha);
            fireVertex(pose, out, q[2] * -width, 0.0f, q[3] * width, 0.0f, v1, alpha);
            fireVertex(pose, out, q[6] * -width, length * width, q[7] * width, 0.0f, v0, alpha);
        }
    }

    private static void fireVertex(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z, float u, float v, float alpha) {
        out.vertex(pose.pose(), x, y, z)
                .color(1.0f, 1.0f, 1.0f, alpha)
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(0xF000F0)
                .normal(pose.normal(), 0.0f, 1.0f, 0.0f)
                .endVertex();
    }
}
