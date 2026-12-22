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
import net.minecraft.world.phys.Vec3;

/**
 * {@code fiskheroes:icicles} — Fires a spread volley of {@code quantity} razor-sharp icicles
 * that chill targets on impact.
 */
public class IciclesModifier extends AbstractProjectileAbilityModifier {

    public IciclesModifier() {
        super("icicles");
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        tickCooldown(data);
    }

    @Override
    protected boolean executeShot(LivingEntity shooter, Hero hero, ModifierEntry entry, IHeroData data) {
        JsonObject cfg = entry.getConfig();
        DamageProfile profile = CombatHelper.getDamageProfile(cfg, id.getPath());
        // Original InteractionIcicleShoot: the more cold has been gathered, the more icicles fly at once
        float charge = data.getFloat(CryoChargeModifier.KEY_CRYO_CHARGE);
        int quantity = (int) (charge * CombatHelper.getInt(cfg, "quantity", 5)) + 1;
        data.set(CryoChargeModifier.KEY_CRYO_CHARGE, 0.0f, true);
        float spread = CombatHelper.getFloat(cfg, "spread", 0.5f);

        Vec3 origin = shooter.getEyePosition();
        Vec3 baseDir = shooter.getLookAngle().normalize();
        CombatEntityHooks.ProjectileLauncher hook = CombatEntityHooks.getProjectileLauncher();

        for (int i = 0; i < quantity; i++) {
            // The first flies true, the rest are thrown off course
            Vec3 dir = i == 0 ? baseDir : scatter(shooter, baseDir, spread);
            if (hook != null && hook.launch(shooter, id, profile, cfg, origin, dir)) {
                continue;
            }
            CombatHelper.RaycastTarget hit = raycastDirection(shooter, origin, dir, 28.0, 0.2);
            CombatHelper.spawnParticleLine(shooter.level(), shotParticle(), origin.add(dir.scale(0.5)), hit.hitPos(), 6);
            if (hit.entity() != null) {
                CombatHelper.applyDamageProfile(shooter, hit.entity(), profile, defaultDamage(), 1.0f, dir, 0.1f);
                hit.entity().setTicksFrozen(Math.min(200, hit.entity().getTicksFrozen() + 60));
            }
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
        } else if (pressed && matchesKeyBind(entry, keyBindId, "ICICLES", "SHOOT")) {
            tryFire(player, hero, entry, data);
        }
    }

    @Override
    protected int defaultCooldown() {
        return 5;
    }

    @Override
    protected float defaultDamage() {
        return 4.0f;
    }

    @Override
    protected ParticleOptions shotParticle() {
        return ParticleTypes.SNOWFLAKE;
    }
}
