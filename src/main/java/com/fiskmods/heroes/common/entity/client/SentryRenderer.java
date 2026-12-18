package com.fiskmods.heroes.common.entity.client;

import com.fiskmods.heroes.common.entity.SentryEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nonnull;

/**
 * 1.20.1 client renderer for autonomous {@link SentryEntity} Iron Man armor summons.
 */
public class SentryRenderer extends HumanoidMobRenderer<SentryEntity, HumanoidModel<SentryEntity>> {
    public SentryRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.5f);
    }

    @Override
    public void render(
            @Nonnull SentryEntity entity,
            float entityYaw,
            float partialTick,
            @Nonnull PoseStack poseStack,
            @Nonnull MultiBufferSource buffer,
            int packedLight
    ) {
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);

        // Render glowing arc reactor beacon on chest
        poseStack.pushPose();
        poseStack.translate(0.0f, 1.18f, 0.0f);
        RendererHelper.drawColoredBox(poseStack, buffer, 0.14f, 0.14f, 0.18f, 0x38BDF8, 220, LightTexture.FULL_BRIGHT);
        poseStack.popPose();
    }

    @Nonnull
    @Override
    public ResourceLocation getTextureLocation(@Nonnull SentryEntity entity) {
        return DefaultPlayerSkin.getDefaultSkin(entity.getUUID());
    }
}
