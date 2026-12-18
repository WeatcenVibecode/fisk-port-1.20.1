package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * {@code fiskheroes:energy_bolt} — Aim-gated explosive energy bolt (used by Iron Man MK50 crab cannons).
 */
public class EnergyBoltModifier extends AbstractProjectileAbilityModifier {

    public EnergyBoltModifier() {
        super("energy_bolt");
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        tickCooldown(data);
        if (entity == null) {
            updateAimTimers(data, data.getBoolean("fiskheroes:aiming"));
        }
    }

    @Override
    protected boolean canFire(LivingEntity shooter, Hero hero, ModifierEntry entry, IHeroData data) {
        return data.getFloat("fiskheroes:aimed_timer") >= 1.0f || !data.getBoolean("fiskheroes:aiming");
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if ("AIM".equals(keyBindId)) {
            if (!pressed && data.getFloat("fiskheroes:aimed_timer") >= 1.0f) {
                tryFire(player, hero, entry, data);
            }
            data.set("fiskheroes:aiming", pressed, true);
        } else if (pressed && matchesKeyBind(entry, keyBindId, "ENERGY_BOLT", "SHOOT")) {
            tryFire(player, hero, entry, data);
        }
    }

    @Override
    protected float defaultDamage() {
        return 10.5f;
    }

    @Override
    protected ParticleOptions shotParticle() {
        return ParticleTypes.GLOW;
    }
}
