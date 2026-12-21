package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.KeyBindDef;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * {@code fiskheroes:energy_projection} — Continuous energy/cosmic beam projected while held
 * (or once fully aimed when paired with {@code AIM} on the same slot, e.g. Mysterio).
 */
public class EnergyProjectionModifier extends AbstractBeamModifier {
    public static final String KEY_ACTIVE = "fiskheroes:energy_projection";
    public static final String KEY_TIMER = "fiskheroes:energy_projection_timer";

    public EnergyProjectionModifier() {
        super("energy_projection");
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        if (hasPairedAimSlot(hero)) {
            boolean shouldBeActive = data.getBoolean("fiskheroes:aiming") && data.getFloat("fiskheroes:aimed_timer") >= 1.0f;
            boolean prev = data.getBoolean(KEY_ACTIVE);
            if (shouldBeActive != prev) {
                data.set(KEY_ACTIVE, shouldBeActive, true);
                if (entity != null) {
                    CombatHelper.playConfiguredSound(entity, entry.getConfig(), shouldBeActive ? "SHOOT" : "SHOOT_STOP", 0.9f, 1.0f);
                }
            }
        }

        boolean active = data.getBoolean(KEY_ACTIVE);
        data.incrementData(KEY_TIMER, 4, 4, active);
        if (active && entity != null) {
            fireBeamTick(entity, entry, data, ParticleTypes.FALLING_LAVA, true);
        }
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (matchesKeyBind(entry, keyBindId, "ENERGY_PROJECTION")) {
            if (!pressed || !hasPairedAimSlot(hero) || data.getFloat("fiskheroes:aimed_timer") >= 1.0f) {
                boolean prev = data.getBoolean(KEY_ACTIVE);
                data.set(KEY_ACTIVE, pressed, true);
                if (pressed && !prev) {
                    CombatHelper.playConfiguredSound(player, entry.getConfig(), "SHOOT", 0.9f, 1.0f);
                } else if (!pressed && prev) {
                    CombatHelper.playConfiguredSound(player, entry.getConfig(), "SHOOT_STOP", 0.9f, 1.0f);
                }
            }
        } else if ("AIM".equals(keyBindId) && !pressed && data.getBoolean(KEY_ACTIVE)) {
            data.set(KEY_ACTIVE, false, true);
            CombatHelper.playConfiguredSound(player, entry.getConfig(), "SHOOT_STOP", 0.9f, 1.0f);
        }
    }

    private static boolean hasPairedAimSlot(Hero hero) {
        if (hero == null) return false;
        int aimSlot = -1;
        int projSlot = -1;
        for (KeyBindDef def : hero.getKeyBinds()) {
            if ("AIM".equals(def.id())) aimSlot = def.slot();
            if ("ENERGY_PROJECTION".equals(def.id())) projSlot = def.slot();
        }
        return aimSlot > 0 && aimSlot == projSlot;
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
