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
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (!pressed || data == null) return;
        if (!MovementHelper.matchesKey(entry, keyBindId, "INTANGIBILITY")) return;

        boolean next = !data.getBoolean(DATA_INTANGIBLE);
        data.set(DATA_INTANGIBLE, next, true);
    }

    @Override
    public float modifyIncomingDamage(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data, DamageSource source, float amount) {
        if (data == null || !data.getBoolean(DATA_INTANGIBLE) || source == null) {
            return amount;
        }
        boolean isAbsolute = entry != null && MovementHelper.getBoolean(entry.getConfig(), "isAbsolute", false);
        return shouldNegateDamage(isAbsolute, source) ? 0.0f : amount;
    }

    /**
     * Original {@code canTakeDamage}: phasing only keeps the walls from crushing; the absolute kind (vibration) also
     * lets blows and projectiles pass through.
     */
    public static boolean shouldNegateDamage(boolean isAbsolute, DamageSource source) {
        if (source.is(DamageTypes.IN_WALL)) {
            return true;
        }
        // Blows, shots, blasts: whatever another one throws at it passes through
        return isAbsolute && (source.is(DamageTypeTags.IS_PROJECTILE) || source.is(DamageTypeTags.IS_EXPLOSION)
                || isMelee(source) || source.getEntity() != null);
    }

    private static boolean isMelee(DamageSource source) {
        return source.is(DamageTypes.PLAYER_ATTACK) || source.is(DamageTypes.MOB_ATTACK)
                || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO);
    }

    /** An absolutely intangible body cannot strike either. */
    @Override
    public float modifyOutgoingDamage(LivingEntity attacker, LivingEntity target, Hero hero, ModifierEntry entry,
            IHeroData data, DamageSource source, float amount) {
        boolean absolute = entry != null && MovementHelper.getBoolean(entry.getConfig(), "isAbsolute", false);
        return absolute && data != null && data.getBoolean(DATA_INTANGIBLE) && source != null && isMelee(source)
                ? 0.0f : amount;
    }
}
