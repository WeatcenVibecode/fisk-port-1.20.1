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
    public static final String KEY_TICKS = "fiskheroes:speed_disintegration_ticks";

    public SpeedDisintegrationModifier() {
        super("speed_disintegration");
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        if (entity.level().isClientSide() || !data.getBoolean("fiskheroes:speeding")) {
            return;
        }
        int factor = Math.max(1, CombatHelper.getInt(entry.getConfig(), "factor", 30));
        int ticks = data.getInt(KEY_TICKS) + 1;
        if (ticks >= factor) {
            data.set(KEY_TICKS, 0, false);
            if (entity.getHealth() > 1.0f) {
                entity.hurt(entity.level().damageSources().magic(), 1.0f);
            }
            if (entity.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, entity.getX(), entity.getY() + 1.0, entity.getZ(),
                        6, 0.25, 0.4, 0.25, 0.05);
            }
        } else {
            data.set(KEY_TICKS, ticks, false);
        }
    }
}
