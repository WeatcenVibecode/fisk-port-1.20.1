package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.DamageProfile;
import com.fiskmods.heroes.common.hook.MixinHooks;
import com.fiskmods.heroes.common.projectile.ShotRay;
import com.fiskmods.heroes.common.projectile.ShotRays;
import com.google.gson.JsonObject;
import net.minecraft.world.phys.Vec3;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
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
        }
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if ("AIM".equals(keyBindId)) {
            data.set("fiskheroes:aiming", pressed, true);
        } else if (pressed && matchesKeyBind(entry, keyBindId, "REPULSOR_BLAST", "SHOOT", "AIM_FIRE")) {
            tryFire(player, hero, entry, data);
        }
    }

    /** Original {@code InteractionRepulsor}: not an entity but a fast ray, drawn with the suit's repulsor beam. */
    @Override
    protected boolean executeShot(LivingEntity shooter, Hero hero, ModifierEntry entry, IHeroData data) {
        shoot(shooter, entry.getConfig(), shooter.getLookAngle());
        return true;
    }

    public static void shoot(LivingEntity shooter, JsonObject cfg, Vec3 direction) {
        DamageProfile profile = CombatHelper.getDamageProfile(cfg, "repulsor_blast");
        float scale = MixinHooks.getScale(shooter);
        double range = CombatHelper.getDouble(cfg, "range", 48.0) * scale;
        double speed = CombatHelper.getDouble(cfg, "speed", 20.0) * scale;
        double radius = CombatHelper.getDouble(cfg, "radius", 0.1) * scale;
        float spread = CombatHelper.getFloat(cfg, "spread", 0.0f);
        ShotRay ray = ShotRay.cast(shooter, direction, range, speed, radius, spread, 3);
        ShotRays.fire(shooter, ray, hit -> {
            if (hit instanceof LivingEntity target) {
                CombatHelper.applyDamageProfile(shooter, target, profile, 12.0f, 1.0f, direction.normalize(), 0.0f);
            } else {
                hit.hurt(shooter.damageSources().indirectMagic(shooter, shooter),
                        profile != null ? (float) profile.getDamage() : 12.0f);
            }
        });
    }

    @Override
    protected int defaultCooldown() {
        return 30;
    }
}
