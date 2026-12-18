package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.google.gson.JsonObject;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * {@code fiskheroes:earthquake} — Sustained seismic tremor pulsing AoE damage and knockback
 * to grounded targets over {@code duration} ticks.
 */
public class EarthquakeModifier extends AbstractAoEModifier {
    public static final String KEY_ACTIVE = "fiskheroes:earthquake";
    public static final String KEY_TICKS = "fiskheroes:earthquake_ticks";

    public EarthquakeModifier() {
        super("earthquake");
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        tickCooldown(data);

        int remaining = data.getInt(KEY_TICKS);
        if (remaining > 0) {
            JsonObject cfg = entry.getConfig();
            if (entity != null && (remaining % 10 == 0 || remaining == 1)) {
                applyRadialAoE(entity, entity.position(), cfg, 1.0f, 20.0f, 1.0f, true);
                if (entity.level() instanceof ServerLevel serverLevel) {
                    float radius = CombatHelper.getFloat(cfg, "radius", 20.0f);
                    serverLevel.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                            entity.getX(), entity.getY() + 0.1, entity.getZ(),
                            12, radius * 0.35, 0.1, radius * 0.35, 0.02);
                }
            }
            int next = remaining - 1;
            data.set(KEY_TICKS, next, false);
            if (next <= 0) {
                data.set(KEY_ACTIVE, false, true);
            }
        } else if (data.getBoolean(KEY_ACTIVE)) {
            data.set(KEY_ACTIVE, false, true);
        }
    }

    public boolean triggerEarthquake(LivingEntity entity, ModifierEntry entry, IHeroData data) {
        if (entity == null || getCooldown(data) > 0 || data.getInt(KEY_TICKS) > 0) return false;

        JsonObject cfg = entry.getConfig();
        int duration = Math.max(1, CombatHelper.getInt(cfg, "duration", 100));
        int cooldown = Math.max(1, CombatHelper.getInt(cfg, "cooldownTime", 160));

        data.set(KEY_ACTIVE, true, true);
        data.set(KEY_TICKS, duration, false);
        setCooldown(data, cooldown);
        applyRadialAoE(entity, entity.position(), cfg, 1.0f, 20.0f, 1.0f, true);
        return true;
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (pressed && matchesKeyBind(entry, keyBindId, "EARTHQUAKE")) {
            triggerEarthquake(player, entry, data);
        }
    }
}
