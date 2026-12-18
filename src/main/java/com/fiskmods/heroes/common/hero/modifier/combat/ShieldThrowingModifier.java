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
 * {@code fiskheroes:shield_throwing} — Throws Captain America's shield with ricochet hits
 * and cooldown tracking.
 */
public class ShieldThrowingModifier extends AbstractProjectileAbilityModifier {
    public static final String KEY_SHIELD_THROWN = "fiskheroes:shield_thrown";

    public ShieldThrowingModifier() {
        super("shield_throwing");
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        if (!tickCooldown(data) && data.getBoolean(KEY_SHIELD_THROWN)) {
            data.set(KEY_SHIELD_THROWN, false, true);
        }
    }

    @Override
    protected boolean executeShot(LivingEntity shooter, Hero hero, ModifierEntry entry, IHeroData data) {
        JsonObject cfg = entry.getConfig();
        DamageProfile profile = CombatHelper.getDamageProfile(cfg, id.getPath());
        Vec3 origin = shooter.getEyePosition();
        Vec3 dir = shooter.getLookAngle().normalize();

        data.set(KEY_SHIELD_THROWN, true, true);

        CombatEntityHooks.ProjectileLauncher hook = CombatEntityHooks.getProjectileLauncher();
        if (hook != null && hook.launch(shooter, id, profile, cfg, origin, dir)) {
            return true;
        }

        CombatHelper.RaycastTarget hit = raycastDirection(shooter, origin, dir, 24.0, 0.35);
        CombatHelper.spawnParticleLine(shooter.level(), shotParticle(), origin.add(dir.scale(0.6)), hit.hitPos(), 8);
        if (hit.entity() != null && !shooter.level().isClientSide()) {
            Set<Integer> hitIds = new HashSet<>();
            hitIds.add(shooter.getId());
            hitIds.add(hit.entity().getId());
            CombatHelper.applyDamageProfile(shooter, hit.entity(), profile, defaultDamage(), 1.0f, dir, 0.5f);

            // Ricochet up to 2 nearby enemies
            LivingEntity current = hit.entity();
            for (int bounce = 0; bounce < 2; bounce++) {
                AABB box = current.getBoundingBox().inflate(6.0);
                List<LivingEntity> nearby = shooter.level().getEntitiesOfClass(LivingEntity.class, box,
                        e -> e.isAlive() && !e.isSpectator() && !hitIds.contains(e.getId()));
                if (nearby.isEmpty()) break;
                LivingEntity next = nearby.get(0);
                hitIds.add(next.getId());
                Vec3 bounceDir = next.getEyePosition().subtract(current.getEyePosition()).normalize();
                CombatHelper.spawnParticleLine(shooter.level(), shotParticle(), current.getEyePosition(), next.getEyePosition(), 5);
                CombatHelper.applyDamageProfile(shooter, next, profile, defaultDamage(), 0.85f, bounceDir, 0.35f);
                current = next;
            }
        }
        return true;
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (pressed && matchesKeyBind(entry, keyBindId, "SHIELD_THROW")) {
            tryFire(player, hero, entry, data);
        }
    }

    @Override
    protected String soundEventKey() {
        return "THROW";
    }

    @Override
    protected int defaultCooldown() {
        return 40;
    }

    @Override
    protected float defaultDamage() {
        return 8.0f;
    }

    @Override
    protected ParticleOptions shotParticle() {
        return ParticleTypes.CRIT;
    }
}
