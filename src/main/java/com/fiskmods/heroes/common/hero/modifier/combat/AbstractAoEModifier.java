package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.hero.DamageProfile;
import com.google.gson.JsonObject;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Shared base class for area-of-effect combat modifiers such as
 * {@code ground_smash} and {@code earthquake}.
 */
public abstract class AbstractAoEModifier extends AbstractCombatModifier {

    protected AbstractAoEModifier(String path) {
        super(path);
    }

    protected int applyRadialAoE(LivingEntity source, Vec3 center, JsonObject cfg,
                                 float fallbackDamage, float defaultRadius, float defaultKnockback,
                                 boolean requireGrounded) {
        if (source.level().isClientSide()) return 0;
        double radius = CombatHelper.getDouble(cfg, "radius", defaultRadius);
        float knockback = CombatHelper.getFloat(cfg, "knockback", defaultKnockback);
        DamageProfile profile = CombatHelper.getDamageProfile(cfg, id.getPath());

        AABB area = new AABB(center.x - radius, center.y - radius, center.z - radius,
                center.x + radius, center.y + radius, center.z + radius);
        List<LivingEntity> targets = source.level().getEntitiesOfClass(LivingEntity.class, area,
                e -> e != source && e.isAlive() && !e.isSpectator()
                        && (!requireGrounded || e.onGround())
                        && e.position().distanceToSqr(center) <= radius * radius);

        int hits = 0;
        for (LivingEntity target : targets) {
            Vec3 away = target.position().subtract(center);
            double dist = away.length();
            float falloff = (float) Math.max(0.25, 1.0 - (dist / Math.max(1.0, radius)) * 0.5);
            Vec3 dir = dist > 1e-4 ? away.normalize() : new Vec3(0, 1, 0);
            if (CombatHelper.applyDamageProfile(source, target, profile, fallbackDamage, falloff, dir, knockback)) {
                hits++;
            }
        }
        return hits;
    }
}
