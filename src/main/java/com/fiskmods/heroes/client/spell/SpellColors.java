package com.fiskmods.heroes.client.spell;

import com.fiskmods.heroes.client.pack.HeroRenderer;
import com.fiskmods.heroes.client.pack.HeroRendererRegistry;
import com.fiskmods.heroes.client.pack.RenderScriptObjects;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nullable;
import java.util.function.Function;

/** The colours a suit's renderer gives its spells (original {@code RenderPropSpellcasting}). */
public final class SpellColors {
    private SpellColors() {}

    public static int of(@Nullable LivingEntity entity,
                         Function<RenderScriptObjects.RenderProperty, RenderScriptObjects.ColorRef> color, int fallback) {
        Hero hero = entity == null ? null : HeroHelper.getHero(entity);
        HeroRenderer renderer = hero == null ? null : HeroRendererRegistry.get(hero.getId());
        if (renderer == null) {
            return fallback;
        }
        for (RenderScriptObjects.RenderProperty property : renderer.getBoundProperties()) {
            if ("fiskheroes:spellcasting".equals(property.type) && color.apply(property).rgb != 0xFFFFFF) {
                return color.apply(property).rgb;
            }
        }
        return fallback;
    }
}
