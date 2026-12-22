package com.fiskmods.heroes.common.entity.client;

import com.fiskmods.heroes.common.projectile.ThrownShieldEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.fiskmods.heroes.client.render.weapon.HeroWeaponRenderer;
import net.minecraft.util.Mth;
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
        // Original RenderThrownShield
        poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(partialTick, entity.yRotO, entity.getYRot()) - 90.0f));
        poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(partialTick, entity.xRotO, entity.getXRot())));
        poseStack.mulPose(Axis.XP.rotationDegrees(180.0f));
        poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(partialTick, entity.prevSpinTime, entity.spinTime) * 32.0f));
        HeroWeaponRenderer.instance().onSuit(poseStack, buffer, entity.getShieldStack(), entity.thrower(), packedLight,
                partialTick);
        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    @Nonnull
    @Override
    public ResourceLocation getTextureLocation(@Nonnull ThrownShieldEntity entity) {
        return RendererHelper.WHITE_TEXTURE;
    }
}
