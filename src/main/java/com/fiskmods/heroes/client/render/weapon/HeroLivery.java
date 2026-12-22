package com.fiskmods.heroes.client.render.weapon;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.client.pack.HeroRenderer;
import com.fiskmods.heroes.client.pack.HeroRendererRegistry;
import com.fiskmods.heroes.client.pack.RenderEntityProxy;
import com.fiskmods.heroes.client.pack.RenderScriptObjects;
import com.fiskmods.heroes.client.render.ClientRenderEntityBridge;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nullable;

/**
 * Original {@code LiveryRenderer}: the suit a weapon's wearer has on may repaint it, through a
 * {@code fiskheroes:livery} property of its renderer with a matching weapon type.
 */
public record HeroLivery(ResourceLocation texture, @Nullable ResourceLocation lights) {
    public static HeroLivery of(@Nullable LivingEntity entity, String weaponType, HeroLivery fallback) {
        Hero hero = entity == null ? null : HeroHelper.getHero(entity);
        HeroRenderer renderer = hero == null ? null : HeroRendererRegistry.get(hero.getId());
        if (renderer == null) {
            return fallback;
        }
        RenderEntityProxy proxy = null;
        for (RenderScriptObjects.RenderProperty property : renderer.getBoundProperties()) {
            if (!"fiskheroes:livery".equals(property.type) || !weaponType.equals(property.weaponType)) {
                continue;
            }
            if (proxy == null) {
                IHeroData data = HeroDataProvider.get(entity).orElse(null);
                if (data == null) {
                    return fallback;
                }
                proxy = ClientRenderEntityBridge.createRenderProxy(entity, data, 1.0f);
            }
            if (property.isConditionMet(proxy)) {
                ResourceLocation texture = renderer.resolveTextureKey(property.texture.baseKey);
                return texture == null ? fallback
                        : new HeroLivery(texture, renderer.resolveTextureKey(property.texture.lightsKey));
            }
        }
        return fallback;
    }

    static HeroLivery model(String name) {
        return new HeroLivery(location("textures/models/" + name + ".png"), null);
    }

    static HeroLivery modelWithLights(String name) {
        return new HeroLivery(location("textures/models/" + name + ".png"), location("textures/models/" + name + "_lights.png"));
    }

    private static ResourceLocation location(String path) {
        return new ResourceLocation(FiskHeroesMod.MOD_ID, path);
    }
}
