package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

/**
 * {@code fiskheroes:shadowform} — Toggles living shadow form, granting night vision,
 * shadow particle aura, and smooth timer progression compatible with {@code fiskheroes:cooldown}.
 */
public class ShadowFormModifier extends AbstractCombatModifier {
    public static final String KEY_ACTIVE = "fiskheroes:shadowform";
    public static final String KEY_TIMER = "fiskheroes:shadowform_timer";

    public ShadowFormModifier() {
        super("shadowform");
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        boolean active = data.getBoolean(KEY_ACTIVE);
        data.incrementData(KEY_TIMER, 5, 5, active);

        if (active && entity != null && !entity.level().isClientSide()) {
            entity.clearFire();
            if (entity.tickCount % 4 == 0 && entity.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.SMOKE, entity.getX(), entity.getY() + 0.9, entity.getZ(),
                        3, 0.3, 0.4, 0.3, 0.01);
            }
        }
    }

    /** Original {@code ModifierShadowForm}: blows, shots and fire go through; blasts hit twice as hard. */
    @Override
    public float modifyIncomingDamage(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data,
                                      net.minecraft.world.damagesource.DamageSource source, float amount) {
        if (!data.getBoolean(KEY_ACTIVE)) {
            return amount;
        }
        if (source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION)) {
            return amount * 2.0f;
        }
        boolean melee = source.is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)
                || source.is(net.minecraft.world.damagesource.DamageTypes.MOB_ATTACK)
                || source.is(net.minecraft.world.damagesource.DamageTypes.MOB_ATTACK_NO_AGGRO);
        boolean phased = melee || source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL)
                || source.is(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE)
                || source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE);
        return phased ? 0.0f : amount;
    }

    /** A shadow's blows do not land. */
    @Override
    public float modifyOutgoingDamage(LivingEntity attacker, LivingEntity target, Hero hero, ModifierEntry entry,
            IHeroData data, net.minecraft.world.damagesource.DamageSource source, float amount) {
        boolean melee = source.getDirectEntity() == attacker;
        return data.getBoolean(KEY_ACTIVE) && melee ? 0.0f : amount;
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (!pressed || !matchesKeyBind(entry, keyBindId, "SHADOWFORM")) return;
        float timer = data.getFloat(KEY_TIMER);
        if (timer > 0.0f && timer < 1.0f) return; // original: only once the transition has finished
        boolean next = !data.getBoolean(KEY_ACTIVE);
        data.set(KEY_ACTIVE, next, true);
    }
}
