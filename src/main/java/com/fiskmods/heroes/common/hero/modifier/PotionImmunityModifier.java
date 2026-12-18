package com.fiskmods.heroes.common.hero.modifier;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * {@code fiskheroes:potion_immunity} — Continuously clears configured status/potion effects.
 */
public class PotionImmunityModifier implements IHeroModifier {
    private static final ResourceLocation ID = new ResourceLocation("fiskheroes", "potion_immunity");

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public void tick(@Nullable LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        if (entity == null || entity.level().isClientSide()) {
            return;
        }
        for (ResourceLocation rl : getConfiguredEffects(entry)) {
            MobEffect effect = ForgeRegistries.MOB_EFFECTS.getValue(rl);
            if (effect != null && entity.hasEffect(effect)) {
                entity.removeEffect(effect);
            }
        }
    }

    public static List<ResourceLocation> getConfiguredEffects(@Nullable ModifierEntry entry) {
        List<ResourceLocation> result = new ArrayList<>();
        if (entry == null) {
            return result;
        }
        JsonObject cfg = entry.getConfig();
        if (cfg != null && cfg.has("potionEffects") && cfg.get("potionEffects").isJsonArray()) {
            JsonArray arr = cfg.getAsJsonArray("potionEffects");
            for (JsonElement elem : arr) {
                if (elem.isJsonPrimitive()) {
                    ResourceLocation rl = ResourceLocation.tryParse(elem.getAsString());
                    if (rl != null) {
                        result.add(rl);
                    }
                }
            }
        }
        return result;
    }
}
