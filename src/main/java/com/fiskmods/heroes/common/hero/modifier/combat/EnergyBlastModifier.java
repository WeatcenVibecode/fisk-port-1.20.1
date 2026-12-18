package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * {@code fiskheroes:energy_blast} — Cooldown-gated explosive energy blast.
 */
public class EnergyBlastModifier extends AbstractProjectileAbilityModifier {

    public EnergyBlastModifier() {
        super("energy_blast");
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        tickCooldown(data);
        updateAimTimers(data, data.getBoolean("fiskheroes:aiming"));
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if ("AIM".equals(keyBindId)) {
            data.set("fiskheroes:aiming", pressed, true);
            if (!pressed && data.getFloat("fiskheroes:aimed_timer") >= 0.5f) {
                tryFire(player, hero, entry, data);
            }
        } else if (pressed && matchesKeyBind(entry, keyBindId, "ENERGY_BLAST", "SHOOT")) {
            tryFire(player, hero, entry, data);
        }
    }

    @Override
    protected float defaultDamage() {
        return 10.5f;
    }

    @Override
    protected net.minecraft.core.particles.ParticleOptions shotParticle() {
        return ParticleTypes.END_ROD;
    }
}
