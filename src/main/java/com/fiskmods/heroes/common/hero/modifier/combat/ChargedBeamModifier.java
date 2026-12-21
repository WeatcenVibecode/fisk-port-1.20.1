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
    /** Original {@code BEAM_SHOOTING}: 0..1 over the modifier's {@code duration}. */
    public static final String KEY_SHOOT_PROGRESS = "fiskheroes:beam_shoot_progress";
    /** Original {@code BEAM_SHOOTING_TIMER}: 4-tick fade of the rendered beam. */
    public static final String KEY_SHOOTING_TIMER = "fiskheroes:beam_shooting_timer";

    public ChargedBeamModifier() {
        super("charged_beam");
    }

    /** Original {@code ModifierChargedBeam.onUpdate}. */
    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        JsonObject cfg = entry.getConfig();
        int chargeTime = Math.max(1, CombatHelper.getInt(cfg, "chargeTime", 20));
        int duration = Math.max(1, CombatHelper.getInt(cfg, "duration", 40));
        int cooldownTime = Math.max(1, CombatHelper.getInt(cfg, "cooldownTime", 40));

        boolean charging = data.getBoolean(KEY_CHARGING);
        float charge = data.getFloat(KEY_CHARGE);
        boolean wasShooting = data.getBoolean(KEY_SHOOTING);
        float progress = data.getFloat(KEY_SHOOT_PROGRESS);

        if (charging && charge >= 1.0f) {
            if (progress < 1.0f) {
                if (!wasShooting) {
                    CombatHelper.playConfiguredSound(entity, cfg, "SHOOT", 1.0f, 1.0f);
                }
                data.set(KEY_SHOOT_PROGRESS, Math.min(progress + 1.0f / duration, 1.0f), false);
                if (entity != null) {
                    fireBeamTick(entity, entry, data, ParticleTypes.FALLING_LAVA, true);
                }
            } else {
                charging = false;
                data.set(KEY_CHARGING, false, true);
            }
        }

        data.incrementData(KEY_CHARGE, chargeTime, cooldownTime, charging);
        // Snap float accumulation so "full" and "drained" are exact
        float next = data.getFloat(KEY_CHARGE);
        if (next > 1.0f - 1.0e-4f && next < 1.0f) {
            data.set(KEY_CHARGE, 1.0f, false);
        } else if (next > 0.0f && next < 1.0e-4f) {
            data.set(KEY_CHARGE, 0.0f, false);
        }

        boolean shooting = charging && data.getFloat(KEY_CHARGE) >= 1.0f && data.getFloat(KEY_SHOOT_PROGRESS) < 1.0f;
        if (wasShooting && !shooting) {
            CombatHelper.playConfiguredSound(entity, cfg, "SHOOT_STOP", 0.9f, 1.0f);
        }
        data.set(KEY_SHOOTING, shooting, false);
        data.incrementData(KEY_SHOOTING_TIMER, 4, shooting);
        if (!charging || data.getFloat(KEY_CHARGE) < 1.0f) {
            data.set(KEY_SHOOT_PROGRESS, 0.0f, false);
        }
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (!matchesKeyBind(entry, keyBindId, "CHARGED_BEAM")) return;

        if (pressed) {
            // Original KeyPressChargedBeam: only once the previous charge has fully drained
            if (!data.getBoolean(KEY_CHARGING) && data.getFloat(KEY_CHARGE) <= 0.0f) {
                data.set(KEY_CHARGING, true, true);
                CombatHelper.playConfiguredSound(player, entry.getConfig(), "CHARGE", 0.9f, 1.0f);
            }
        } else {
            data.set(KEY_CHARGING, false, true);
        }
    }
}
