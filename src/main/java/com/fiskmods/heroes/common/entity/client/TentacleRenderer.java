package com.fiskmods.heroes.common.entity.client;

import com.fiskmods.heroes.common.entity.TentacleEntity;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nonnull;

/** Draws nothing: the arms are drawn from their wearer, along the whole length (see {@code TentacleEffectRenderer}). */
public class TentacleRenderer extends EntityRenderer<TentacleEntity> {
    public TentacleRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Nonnull
    @Override
    @SuppressWarnings("deprecation")
    public ResourceLocation getTextureLocation(@Nonnull TentacleEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
