package com.fiskmods.heroes.common.hero.modifier;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.modifier.combat.CombatHelper;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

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

        if (!active) {
            if (entity instanceof Player player && !player.isCreative() && !player.isSpectator()
                    && (player.getAbilities().mayfly || player.getAbilities().flying)
                    && data.getBoolean("fiskheroes:flying")) {
                player.getAbilities().flying = false;
                player.getAbilities().mayfly = false;
                player.onUpdateAbilities();
            }
            data.set("fiskheroes:shield", false, false);
            data.set("fiskheroes:shield_blocking", false, false);
            data.set("fiskheroes:blade", false, false);
            data.set("fiskheroes:aiming", false, false);
            data.set("fiskheroes:beam_charging", false, false);
            data.set("fiskheroes:beam_shooting", false, false);
            data.set("fiskheroes:flying", false, false);
            data.set("fiskheroes:mask_open", false, false);
            data.incrementData("fiskheroes:shield_timer", 10, false);
            data.incrementData("fiskheroes:shield_blocking_timer", 5, false);
            data.incrementData("fiskheroes:blade_timer", 8, false);
            data.incrementData("fiskheroes:aiming_timer", 4, false);
            data.incrementData("fiskheroes:aimed_timer", 10, false);
            data.incrementData("fiskheroes:beam_charge", 4, false);
        }
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (!pressed) return;
        String boundKey = entry.getConfig().has("key") ? entry.getConfig().get("key").getAsString() : "TRANSFORM";
        if (!keyBindId.equals(boundKey)) return;

        if (data.getBoolean("fiskheroes:mask_open")
                || data.getFloat("fiskheroes:mask_open_timer") > 0.0f
                || data.getFloat("fiskheroes:mask_open_timer2") > 0.0f) {
            return;
        }
        String toggleData = "fiskheroes:dyn/nanites";
        if (entry.getConfig().has("transformation") && entry.getConfig().get("transformation").isJsonObject()) {
            JsonObject t = entry.getConfig().getAsJsonObject("transformation");
            if (t.has("toggleData")) {
                toggleData = t.get("toggleData").getAsString();
            }
        }
        boolean next = !data.getBoolean(toggleData);
        com.fiskmods.heroes.FiskHeroesMod.LOGGER.info("[FiskHeroes] Transformation toggle: {} -> {} (key={})", toggleData, next, keyBindId);
        data.set(toggleData, next, true);
        CombatHelper.playConfiguredSound(player, entry.getConfig(), next ? "ENABLE" : "DISABLE", 0.9f, 1.0f);
    }
}
