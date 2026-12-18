package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * {@code fiskheroes:flame_blast} — Continuous short-range flame stream while aiming or activating flame blast.
 */
public class FlameBlastModifier extends AbstractBeamModifier {
    public static final String KEY_ACTIVE = "fiskheroes:flame_blast";

    public FlameBlastModifier() {
        super("flame_blast");
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        boolean aiming = data.getBoolean("fiskheroes:aiming");
        updateAimTimers(data, aiming);
        boolean active = data.getBoolean(KEY_ACTIVE) || (aiming && data.getFloat("fiskheroes:aimed_timer") >= 1.0f);
        if (active) {
            fireBeamTick(entity, entry, data, ParticleTypes.FLAME, true);
        }
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if ("AIM".equals(keyBindId)) {
            data.set("fiskheroes:aiming", pressed, true);
            data.set(KEY_ACTIVE, pressed, false);
        } else if (matchesKeyBind(entry, keyBindId, "FLAME_BLAST")) {
            data.set(KEY_ACTIVE, pressed, true);
        }
    }

    @Override
    protected double defaultRange() {
        return 10.0;
    }

    @Override
    protected double defaultRadius() {
        return 0.4;
    }

    @Override
    protected float defaultDamage() {
        return 5.0f;
    }
}
