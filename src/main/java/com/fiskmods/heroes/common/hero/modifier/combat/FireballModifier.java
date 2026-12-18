package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.DamageProfile;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.google.gson.JsonObject;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * {@code fiskheroes:fireball} — Launches a fireball projectile or radial thermal impact.
 */
public class FireballModifier extends AbstractProjectileAbilityModifier {

    public FireballModifier() {
        super("fireball");
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        tickCooldown(data);
        updateAimTimers(data, data.getBoolean("fiskheroes:aiming"));
    }

    @Override
    protected boolean executeShot(LivingEntity shooter, Hero hero, ModifierEntry entry, IHeroData data) {
        JsonObject cfg = entry.getConfig();
        DamageProfile profile = CombatHelper.getDamageProfile(cfg, id.getPath());
        double radius = CombatHelper.getDouble(cfg, "radius", 2.5);

        Vec3 origin = shooter.getEyePosition();
        Vec3 dir = shooter.getLookAngle().normalize();

        CombatEntityHooks.ProjectileLauncher hook = CombatEntityHooks.getProjectileLauncher();
        if (hook != null && hook.launch(shooter, id, profile, cfg, origin, dir)) {
            return true;
        }

        if (shooter.level() instanceof ServerLevel serverLevel) {
            SmallFireball fireball = new SmallFireball(serverLevel, shooter, dir.x, dir.y, dir.z);
            fireball.setPos(origin.x + dir.x * 0.8, origin.y + dir.y * 0.8, origin.z + dir.z * 0.8);
            serverLevel.addFreshEntity(fireball);
            return true;
        }

        CombatHelper.RaycastTarget hit = raycastDirection(shooter, origin, dir, 32.0, 0.25);
        AABB blastBox = new AABB(hit.hitPos(), hit.hitPos()).inflate(radius);
        List<LivingEntity> targets = shooter.level().getEntitiesOfClass(LivingEntity.class, blastBox,
                e -> e != shooter && e.isAlive());
        for (LivingEntity target : targets) {
            CombatHelper.applyDamageProfile(shooter, target, profile, defaultDamage(), 1.0f, dir, 0.2f);
        }
        return true;
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if ("AIM".equals(keyBindId)) {
            if (!pressed && data.getFloat("fiskheroes:aimed_timer") >= 0.5f) {
                tryFire(player, hero, entry, data);
            }
            data.set("fiskheroes:aiming", pressed, true);
        } else if (pressed && matchesKeyBind(entry, keyBindId, "FIREBALL", "SHOOT")) {
            tryFire(player, hero, entry, data);
        }
    }

    @Override
    protected int defaultCooldown() {
        return 5;
    }

    @Override
    protected float defaultDamage() {
        return 6.0f;
    }

    @Override
    protected ParticleOptions shotParticle() {
        return ParticleTypes.FLAME;
    }
}
