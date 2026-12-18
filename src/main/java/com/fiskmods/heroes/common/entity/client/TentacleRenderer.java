package com.fiskmods.heroes.common.entity.client;

import com.fiskmods.heroes.common.entity.TentacleEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nonnull;
import java.util.List;

/**
 * 1.20.1 client renderer for {@link TentacleEntity} drawing articulated Bezier
 * segments and claw/symbiote tip geometry.
 */
public class TentacleRenderer extends EntityRenderer<TentacleEntity> {
    public TentacleRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(
            @Nonnull TentacleEntity entity,
            float entityYaw,
            float partialTick,
            @Nonnull PoseStack poseStack,
            @Nonnull MultiBufferSource buffer,
            int packedLight
    ) {
        List<Vec3> points = entity.computeCurrentSegments();
        if (points.size() < 2) {
            return;
        }

        Vec3 origin = entity.position();
        int bodyColor = entity.isSymbiote() ? 0x111827 : 0x6B7280;
        int accentColor = entity.isSymbiote() ? 0x1F2937 : 0xD97706;

        poseStack.pushPose();
        for (int i = 0; i < points.size() - 1; i++) {
            Vec3 p0 = points.get(i).subtract(origin);
            Vec3 p1 = points.get(i + 1).subtract(origin);
            RendererHelper.drawLineSegment(poseStack, buffer, p0, p1, bodyColor, 255);

            Vec3 mid = p0.add(p1).scale(0.5);
            poseStack.pushPose();
            poseStack.translate(mid.x, mid.y, mid.z);
            float jointSize = (i == points.size() - 2) ? 0.14f : 0.09f;
            int color = (i == points.size() - 2) ? accentColor : bodyColor;
            RendererHelper.drawColoredBox(poseStack, buffer, jointSize, jointSize, jointSize, color, 255, packedLight);
            poseStack.popPose();
        }
        poseStack.popPose();

        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    @Nonnull
    @Override
    public ResourceLocation getTextureLocation(@Nonnull TentacleEntity entity) {
        return RendererHelper.WHITE_TEXTURE;
    }
}
