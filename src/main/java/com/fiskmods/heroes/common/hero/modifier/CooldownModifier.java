package com.fiskmods.heroes.common.hero.modifier;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

public class CooldownModifier implements IHeroModifier {
    private static final ResourceLocation ID = new ResourceLocation("fiskheroes", "cooldown");

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        if (!entry.getConfig().has("cooldown") || !entry.getConfig().get("cooldown").isJsonObject()) return;
        JsonObject cd = entry.getConfig().getAsJsonObject("cooldown");
        if (!cd.has("cooldownData")) return;

        String cooldownData = cd.get("cooldownData").getAsString();
        String toggleData = cd.has("toggleData") ? cd.get("toggleData").getAsString() : null;
        int duration = cd.has("duration") ? Math.max(1, cd.get("duration").getAsInt()) : 200;
        float recovery = cd.has("recovery") ? cd.get("recovery").getAsFloat() : 1.0f;

        boolean active = toggleData != null && data.getBoolean(toggleData);
        float current = data.getFloat(cooldownData);
        if (active) {
            float next = Math.min(1.0f, current + (1.0f / duration));
            if (next != current) {
                data.set(cooldownData, next, false);
            }
            if (next >= 1.0f && toggleData != null) {
                com.fiskmods.heroes.FiskHeroesMod.LOGGER.info("[FiskHeroes] Cooldown timeout: {} reached 1.0 (duration={}, prev={}), turning off {}",
                        cooldownData, duration, current, toggleData);
                data.set(toggleData, false, true);
            }
        } else if (current > 0.0f) {
            float next = Math.max(0.0f, current - (recovery / duration));
            if (next != current) {
                data.set(cooldownData, next, false);
            }
        }
    }
}
