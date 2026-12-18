package com.fiskmods.heroes.common.entity.client;

import com.fiskmods.heroes.common.projectile.TrickArrowEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import javax.annotation.Nonnull;

/**
 * 1.20.1 client renderer for {@link TrickArrowEntity} with color-coded trick-tip accent.
 */
public class TrickArrowRenderer extends ArrowRenderer<TrickArrowEntity> {
    private static final ResourceLocation ARROW_TEXTURE =
            ResourceLocation.tryBuild("minecraft", "textures/entity/projectiles/arrow.png");

    public TrickArrowRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(
            @Nonnull TrickArrowEntity entity,
            float entityYaw,
            float partialTick,
            @Nonnull PoseStack poseStack,
            @Nonnull MultiBufferSource buffer,
            int packedLight
    ) {
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);

        // Render colored payload collar on trick arrows (non-normal variants)
        if (entity.getColor() != 0xD8C8A8) {
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(partialTick, entity.yRotO, entity.getYRot()) - 90.0f));
            poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(partialTick, entity.xRotO, entity.getXRot())));
            poseStack.translate(0.28f, 0.0f, 0.0f);
            RendererHelper.drawColoredBox(poseStack, buffer, 0.06f, 0.05f, 0.05f, entity.getColor(), 230, packedLight);
            poseStack.popPose();
        }
    }

    @Nonnull
    @Override
    public ResourceLocation getTextureLocation(@Nonnull TrickArrowEntity entity) {
        return ARROW_TEXTURE;
    }
}
