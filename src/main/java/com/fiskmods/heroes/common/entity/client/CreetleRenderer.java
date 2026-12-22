package com.fiskmods.heroes.common.entity.client;

import com.fiskmods.heroes.common.entity.CreetleEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Original {@code RenderCreetle}: the eyes light up when it is angry. */
public class CreetleRenderer extends MobRenderer<CreetleEntity, CreetleModel> {
    private static final ResourceLocation TEXTURE = new ResourceLocation("fiskheroes", "textures/entity/creetle.png");
    private static final ResourceLocation EYES = new ResourceLocation("fiskheroes", "textures/entity/creetle_eyes.png");

    public CreetleRenderer(EntityRendererProvider.Context context) {
        super(context, new CreetleModel(context.bakeLayer(CreetleModel.LAYER)), 0.35f);
        addLayer(new RenderLayer<CreetleEntity, CreetleModel>(this) {
            @Override
            public void render(PoseStack pose, MultiBufferSource buffers, int light, CreetleEntity entity, float swing,
                               float amount, float partialTick, float age, float yaw, float pitch) {
                if (entity.isAngry()) {
                    VertexConsumer out = buffers.getBuffer(RenderType.eyes(EYES));
                    getParentModel().renderToBuffer(pose, out, 15728880, OverlayTexture.NO_OVERLAY, 1.0f, 1.0f, 1.0f, 1.0f);
                }
            }
        });
    }

    @Override
    protected void scale(CreetleEntity entity, PoseStack pose, float partialTick) {
        float size = entity.getSize();
        pose.scale(size, size, size);
    }

    @Override
    protected float getFlipDegrees(CreetleEntity entity) {
        return 180.0f;
    }

    @Override
    public ResourceLocation getTextureLocation(CreetleEntity entity) {
        return TEXTURE;
    }
}
