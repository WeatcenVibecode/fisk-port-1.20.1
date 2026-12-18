package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.DamageProfile;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.google.gson.JsonObject;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * {@code fiskheroes:lightning_cast} — Ranged electrical arc that chains across nearby targets
 * within {@code chainRadius} and may trigger a lightning bolt strike.
 */
public class LightningCastModifier extends AbstractProjectileAbilityModifier {
    private static final int MAX_CHAIN_HOPS = 4;

    public LightningCastModifier() {
        super("lightning_cast");
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        tickCooldown(data);
        updateAimTimers(data, data.getBoolean("fiskheroes:aiming"));
    }

    @Override
    protected void onHitEntity(LivingEntity shooter, LivingEntity primary, JsonObject cfg, DamageProfile profile) {
        double chainRadius = CombatHelper.getDouble(cfg, "chainRadius", 2.5);
        if (chainRadius <= 0.0 || shooter.level().isClientSide()) return;

        Set<Integer> visited = new HashSet<>();
        visited.add(shooter.getId());
        visited.add(primary.getId());

        LivingEntity current = primary;
        float scale = 0.8f;
        for (int hop = 0; hop < MAX_CHAIN_HOPS; hop++) {
            AABB box = current.getBoundingBox().inflate(chainRadius);
            List<LivingEntity> nearby = shooter.level().getEntitiesOfClass(LivingEntity.class, box,
                    e -> e.isAlive() && !e.isSpectator() && !visited.contains(e.getId()));
            if (nearby.isEmpty()) break;

            LivingEntity next = null;
            double bestDistSq = chainRadius * chainRadius;
            for (LivingEntity candidate : nearby) {
                double dSq = current.distanceToSqr(candidate);
                if (dSq <= bestDistSq) {
                    bestDistSq = dSq;
                    next = candidate;
                }
            }
            if (next == null) break;

            visited.add(next.getId());
            Vec3 linkDir = next.getEyePosition().subtract(current.getEyePosition());
            CombatHelper.spawnParticleLine(shooter.level(), ParticleTypes.ELECTRIC_SPARK,
                    current.getEyePosition(), next.getEyePosition(), 6);
            CombatHelper.applyDamageProfile(shooter, next, profile, defaultDamage(), scale, linkDir, 0.1f);
            current = next;
            scale *= 0.8f;
        }
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if ("AIM".equals(keyBindId)) {
            if (!pressed && data.getFloat("fiskheroes:aimed_timer") >= 0.5f) {
                tryFire(player, hero, entry, data);
            }
            data.set("fiskheroes:aiming", pressed, true);
        } else if (pressed && matchesKeyBind(entry, keyBindId, "LIGHTNING_CAST", "SHOOT")) {
            tryFire(player, hero, entry, data);
        }
    }

    @Override
    protected int defaultCooldown() {
        return 20;
    }

    @Override
    protected float defaultDamage() {
        return 10.0f;
    }

    @Override
    protected ParticleOptions shotParticle() {
        return ParticleTypes.ELECTRIC_SPARK;
    }
}
