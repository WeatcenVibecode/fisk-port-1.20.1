package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.DamageProfile;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.google.gson.JsonObject;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Shared base class for cooldown-gated ranged blast and projectile abilities:
 * {@code energy_blast}, {@code energy_bolt}, {@code repulsor_blast}, {@code lightning_cast},
 * {@code spike_burst}, {@code icicles}, {@code fireball}, and {@code shield_throwing}.
 */
public abstract class AbstractProjectileAbilityModifier extends AbstractCombatModifier {

    protected AbstractProjectileAbilityModifier(String path) {
        super(path);
    }

    public boolean tryFire(LivingEntity shooter, Hero hero, ModifierEntry entry, IHeroData data) {
        if (shooter == null || getCooldown(data) > 0) {
            return false;
        }
        JsonObject cfg = entry.getConfig();
        int cooldown = Math.max(1, CombatHelper.getInt(cfg, "cooldownTime", defaultCooldown()));
        if (!canFire(shooter, hero, entry, data)) {
            return false;
        }

        boolean fired = executeShot(shooter, hero, entry, data);
        if (fired) {
            setCooldown(data, cooldown);
            CombatHelper.playConfiguredSound(shooter, cfg, soundEventKey(), 1.0f, 1.0f);
        }
        return fired;
    }

    protected boolean canFire(LivingEntity shooter, Hero hero, ModifierEntry entry, IHeroData data) {
        return true;
    }

    protected boolean executeShot(LivingEntity shooter, Hero hero, ModifierEntry entry, IHeroData data) {
        JsonObject cfg = entry.getConfig();
        DamageProfile profile = CombatHelper.getDamageProfile(cfg, id.getPath());
        double range = CombatHelper.getDouble(cfg, "range", defaultRange());
        double radius = CombatHelper.getDouble(cfg, "radius", defaultRadius());
        float spread = CombatHelper.getFloat(cfg, "spread", 0.0f);
        boolean isExplosive = CombatHelper.getBoolean(cfg, "isExplosive", false);

        Vec3 origin = shooter.getEyePosition();
        Vec3 dir = applySpread(shooter, shooter.getLookAngle().normalize(), spread);

        CombatEntityHooks.ProjectileLauncher hook = CombatEntityHooks.getProjectileLauncher();
        if (hook != null && hook.launch(shooter, id, profile, cfg, origin, dir)) {
            return true;
        }

        CombatHelper.RaycastTarget hit = raycastDirection(shooter, origin, dir, range, radius);
        CombatHelper.spawnParticleLine(shooter.level(), shotParticle(), origin.add(dir.scale(0.5)), hit.hitPos(), 10);
        if (this instanceof LightningCastModifier) {
            com.fiskmods.heroes.common.combat.BlastEffect.cast(shooter, data, "fiskheroes:lightning_cast", hit.hitPos());
        }

        if (hit.entity() != null) {
            CombatHelper.applyDamageProfile(shooter, hit.entity(), profile, defaultDamage(), 1.0f, dir, defaultKnockback());
            onHitEntity(shooter, hit.entity(), cfg, profile);
        }
        if (isExplosive && !shooter.level().isClientSide()) {
            float expRadius = CombatHelper.getFloat(cfg, "radius", 2.0f);
            shooter.level().explode(shooter, hit.hitPos().x, hit.hitPos().y, hit.hitPos().z,
                    Math.min(3.0f, Math.max(1.0f, expRadius)), Level.ExplosionInteraction.NONE);
        }
        return true;
    }

    protected CombatHelper.RaycastTarget raycastDirection(LivingEntity shooter, Vec3 origin, Vec3 dir,
                                                          double range, double radius) {
        Vec3 end = origin.add(dir.scale(range));
        AABB box = shooter.getBoundingBox().expandTowards(dir.scale(range)).inflate(Math.max(0.5, radius + 0.5));
        List<LivingEntity> candidates = shooter.level().getEntitiesOfClass(LivingEntity.class, box,
                e -> e.isAlive() && !e.isSpectator() && e != shooter);

        LivingEntity best = null;
        Vec3 bestPos = end;
        double bestDistSq = range * range;
        for (LivingEntity target : candidates) {
            var clip = target.getBoundingBox().inflate(radius + target.getPickRadius()).clip(origin, end);
            if (clip.isPresent()) {
                double dSq = origin.distanceToSqr(clip.get());
                if (dSq < bestDistSq) {
                    bestDistSq = dSq;
                    best = target;
                    bestPos = clip.get();
                }
            }
        }
        return new CombatHelper.RaycastTarget(bestPos, best, null);
    }

    /** Original thrown volleys: noise added to the velocity of a projectile flying at {@code speed} blocks per tick. */
    protected static Vec3 scatter(LivingEntity shooter, Vec3 dir, float spread) {
        var rng = shooter.getRandom();
        double speed = 4.0;
        return dir.scale(speed).add((rng.nextDouble() - 0.5) * spread, (rng.nextDouble() - 0.5) * spread,
                (rng.nextDouble() - 0.5) * spread).normalize();
    }

    protected static Vec3 applySpread(LivingEntity shooter, Vec3 dir, float spread) {
        if (spread <= 0.0f) return dir;
        double scale = spread * 0.15;
        var rng = shooter.getRandom();
        return dir.add(
                (rng.nextDouble() - 0.5) * scale,
                (rng.nextDouble() - 0.5) * scale,
                (rng.nextDouble() - 0.5) * scale
        ).normalize();
    }

    protected void onHitEntity(LivingEntity shooter, LivingEntity target, JsonObject cfg, DamageProfile profile) {
    }

    protected String soundEventKey() {
        return "SHOOT";
    }

    protected int defaultCooldown() {
        return 15;
    }

    protected double defaultRange() {
        return 48.0;
    }

    protected double defaultRadius() {
        return 0.2;
    }

    protected float defaultDamage() {
        return 8.0f;
    }

    protected float defaultKnockback() {
        return 0.4f;
    }

    protected ParticleOptions shotParticle() {
        return ParticleTypes.ELECTRIC_SPARK;
    }
}
