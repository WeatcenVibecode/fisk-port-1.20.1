package com.fiskmods.heroes.common.entity.client;

import com.fiskmods.heroes.client.render.weapon.TrickArrowModels;
import com.fiskmods.heroes.common.projectile.TrickArrowEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nonnull;

/** The original {@code RenderTrickArrow}. */
public class TrickArrowRenderer extends EntityRenderer<TrickArrowEntity> {
    private static final ResourceLocation ARROW_TEXTURE =
            new ResourceLocation("fiskheroes", "textures/heroes/arrow/arrow.png");

    public TrickArrowRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(@Nonnull TrickArrowEntity entity, float entityYaw, float partialTick,
                       @Nonnull PoseStack pose, @Nonnull MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(Mth.lerp(partialTick, entity.yRotO, entity.getYRot()) - 90));
        pose.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(partialTick, entity.xRotO, entity.getXRot())));
        pose.mulPose(Axis.ZP.rotationDegrees(90));
        pose.mulPose(Axis.YP.rotationDegrees(180));
        float shake = entity.shakeTime - partialTick;
        if (shake > 0) {
            pose.mulPose(Axis.ZP.rotationDegrees(-Mth.sin(shake * 3) * shake));
        }
        pose.translate(0, 0.5, 0);
        TrickArrowModels.render(pose, buffers, light, entity.getArrowType(),
                entity.getOwner() instanceof LivingEntity owner ? owner : null, entity.tickCount + partialTick,
                entity.getCargo());
        pose.popPose();
        super.render(entity, entityYaw, partialTick, pose, buffers, light);
    }

    @Nonnull
    @Override
    public ResourceLocation getTextureLocation(@Nonnull TrickArrowEntity entity) {
        return ARROW_TEXTURE;
    }
}
