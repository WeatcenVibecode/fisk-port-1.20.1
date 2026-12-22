package com.fiskmods.heroes.common.entity.client;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.client.render.HeroArmorLayer;
import com.fiskmods.heroes.client.render.HeroArmorModel;
import com.fiskmods.heroes.common.entity.SentryEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nonnull;

/**
 * 1.20.1 client renderer for autonomous {@link SentryEntity} Iron Man armor summons.
 * Renders the equipped suit via {@link HeroArmorLayer} over an invisible base skin.
 */
public class SentryRenderer extends HumanoidMobRenderer<SentryEntity, HumanoidModel<SentryEntity>> {
    private static final ResourceLocation EMPTY_SKIN =
            new ResourceLocation(FiskHeroesMod.MOD_ID, "textures/heroes/empty_armor.png");

    public SentryRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.5f);
        this.addLayer(new HeroArmorLayer<>(this, HeroArmorModel.<SentryEntity>bake()));
    }

    @Override
    protected void scale(@Nonnull SentryEntity entity, @Nonnull PoseStack poseStack, float partialTick) {
        poseStack.scale(0.9375f, 0.9375f, 0.9375f);
    }

    @Nonnull
    @Override
    public ResourceLocation getTextureLocation(@Nonnull SentryEntity entity) {
        return EMPTY_SKIN;
    }
}
