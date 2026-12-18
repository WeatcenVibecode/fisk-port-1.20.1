package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * {@code fiskheroes:energy_projection} — Continuous energy/cosmic beam projected while held.
 */
public class EnergyProjectionModifier extends AbstractBeamModifier {
    public static final String KEY_ACTIVE = "fiskheroes:energy_projection";
    public static final String KEY_TIMER = "fiskheroes:energy_projection_timer";

    public EnergyProjectionModifier() {
        super("energy_projection");
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        boolean active = data.getBoolean(KEY_ACTIVE);
        data.incrementData(KEY_TIMER, 4, 4, active);
        if (active) {
            fireBeamTick(entity, entry, data, ParticleTypes.END_ROD, true);
        }
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (matchesKeyBind(entry, keyBindId, "ENERGY_PROJECTION")) {
            boolean prev = data.getBoolean(KEY_ACTIVE);
            data.set(KEY_ACTIVE, pressed, true);
            if (pressed && !prev) {
                CombatHelper.playConfiguredSound(player, entry.getConfig(), "SHOOT", 0.9f, 1.0f);
            } else if (!pressed && prev) {
                CombatHelper.playConfiguredSound(player, entry.getConfig(), "SHOOT_STOP", 0.9f, 1.0f);
            }
        } else if ("AIM".equals(keyBindId) && !pressed && data.getBoolean(KEY_ACTIVE)) {
            data.set(KEY_ACTIVE, false, true);
            CombatHelper.playConfiguredSound(player, entry.getConfig(), "SHOOT_STOP", 0.9f, 1.0f);
        }
    }

    @Override
    protected double defaultRange() {
        return 10.0;
    }

    @Override
    protected float defaultDamage() {
        return 3.0f;
    }
}
