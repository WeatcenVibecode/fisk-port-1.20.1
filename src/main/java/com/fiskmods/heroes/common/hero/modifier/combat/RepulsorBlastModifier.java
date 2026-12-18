package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * {@code fiskheroes:repulsor_blast} — High-knockback energy repulsor blast.
 */
public class RepulsorBlastModifier extends AbstractProjectileAbilityModifier {

    public RepulsorBlastModifier() {
        super("repulsor_blast");
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        tickCooldown(data);
        if (entity == null) {
            updateAimTimers(data, data.getBoolean("fiskheroes:aiming"));
        }
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if ("AIM".equals(keyBindId)) {
            if (!pressed && data.getFloat("fiskheroes:aimed_timer") >= 0.5f) {
                tryFire(player, hero, entry, data);
            }
            data.set("fiskheroes:aiming", pressed, true);
        } else if (pressed && matchesKeyBind(entry, keyBindId, "REPULSOR_BLAST", "SHOOT")) {
            tryFire(player, hero, entry, data);
        }
    }

    @Override
    protected int defaultCooldown() {
        return 30;
    }

    @Override
    protected float defaultDamage() {
        return 12.0f;
    }

    @Override
    protected float defaultKnockback() {
        return 1.0f;
    }

    @Override
    protected ParticleOptions shotParticle() {
        return ParticleTypes.SONIC_BOOM;
    }
}
