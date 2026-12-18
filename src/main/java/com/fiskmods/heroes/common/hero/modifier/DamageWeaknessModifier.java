package com.fiskmods.heroes.common.hero.modifier;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.modifier.combat.CombatHelper;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nullable;

/**
 * {@code fiskheroes:damage_weakness} — Multiplies incoming damage matching {@code damageType} by {@code factor}.
 */
public class DamageWeaknessModifier implements IHeroModifier {
    private static final ResourceLocation ID = new ResourceLocation("fiskheroes", "damage_weakness");

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public float modifyIncomingDamage(
            @Nullable LivingEntity entity,
            Hero hero,
            ModifierEntry entry,
            IHeroData data,
            @Nullable DamageSource source,
            float amount
    ) {
        if (entry == null) {
            return amount;
        }
        JsonObject cfg = entry.getConfig();
        String damageType = CombatHelper.getString(cfg, "damageType", "");
        float factor = CombatHelper.getFloat(cfg, "factor", 2.0f);

        if (DamageDefenseModifier.matchesType(source, damageType, data)) {
            if (entity != null) {
                CombatHelper.playConfiguredSound(entity, cfg, "APPLY", 0.9f, 1.0f);
            }
            return amount * factor;
        }
        return amount;
    }
}
