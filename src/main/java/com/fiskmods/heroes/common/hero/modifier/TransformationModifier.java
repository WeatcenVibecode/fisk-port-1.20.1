package com.fiskmods.heroes.common.hero.modifier;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

public class TransformationModifier implements IHeroModifier {
    private static final ResourceLocation ID = new ResourceLocation("fiskheroes", "transformation");

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        if (!entry.getConfig().has("transformation") || !entry.getConfig().get("transformation").isJsonObject()) return;
        JsonObject t = entry.getConfig().getAsJsonObject("transformation");
        String toggleData = t.has("toggleData") ? t.get("toggleData").getAsString() : "fiskheroes:dyn/nanites";
        String timerData = t.has("timerData") ? t.get("timerData").getAsString() : "fiskheroes:dyn/nanite_timer";
        int time = t.has("time") ? t.get("time").getAsInt() : 10;

        boolean active = data.getBoolean(toggleData);
        data.incrementData(timerData, time, active);
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (!pressed) return;
        String boundKey = entry.getConfig().has("key") ? entry.getConfig().get("key").getAsString() : "TRANSFORM";
        if (!keyBindId.equals(boundKey)) return;

        String toggleData = "fiskheroes:dyn/nanites";
        if (entry.getConfig().has("transformation") && entry.getConfig().get("transformation").isJsonObject()) {
            JsonObject t = entry.getConfig().getAsJsonObject("transformation");
            if (t.has("toggleData")) {
                toggleData = t.get("toggleData").getAsString();
            }
        }
        boolean next = !data.getBoolean(toggleData);
        data.set(toggleData, next, true);
    }
}
