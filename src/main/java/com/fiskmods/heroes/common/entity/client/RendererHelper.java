package com.fiskmods.heroes.common.entity.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Shared 1.20.1 geometry and color helpers for entity renderers.
 */
final class RendererHelper {
    static final ResourceLocation WHITE_TEXTURE =
            new ResourceLocation("minecraft", "textures/misc/white.png");

    private RendererHelper() {}

    static void drawColoredBox(
            PoseStack poseStack,
            MultiBufferSource buffer,
            float halfX,
            float halfY,
            float halfZ,
            int rgb,
            int alpha,
            int packedLight
    ) {
        drawBoxWithType(poseStack, buffer, RenderType.entityTranslucent(WHITE_TEXTURE),
                halfX, halfY, halfZ, rgb, alpha, packedLight);
    }

    static void drawEmissiveBox(
            PoseStack poseStack,
            MultiBufferSource buffer,
            float halfX,
            float halfY,
            float halfZ,
            int rgb,
            int alpha,
            boolean additive
    ) {
        RenderType rt = additive ? RenderType.eyes(WHITE_TEXTURE) : com.fiskmods.heroes.client.render.FiskRenderTypes.beamCore(WHITE_TEXTURE);
        drawBoxWithType(poseStack, buffer, rt, halfX, halfY, halfZ, rgb, alpha, LightTexture.FULL_BRIGHT);
    }

    private static void drawBoxWithType(
            PoseStack poseStack,
            MultiBufferSource buffer,
            RenderType renderType,
            float halfX,
            float halfY,
            float halfZ,
            int rgb,
            int alpha,
            int packedLight
    ) {
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;

        VertexConsumer vc = buffer.getBuffer(renderType);
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        Matrix3f norm = pose.normal();

        // Front (+Z) & Back (-Z)
        addQuad(vc, mat, norm, -halfX, -halfY, halfZ, halfX, -halfY, halfZ, halfX, halfY, halfZ, -halfX, halfY, halfZ, 0, 0, 1, r, g, b, alpha, packedLight);
        addQuad(vc, mat, norm, halfX, -halfY, -halfZ, -halfX, -halfY, -halfZ, -halfX, halfY, -halfZ, halfX, halfY, -halfZ, 0, 0, -1, r, g, b, alpha, packedLight);
        // Top (+Y) & Bottom (-Y)
        addQuad(vc, mat, norm, -halfX, halfY, halfZ, halfX, halfY, halfZ, halfX, halfY, -halfZ, -halfX, halfY, -halfZ, 0, 1, 0, r, g, b, alpha, packedLight);
        addQuad(vc, mat, norm, -halfX, -halfY, -halfZ, halfX, -halfY, -halfZ, halfX, -halfY, halfZ, -halfX, -halfY, halfZ, 0, -1, 0, r, g, b, alpha, packedLight);
        // Right (+X) & Left (-X)
        addQuad(vc, mat, norm, halfX, -halfY, halfZ, halfX, -halfY, -halfZ, halfX, halfY, -halfZ, halfX, halfY, halfZ, 1, 0, 0, r, g, b, alpha, packedLight);
        addQuad(vc, mat, norm, -halfX, -halfY, -halfZ, -halfX, -halfY, halfZ, -halfX, halfY, halfZ, -halfX, halfY, -halfZ, -1, 0, 0, r, g, b, alpha, packedLight);
    }

    static void drawLineSegment(
            PoseStack poseStack,
            MultiBufferSource buffer,
            Vec3 start,
            Vec3 end,
            int rgb,
            int alpha
    ) {
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;

        Vec3 delta = end.subtract(start);
        float len = (float) Math.max(1e-4, delta.length());
        float nx = (float) (delta.x / len);
        float ny = (float) (delta.y / len);
        float nz = (float) (delta.z / len);

        VertexConsumer vc = buffer.getBuffer(RenderType.lines());
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        Matrix3f norm = pose.normal();

        vc.vertex(mat, (float) start.x, (float) start.y, (float) start.z)
                .color(r, g, b, alpha)
                .normal(norm, nx, ny, nz)
                .endVertex();
        vc.vertex(mat, (float) end.x, (float) end.y, (float) end.z)
                .color(r, g, b, alpha)
                .normal(norm, nx, ny, nz)
                .endVertex();
    }

    private static void addQuad(
            VertexConsumer vc,
            Matrix4f mat,
            Matrix3f norm,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            float nx, float ny, float nz,
            int r, int g, int b, int a,
            int packedLight
    ) {
        vc.vertex(mat, x0, y0, z0).color(r, g, b, a).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(packedLight).normal(norm, nx, ny, nz).endVertex();
        vc.vertex(mat, x1, y1, z1).color(r, g, b, a).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(packedLight).normal(norm, nx, ny, nz).endVertex();
        vc.vertex(mat, x2, y2, z2).color(r, g, b, a).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(packedLight).normal(norm, nx, ny, nz).endVertex();
        vc.vertex(mat, x3, y3, z3).color(r, g, b, a).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(packedLight).normal(norm, nx, ny, nz).endVertex();
    }
}
