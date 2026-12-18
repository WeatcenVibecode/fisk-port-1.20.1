package com.fiskmods.heroes.common.entity.client;

import com.fiskmods.heroes.common.entity.ShadowDomeEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nonnull;

/**
 * 1.20.1 client renderer for {@link ShadowDomeEntity} drawing translucent
 * dark-violet wireframe latitude/longitude arcs matching its effective radius.
 */
public class ShadowDomeRenderer extends EntityRenderer<ShadowDomeEntity> {
    private static final int RING_SEGMENTS = 24;
    private static final int SHADOW_COLOR = 0x1E1B2E;

    public ShadowDomeRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(
            @Nonnull ShadowDomeEntity entity,
            float entityYaw,
            float partialTick,
            @Nonnull PoseStack poseStack,
            @Nonnull MultiBufferSource buffer,
            int packedLight
    ) {
        float radius = entity.getCurrentRadius();
        if (radius <= 0.1f) {
            return;
        }

        poseStack.pushPose();
        // Central shadow anchor core
        RendererHelper.drawColoredBox(poseStack, buffer, 0.35f, 0.35f, 0.35f, SHADOW_COLOR, 200, LightTexture.FULL_BRIGHT);

        // Draw 3 orthogonal sphere boundary rings to visualize dome bounds cleanly
        drawRing(poseStack, buffer, radius, 0);
        drawRing(poseStack, buffer, radius, 1);
        drawRing(poseStack, buffer, radius, 2);

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    private static void drawRing(PoseStack poseStack, MultiBufferSource buffer, float radius, int plane) {
        for (int i = 0; i < RING_SEGMENTS; i++) {
            double a0 = (2.0 * Math.PI * i) / RING_SEGMENTS;
            double a1 = (2.0 * Math.PI * (i + 1)) / RING_SEGMENTS;
            Vec3 p0 = ringPoint(radius, a0, plane);
            Vec3 p1 = ringPoint(radius, a1, plane);
            RendererHelper.drawLineSegment(poseStack, buffer, p0, p1, 0x33334D, 180);
        }
    }

    private static Vec3 ringPoint(float r, double angle, int plane) {
        double c = Math.cos(angle) * r;
        double s = Math.sin(angle) * r;
        return switch (plane) {
            case 0 -> new Vec3(c, 0.0, s);
            case 1 -> new Vec3(c, s, 0.0);
            default -> new Vec3(0.0, s, c);
        };
    }

    @Nonnull
    @Override
    public ResourceLocation getTextureLocation(@Nonnull ShadowDomeEntity entity) {
        return RendererHelper.WHITE_TEXTURE;
    }
}
