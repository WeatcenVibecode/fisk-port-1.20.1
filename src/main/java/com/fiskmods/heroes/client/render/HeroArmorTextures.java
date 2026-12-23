package com.fiskmods.heroes.client.render;

import com.fiskmods.heroes.client.pack.HeroRenderer;
import com.fiskmods.heroes.client.pack.RenderEntityProxy;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.item.SuperheroArmorItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;

import javax.annotation.Nullable;

/** The two textures a suit piece is drawn with and the passes that draw them. */
record HeroArmorTextures(@Nullable ResourceLocation base, @Nullable ResourceLocation lights) {

    /** Draws some model parts into {@code vc}. */
    @FunctionalInterface
    interface Parts {
        void draw(VertexConsumer vc, int light, int overlay, float alpha);
    }

    static HeroArmorTextures resolve(@Nullable HeroRenderer renderer, RenderEntityProxy proxy, Hero hero, EquipmentSlot slot) {
        String layer = switch (slot) {
            case HEAD -> "HELMET";
            case LEGS -> "LEGGINGS";
            case FEET -> "BOOTS";
            default -> "CHESTPLATE";
        };
        ResourceLocation base = renderer == null ? null : existing(renderer.resolveTexture(proxy, layer), proxy);
        if (base == null) {
            base = existing(SuperheroArmorItem.resolveFallbackHeroTexture(hero, slot), proxy);
        }
        return new HeroArmorTextures(base,
                renderer == null ? null : existing(renderer.resolveLightsTexture(proxy, layer), proxy));
    }

    @Nullable
    private static ResourceLocation existing(@Nullable ResourceLocation texture, RenderEntityProxy proxy) {
        if (texture == null) {
            return null;
        }
        ResourceLocation resolved = DynamicTxTextureManager.resolve(texture, proxy);
        return resolved != null && (DynamicTxTextureManager.isGenerated(resolved)
                || Minecraft.getInstance().getResourceManager().getResource(resolved).isPresent()) ? resolved : null;
    }

    void draw(MultiBufferSource buffers, int packedLight, int overlay, float opacity, Parts parts) {
        if (base != null) {
            parts.draw(buffers.getBuffer(FiskRenderTypes.armor(base, opacity >= 0.75f)), packedLight, overlay, opacity);
        }
        if (lights != null) {
            parts.draw(buffers.getBuffer(FiskRenderTypes.armorLights(lights)), LightTexture.FULL_BRIGHT, overlay, opacity);
            if (opacity >= 0.75f) {
                parts.draw(buffers.getBuffer(FiskRenderTypes.armorLightsDepth(lights)), LightTexture.FULL_BRIGHT, overlay, 1.0f);
            }
        }
    }
}
