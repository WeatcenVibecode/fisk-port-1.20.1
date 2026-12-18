package com.fiskmods.heroes.common.entity.client;

import com.fiskmods.heroes.common.projectile.ThrownShieldEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nonnull;

/**
 * 1.20.1 client renderer for {@link ThrownShieldEntity} rendering a spinning
 * concentric Vibranium disc in Captain America / stealth / Vibranium colors.
 */
public class ThrownShieldRenderer extends EntityRenderer<ThrownShieldEntity> {
    public ThrownShieldRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(
            @Nonnull ThrownShieldEntity entity,
            float entityYaw,
            float partialTick,
            @Nonnull PoseStack poseStack,
            @Nonnull MultiBufferSource buffer,
            int packedLight
    ) {
        poseStack.pushPose();
        float spin = (entity.tickCount + partialTick) * 32.0f;
        poseStack.mulPose(Axis.YP.rotationDegrees(spin));

        String variant = entity.getVariant();
        int outerColor = "stealth".equalsIgnoreCase(variant) ? 0x1E3A8A : 0xDC2626;
        int innerColor = "stealth".equalsIgnoreCase(variant) ? 0x94A3B8 : 0xF8FAFC;
        int centerColor = "stealth".equalsIgnoreCase(variant) ? 0x0F172A : 0x1D4ED8;

        RendererHelper.drawColoredBox(poseStack, buffer, 0.42f, 0.045f, 0.42f, outerColor, 255, packedLight);
        poseStack.translate(0.0f, 0.01f, 0.0f);
        RendererHelper.drawColoredBox(poseStack, buffer, 0.28f, 0.048f, 0.28f, innerColor, 255, packedLight);
        poseStack.translate(0.0f, 0.01f, 0.0f);
        RendererHelper.drawColoredBox(poseStack, buffer, 0.14f, 0.052f, 0.14f, centerColor, 255, packedLight);

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    @Nonnull
    @Override
    public ResourceLocation getTextureLocation(@Nonnull ThrownShieldEntity entity) {
        return RendererHelper.WHITE_TEXTURE;
    }
}
