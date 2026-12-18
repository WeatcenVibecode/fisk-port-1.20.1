package com.fiskmods.heroes.common.hero.modifier;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.modifier.combat.CombatHelper;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nullable;

/**
 * {@code fiskheroes:damage_bonus} — Adds bonus melee damage scaled by a fractional hero data bar
 * (such as {@code fiskheroes:cryo_charge}) and optionally consumes charges per hit.
 */
public class DamageBonusModifier implements IHeroModifier {
    private static final ResourceLocation ID = new ResourceLocation("fiskheroes", "damage_bonus");

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public float modifyOutgoingDamage(
            @Nullable LivingEntity attacker,
            @Nullable LivingEntity target,
            Hero hero,
            ModifierEntry entry,
            IHeroData data,
            @Nullable DamageSource source,
            float amount
    ) {
        if (entry == null || data == null) {
            return amount;
        }
        if (attacker != null && attacker.level().isClientSide()) {
            return amount;
        }
        if (source != null && attacker != null) {
            if (source.getDirectEntity() != attacker || source.is(DamageTypeTags.IS_PROJECTILE)) {
                return amount;
            }
        }

        JsonObject cfg = entry.getConfig();
        float bonusAmount = CombatHelper.getFloat(cfg, "amount", 0.0f);
        JsonObject bonusCfg = CombatHelper.getObject(cfg, "damageBonus");
        String dataKey = CombatHelper.getString(bonusCfg, "data", "fiskheroes:cryo_charge");
        int uses = CombatHelper.getInt(bonusCfg, "uses", -1);

        float charge = data.getFloat(dataKey);
        if (charge <= 0.0f || bonusAmount == 0.0f) {
            return amount;
        }

        if (uses > 0) {
            float next = Math.max(0.0f, (int) (charge * uses - 1.0f) / (float) uses);
            data.set(dataKey, next, true);
        }

        return amount + bonusAmount * charge;
    }
}
