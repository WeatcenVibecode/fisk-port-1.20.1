package com.fiskmods.heroes.common.entity.client;

import com.fiskmods.heroes.common.projectile.EnergyProjectileEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import javax.annotation.Nonnull;

/**
 * 1.20.1 client renderer for {@link EnergyProjectileEntity}, rendering elongated glowing
 * laser bolts for repulsors/beams/bolts and glowing energy cores for fireballs/icicles/blasts.
 */
public class EnergyProjectileRenderer extends EntityRenderer<EnergyProjectileEntity> {
    public EnergyProjectileRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(
            @Nonnull EnergyProjectileEntity entity,
            float entityYaw,
            float partialTick,
            @Nonnull PoseStack poseStack,
            @Nonnull MultiBufferSource buffer,
            int packedLight
    ) {
        poseStack.pushPose();
        float scale = entity.getRenderScale();
        poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(partialTick, entity.yRotO, entity.getYRot()) - 90.0f));
        poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(partialTick, entity.xRotO, entity.getXRot())));

        EnergyProjectileEntity.Kind kind = entity.getKind();
        if (kind == EnergyProjectileEntity.Kind.REPULSOR
                || kind == EnergyProjectileEntity.Kind.BEAM
                || kind == EnergyProjectileEntity.Kind.BOLT) {
            float halfLen = (kind == EnergyProjectileEntity.Kind.REPULSOR ? 0.85f : 0.65f) * scale;
            float coreRad = 0.032f * scale;
            float midRad = 0.068f * scale;
            float outerRad = 0.115f * scale;

            RendererHelper.drawColoredBox(poseStack, buffer, halfLen, coreRad, coreRad,
                    0xFFFFFF, 255, LightTexture.FULL_BRIGHT);
            RendererHelper.drawColoredBox(poseStack, buffer, halfLen * 1.05f, midRad, midRad,
                    entity.getColor(), 195, LightTexture.FULL_BRIGHT);
            RendererHelper.drawColoredBox(poseStack, buffer, halfLen * 1.12f, outerRad, outerRad,
                    entity.getColor(), 85, LightTexture.FULL_BRIGHT);
        } else {
            float length = 0.22f * scale;
            float radius = 0.14f * scale;
            RendererHelper.drawColoredBox(poseStack, buffer, length * 0.65f, radius * 0.65f, radius * 0.65f,
                    0xFFFFFF, 245, LightTexture.FULL_BRIGHT);
            RendererHelper.drawColoredBox(poseStack, buffer, length, radius, radius,
                    entity.getColor(), 170, LightTexture.FULL_BRIGHT);
        }

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    @Nonnull
    @Override
    public ResourceLocation getTextureLocation(@Nonnull EnergyProjectileEntity entity) {
        return RendererHelper.WHITE_TEXTURE;
    }
}
