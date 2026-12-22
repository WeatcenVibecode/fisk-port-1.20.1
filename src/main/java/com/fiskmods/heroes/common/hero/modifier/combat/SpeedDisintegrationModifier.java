package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;

/**
 * {@code fiskheroes:speed_disintegration} — Velocity-9 cellular breakdown that periodically
 * drains health when running at extreme speed based on {@code factor}.
 */
public class SpeedDisintegrationModifier extends AbstractCombatModifier {
    private static final String KEY_DISTANCE = "fiskheroes:disintegration_distance";
    private static final String KEY_PREV = "fiskheroes:disintegration_prev_";
    private static final String KEY_TRACKING = "fiskheroes:disintegration_tracking";

    public SpeedDisintegrationModifier() {
        super("speed_disintegration");
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        if (entity.level().isClientSide()) {
            return;
        }
        // Original ModifierSpeedDisintegration: a health point for every "factor" blocks run. A block is taken off
        // the count each tick, so only running faster than that adds up
        double x = data.getFloat(KEY_PREV + "x"), y = data.getFloat(KEY_PREV + "y"), z = data.getFloat(KEY_PREV + "z");
        float distance = data.getFloat(KEY_DISTANCE);
        if (data.getBoolean("fiskheroes:speeding") && data.getBoolean(KEY_TRACKING)) {
            distance += (float) Math.sqrt(entity.distanceToSqr(x, y, z));
            float factor = Math.max(1.0f, CombatHelper.getFloat(entry.getConfig(), "factor", 30.0f));
            while (distance >= factor) {
                distance -= factor;
                entity.invulnerableTime = 0;
                var motion = entity.getDeltaMovement();
                entity.hurt(entity.level().damageSources().magic(), 1.0f);
                entity.setDeltaMovement(motion);
                if (entity.level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, entity.getX(), entity.getY() + 1.0, entity.getZ(),
                            6, 0.25, 0.4, 0.25, 0.05);
                }
            }
        }
        data.set(KEY_DISTANCE, Math.max(distance - 1.0f, 0.0f), false);
        data.set(KEY_PREV + "x", (float) entity.getX(), false);
        data.set(KEY_PREV + "y", (float) entity.getY(), false);
        data.set(KEY_PREV + "z", (float) entity.getZ(), false);
        data.set(KEY_TRACKING, data.getBoolean("fiskheroes:speeding"), false);
    }
}
