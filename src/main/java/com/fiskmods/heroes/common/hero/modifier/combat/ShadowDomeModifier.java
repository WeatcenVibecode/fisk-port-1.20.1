package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.google.gson.JsonObject;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * {@code fiskheroes:shadowdome} — Charges over {@code chargeTime} ticks then deploys a dark dome
 * of {@code radius} for {@code duration} ticks, blinding enemies within.
 */
public class ShadowDomeModifier extends AbstractCombatModifier {
    public static final String KEY_LIGHTSOUT = "fiskheroes:lightsout";
    public static final String KEY_LIGHTSOUT_TIMER = "fiskheroes:lightsout_timer";
    public static final String KEY_DURATION_TICKS = "fiskheroes:lightsout_ticks";

    public ShadowDomeModifier() {
        super("shadowdome");
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        JsonObject cfg = entry.getConfig();
        int chargeTime = Math.max(1, CombatHelper.getInt(cfg, "chargeTime", 40));
        int duration = Math.max(1, CombatHelper.getInt(cfg, "duration", 1200));
        double radius = CombatHelper.getDouble(cfg, "radius", 24.0);

        boolean active = data.getBoolean(KEY_LIGHTSOUT);
        float timer = data.getFloat(KEY_LIGHTSOUT_TIMER);

        if (active) {
            if (timer < 1.0f) {
                float next = Math.min(1.0f, timer + (1.0f / chargeTime));
                if (next >= 1.0f - 1e-5f) {
                    next = 1.0f;
                }
                data.set(KEY_LIGHTSOUT_TIMER, next, false);
                if (next >= 1.0f) {
                    data.set(KEY_DURATION_TICKS, duration, false);
                    CombatHelper.playConfiguredSound(entity, cfg, "FORM", 1.0f, 1.0f);
                    CombatEntityHooks.SummonHandler summon = CombatEntityHooks.getSummonHandler();
                    if (summon != null && entity != null) {
                        summon.handleSummon(entity, id, "FORM", cfg, entity.position());
                    }
                }
            } else {
                int remaining = data.getInt(KEY_DURATION_TICKS) - 1;
                data.set(KEY_DURATION_TICKS, Math.max(0, remaining), false);
                if (entity != null && !entity.level().isClientSide() && entity.tickCount % 10 == 0) {
                    applyDomeEffect(entity, radius);
                }
                if (remaining <= 0) {
                    dissolveDome(entity, cfg, data);
                }
            }
        } else if (timer > 0.0f) {
            data.incrementData(KEY_LIGHTSOUT_TIMER, chargeTime, 10, false);
        }
    }

    private void applyDomeEffect(LivingEntity caster, double radius) {
        AABB box = caster.getBoundingBox().inflate(radius);
        List<LivingEntity> targets = caster.level().getEntitiesOfClass(LivingEntity.class, box,
                e -> e != caster && e.isAlive() && !e.isSpectator()
                        && e.position().distanceToSqr(caster.position()) <= radius * radius);
        for (LivingEntity target : targets) {
            target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, false));
        }
        if (caster.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.SMOKE, caster.getX(), caster.getY() + 1.0, caster.getZ(),
                    16, radius * 0.25, 1.5, radius * 0.25, 0.01);
        }
    }

    private void dissolveDome(LivingEntity entity, JsonObject cfg, IHeroData data) {
        data.set(KEY_LIGHTSOUT, false, true);
        data.set(KEY_DURATION_TICKS, 0, false);
        data.set(KEY_LIGHTSOUT_TIMER, 0.0f, false);
        CombatHelper.playConfiguredSound(entity, cfg, "DISSOLVE", 1.0f, 1.0f);
        CombatEntityHooks.SummonHandler summon = CombatEntityHooks.getSummonHandler();
        if (summon != null) {
            summon.handleSummon(entity, id, "DISSOLVE", cfg, entity.position());
        }
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (!pressed || !matchesKeyBind(entry, keyBindId, "SHADOWDOME")) return;
        JsonObject cfg = entry.getConfig();
        if (data.getBoolean(KEY_LIGHTSOUT)) {
            dissolveDome(player, cfg, data);
        } else {
            data.set(KEY_LIGHTSOUT, true, true);
            CombatHelper.playConfiguredSound(player, cfg, "CAST", 0.9f, 1.0f);
        }
    }
}
