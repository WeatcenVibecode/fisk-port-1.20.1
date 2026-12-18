package com.fiskmods.heroes.common.hero.modifier;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.modifier.combat.CombatHelper;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nullable;

/**
 * {@code fiskheroes:thorns} — Reflects a fraction of incoming melee damage back onto attackers.
 */
public class ThornsModifier implements IHeroModifier {
    private static final ResourceLocation ID = new ResourceLocation("fiskheroes", "thorns");
    private static final ThreadLocal<Boolean> REFLECTING = ThreadLocal.withInitial(() -> Boolean.FALSE);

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
        if (entity == null || entity.level().isClientSide() || source == null || REFLECTING.get()) {
            return amount;
        }
        if (source.is(DamageTypeTags.IS_PROJECTILE) || source.is(DamageTypes.THORNS)) {
            return amount;
        }
        if (!(source.getDirectEntity() instanceof LivingEntity attacker) || attacker == entity || !attacker.isAlive()) {
            return amount;
        }

        JsonObject cfg = entry != null ? entry.getConfig() : null;
        float factor = CombatHelper.getFloat(cfg, "factor", 0.5f);
        float reflected = computeReflectedDamage(amount, factor);

        REFLECTING.set(Boolean.TRUE);
        try {
            attacker.hurt(entity.level().damageSources().thorns(entity), reflected);
            CombatHelper.playConfiguredSound(attacker, cfg, "APPLY", 0.85f, 1.0f);
        } finally {
            REFLECTING.set(Boolean.FALSE);
        }
        return amount;
    }

    public static float computeReflectedDamage(float incomingAmount, float factor) {
        return Math.max(1.0f, incomingAmount * Math.max(0.0f, factor));
    }
}
