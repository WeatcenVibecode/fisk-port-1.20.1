package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.combat.BlastEffect;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.DamageProfile;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.projectile.BlastArcEntity;
import com.google.gson.JsonObject;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * {@code fiskheroes:lightning_cast} — A bolt to the point aimed at and arcs to everyone within
 * {@code chainRadius} of it.
 */
public class LightningCastModifier extends AbstractProjectileAbilityModifier {
    public LightningCastModifier() {
        super("lightning_cast");
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        tickCooldown(data);
    }

    /** Original {@code InteractionLightning}: the bolt, then arcs to everyone round the point it reaches. */
    @Override
    protected boolean executeShot(LivingEntity shooter, Hero hero, ModifierEntry entry, IHeroData data) {
        if (shooter.level().isClientSide()) {
            return true;
        }
        JsonObject cfg = entry.getConfig();
        DamageProfile profile = CombatHelper.getDamageProfile(cfg, id.getPath());
        double range = CombatHelper.getDouble(cfg, "range", 48.0);
        double reach = CombatHelper.getDouble(cfg, "chainRadius", 2.5);

        CombatHelper.RaycastTarget hit = CombatHelper.raycast(shooter, range, 0.3);
        Vec3 point = hit.hitPos();
        LivingEntity struck = hit.entity();
        List<LivingEntity> near = shooter.level().getEntitiesOfClass(LivingEntity.class,
                new AABB(point, point).inflate(reach), e -> e != shooter && e.isAlive() && !e.isSpectator());

        net.minecraft.world.entity.Entity previous = shooter;
        if (struck != null) {
            CombatHelper.applyDamageProfile(shooter, struck, profile, defaultDamage(), 1.0f, shooter.getLookAngle(), 0.0f);
            previous = struck;
        }
        // With nobody hit directly the arcs run from the caster through those near the point; no main bolt
        if (struck != null || near.isEmpty()) {
            boolean impact = struck != null || point.distanceToSqr(shooter.getEyePosition()) < (range - 0.5) * (range - 0.5);
            BlastEffect.cast(shooter, data, "fiskheroes:lightning_cast", point);
            boom(shooter.level(), point, impact);
        }

        float damage = profile != null ? (float) profile.getDamage() : defaultDamage();
        for (LivingEntity target : near) {
            if (target == struck) {
                continue;
            }
            float scale = Math.max(damage / near.size(), 1.0f) / damage;
            Vec3 centre = target.getBoundingBox().getCenter();
            if (previous == shooter) {
                BlastEffect.cast(shooter, data, "fiskheroes:lightning_cast", centre);
            } else {
                BlastArcEntity.spawn(shooter, previous, centre);
            }
            boom(shooter.level(), centre, true);
            target.invulnerableTime = 0;
            CombatHelper.applyDamageProfile(shooter, target, profile, defaultDamage(), scale,
                    centre.subtract(previous.position()).normalize(), 0.0f);
            previous = target;
        }
        return true;
    }

    private static void boom(Level level, Vec3 at, boolean burst) {
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 6.0f,
                0.6f + level.getRandom().nextFloat() * 0.2f);
        if (burst && level instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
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
