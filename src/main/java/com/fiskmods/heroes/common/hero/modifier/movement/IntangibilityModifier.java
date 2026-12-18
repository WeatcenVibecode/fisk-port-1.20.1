package com.fiskmods.heroes.common.hero.modifier.movement;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.modifier.IHeroModifier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;

/**
 * Intangibility / phasing modifier ({@code fiskheroes:intangibility}).
 * Maintains {@code fiskheroes:intangible} (boolean), extinguishes fire and resets fall distance
 * while active, and negates incoming damage according to {@code isAbsolute}.
 */
public class IntangibilityModifier implements IHeroModifier {
    public static final ResourceLocation ID = MovementHelper.id("intangibility");
    public static final String DATA_INTANGIBLE = "fiskheroes:intangible";

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        if (entity == null || data == null) return;
        if (!data.getBoolean(DATA_INTANGIBLE)) return;

        entity.fallDistance = 0.0f;
        if (entity.isOnFire()) {
            entity.clearFire();
        }
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (!pressed || data == null) return;
        if (!MovementHelper.matchesKey(entry, keyBindId, "INTANGIBILITY")) return;

        boolean next = !data.getBoolean(DATA_INTANGIBLE);
        data.set(DATA_INTANGIBLE, next, true);
        MovementHelper.playSoundEvent(player, hero, entry, next ? "ENABLE" : "DISABLE");
    }

    @Override
    public float modifyIncomingDamage(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data, DamageSource source, float amount) {
        if (data == null || !data.getBoolean(DATA_INTANGIBLE) || source == null) {
            return amount;
        }
        boolean isAbsolute = entry != null && MovementHelper.getBoolean(entry.getConfig(), "isAbsolute", false);
        return shouldNegateDamage(isAbsolute, source) ? 0.0f : amount;
    }

    public static boolean shouldNegateDamage(boolean isAbsolute, DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        if (isAbsolute) {
            return true;
        }
        // Standard intangibility phases through walls, projectiles, explosions, falling, and physical strikes,
        // while remaining vulnerable to elemental/magic/energy hazards (e.g. Martian fire weakness).
        if (source.is(DamageTypes.IN_WALL)
                || source.is(DamageTypeTags.IS_PROJECTILE)
                || source.is(DamageTypeTags.IS_EXPLOSION)
                || source.is(DamageTypeTags.IS_FALL)) {
            return true;
        }
        return !source.is(DamageTypeTags.IS_FIRE)
                && !source.is(DamageTypeTags.IS_LIGHTNING)
                && !source.is(DamageTypeTags.WITCH_RESISTANT_TO);
    }
}
