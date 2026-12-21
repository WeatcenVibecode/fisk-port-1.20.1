package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.google.gson.JsonObject;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * {@code fiskheroes:charged_beam} — Charges up over {@code chargeTime} ticks while held,
 * fires a high-power continuous beam for {@code duration} ticks, then enters {@code cooldownTime}.
 */
public class ChargedBeamModifier extends AbstractBeamModifier {
    public static final String KEY_CHARGING = "fiskheroes:beam_charging";
    public static final String KEY_CHARGE = "fiskheroes:beam_charge";
    public static final String KEY_SHOOTING = "fiskheroes:beam_shooting";
    public static final String KEY_SHOOT_TICKS = "fiskheroes:beam_shoot_ticks";

    public ChargedBeamModifier() {
        super("charged_beam");
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        tickCooldown(data);

        JsonObject cfg = entry.getConfig();
        int chargeTime = Math.max(1, CombatHelper.getInt(cfg, "chargeTime", 20));
        int duration = Math.max(1, CombatHelper.getInt(cfg, "duration", 40));
        int cooldownTime = Math.max(1, CombatHelper.getInt(cfg, "cooldownTime", 40));

        boolean charging = data.getBoolean(KEY_CHARGING);
        boolean shooting = data.getBoolean(KEY_SHOOTING);
        float charge = data.getFloat(KEY_CHARGE);

        if (charging && getCooldown(data) == 0) {
            if (!shooting) {
                float next = Math.min(1.0f, charge + (1.0f / chargeTime));
                if (next >= 1.0f - 1e-5f) {
                    next = 1.0f;
                }
                data.set(KEY_CHARGE, next, false);
                if (next >= 1.0f) {
                    data.set(KEY_SHOOTING, true, true);
                    data.set(KEY_SHOOT_TICKS, duration, false);
                    CombatHelper.playConfiguredSound(entity, cfg, "SHOOT", 1.0f, 1.0f);
                }
            } else {
                fireBeamTick(entity, entry, data, ParticleTypes.FALLING_LAVA, true);
                int remaining = data.getInt(KEY_SHOOT_TICKS) - 1;
                if (remaining <= 0) {
                    stopShooting(entity, cfg, data, cooldownTime);
                } else {
                    data.set(KEY_SHOOT_TICKS, remaining, false);
                    data.set(KEY_CHARGE, (float) remaining / duration, false);
                }
            }
        } else {
            if (shooting) {
                stopShooting(entity, cfg, data, cooldownTime);
            } else if (charge > 0.0f) {
                data.set(KEY_CHARGE, Math.max(0.0f, charge - 0.1f), false);
            }
        }
    }

    private void stopShooting(LivingEntity entity, JsonObject cfg, IHeroData data, int cooldownTime) {
        data.set(KEY_SHOOTING, false, true);
        data.set(KEY_CHARGING, false, true);
        data.set(KEY_SHOOT_TICKS, 0, false);
        data.set(KEY_CHARGE, 0.0f, false);
        setCooldown(data, cooldownTime);
        CombatHelper.playConfiguredSound(entity, cfg, "SHOOT_STOP", 0.9f, 1.0f);
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (!matchesKeyBind(entry, keyBindId, "CHARGED_BEAM")) return;

        if (pressed) {
            if (getCooldown(data) == 0 && !data.getBoolean(KEY_CHARGING)) {
                data.set(KEY_CHARGING, true, true);
                CombatHelper.playConfiguredSound(player, entry.getConfig(), "CHARGE", 0.9f, 1.0f);
            }
        } else {
            data.set(KEY_CHARGING, false, true);
            if (data.getBoolean(KEY_SHOOTING)) {
                int cooldownTime = Math.max(1, CombatHelper.getInt(entry.getConfig(), "cooldownTime", 40));
                stopShooting(player, entry.getConfig(), data, cooldownTime);
            }
        }
    }
}
