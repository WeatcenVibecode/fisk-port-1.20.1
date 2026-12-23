package com.fiskmods.heroes.common.hero.modifier.combat;

import net.minecraft.world.entity.player.Player;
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
 * {@code fiskheroes:spike_burst} — Fires radial or aimed cactus spikes.
 */
public class SpikeBurstModifier extends AbstractProjectileAbilityModifier {
    private static final int RADIAL_SPIKE_COUNT = 72;

    public SpikeBurstModifier() {
        super("spike_burst");
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        tickCooldown(data);
    }

    @Override
    protected boolean executeShot(LivingEntity shooter, Hero hero, ModifierEntry entry, IHeroData data) {
        JsonObject cfg = entry.getConfig();
        DamageProfile profile = CombatHelper.getDamageProfile(cfg, id.getPath());
        Vec3 origin = shooter.getEyePosition();

        // Original KeyPressSpikeRing: costs food outside creative; a ring of spikes at the shooter's look pitch
        if (shooter instanceof Player player && !player.getAbilities().instabuild) {
            player.causeFoodExhaustion(6.0f);
        }
        CombatEntityHooks.ProjectileLauncher hook = CombatEntityHooks.getProjectileLauncher();
        for (int i = 0; i < RADIAL_SPIKE_COUNT; i++) {
            Vec3 dir = Vec3.directionFromRotation(shooter.getXRot(), i * (360.0f / RADIAL_SPIKE_COUNT));
            if (hook != null && hook.launch(shooter, id, profile, cfg, origin, dir)) {
                continue;
            }
            CombatHelper.RaycastTarget hit = raycastDirection(shooter, origin, dir, 14.0, 0.25);
            CombatHelper.spawnParticleLine(shooter.level(), shotParticle(), origin.add(dir.scale(0.5)), hit.hitPos(), 2);
            if (hit.entity() != null) {
                CombatHelper.applyDamageProfile(shooter, hit.entity(), profile, defaultDamage(), 1.0f, dir, 0.1f);
            }
        }
        return true;
    }

    /** Original {@code InteractionSpikeBurst}: a use click throws a cone of eleven spikes. */
    public void cone(ServerPlayer player, ModifierEntry entry, IHeroData data) {
        CombatEntityHooks.ProjectileLauncher launcher = CombatEntityHooks.getProjectileLauncher();
        // Original InteractionSpikeBurst: not while sneaking, and only well fed
        if (launcher == null || getCooldown(data) > 0 || player.isShiftKeyDown()
                || !player.getAbilities().instabuild && player.getFoodData().getFoodLevel() < 12) {
            return;
        }
        JsonObject cfg = entry.getConfig();
        DamageProfile profile = CombatHelper.getDamageProfile(cfg, id.getPath());
        if (!player.getAbilities().instabuild) {
            player.causeFoodExhaustion(1.0f);
        }
        Vec3 origin = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        for (int i = 0; i <= 10; i++) {
            launcher.launch(player, id, profile, cfg, origin, i == 0 ? look : scatter(player, look, 0.9f));
        }
        setCooldown(data, Math.max(1, CombatHelper.getInt(cfg, "cooldownTime", defaultCooldown())));
        CombatHelper.playConfiguredSound(player, cfg, soundEventKey(), 1.0f, 1.0f);
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if ("AIM".equals(keyBindId)) {
            data.set("fiskheroes:aiming", pressed, true);
        } else if (pressed && matchesKeyBind(entry, keyBindId, "SHOOT_SPIKES", "SPIKE_BURST")
                && (player.getAbilities().instabuild || player.getFoodData().getFoodLevel() >= 12)) {
            tryFire(player, hero, entry, data);
        }
    }

    @Override
    protected int defaultCooldown() {
        return 5;
    }

    @Override
    protected double defaultRange() {
        return 18.0;
    }

    @Override
    protected float defaultDamage() {
        return 1.5f;
    }

    @Override
    protected ParticleOptions shotParticle() {
        return ParticleTypes.CRIT;
    }
}
