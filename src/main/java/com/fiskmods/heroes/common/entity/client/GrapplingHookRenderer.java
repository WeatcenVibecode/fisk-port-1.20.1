package com.fiskmods.heroes.common.entity.client;

import com.fiskmods.heroes.common.projectile.GrapplingHookEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nonnull;

/**
 * 1.20.1 client renderer for {@link GrapplingHookEntity} drawing the anchor head
 * and continuous tether line back to the owner.
 */
public class GrapplingHookRenderer extends EntityRenderer<GrapplingHookEntity> {
    public GrapplingHookRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(
            @Nonnull GrapplingHookEntity entity,
            float entityYaw,
            float partialTick,
            @Nonnull PoseStack poseStack,
            @Nonnull MultiBufferSource buffer,
            int packedLight
    ) {
        poseStack.pushPose();
        RendererHelper.drawColoredBox(poseStack, buffer, 0.1f, 0.1f, 0.1f, entity.getColor(), 255, packedLight);

        Entity owner = entity.getOwner();
        if (owner != null) {
            Vec3 hookPos = entity.getPosition(partialTick);
            Vec3 handPos = owner.getPosition(partialTick).add(0.0, owner.getBbHeight() * 0.6, 0.0);
            Vec3 relativeOwner = handPos.subtract(hookPos);
            RendererHelper.drawLineSegment(poseStack, buffer, Vec3.ZERO, relativeOwner, entity.getColor(), 255);
        }

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    @Nonnull
    @Override
    public ResourceLocation getTextureLocation(@Nonnull GrapplingHookEntity entity) {
        return RendererHelper.WHITE_TEXTURE;
    }
}
