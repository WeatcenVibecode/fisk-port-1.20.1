package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.DamageProfile;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.google.gson.JsonObject;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * {@code fiskheroes:tentacles} — Mechanical smart-arm tentacles supporting deploy/retract,
 * tentacle jab, entity grab/release, charged heavy strike, glass breaking, and wall climbing boost.
 */
public class TentaclesModifier extends AbstractCombatModifier {
    public static final String KEY_TENTACLES = "fiskheroes:tentacles";
    public static final String KEY_TIMER = "fiskheroes:tentacles_timer";
    /** Read by the renderer script (claw extension animation): 0 = retracted, 1 = fully extended. */
    public static final String KEY_EXTEND_TIMER = "fiskheroes:tentacle_extend_timer";
    /** Attack animation state read by the renderer: 1 right after the action, decaying to 0. */
    public static final String KEY_JAB_TIMER = "fiskheroes:tentacle_jab_timer";
    public static final String KEY_JAB_COUNT = "fiskheroes:tentacle_jab_count";
    public static final String KEY_STRIKE_TIMER = "fiskheroes:tentacle_strike_timer";
    public static final String KEY_GRAB_TIMER = "fiskheroes:tentacle_grab_timer";
    public static final String KEY_GRAB_ID = "fiskheroes:tentacle_grab_id";
    public static final String KEY_STRIKE_CHARGING = "fiskheroes:tentacle_strike_charging";
    public static final String KEY_STRIKE_CHARGE = "fiskheroes:tentacle_strike_charge";

    private static final float JAB_DECAY = 1.0f / 6.0f;
    private static final float STRIKE_DECAY = 1.0f / 10.0f;

    /** Entity id of the grabbed target, or -1; an unset key (never grabbed) must not read as entity id 0. */
    static int grabId(IHeroData data) {
        return data.getRaw(KEY_GRAB_ID) == null ? -1 : data.getInt(KEY_GRAB_ID);
    }

    public TentaclesModifier() {
        super("tentacles");
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        tickCooldown(data);
        boolean active = data.getBoolean(KEY_TENTACLES);
        data.incrementData(KEY_TIMER, 5, 5, active);
        data.incrementData(KEY_EXTEND_TIMER, 12, 12, active);
        data.incrementData(KEY_GRAB_TIMER, 5, 5, active && grabId(data) > -1);
        float prevJab = data.getFloat(KEY_JAB_TIMER);
        float nextJab = Math.max(0.0f, prevJab - JAB_DECAY);
        if (nextJab != prevJab) {
            data.set(KEY_JAB_TIMER, nextJab, true);
        }
        float prevStrike = data.getFloat(KEY_STRIKE_TIMER);
        float nextStrike = Math.max(0.0f, prevStrike - STRIKE_DECAY);
        if (nextStrike != prevStrike) {
            data.set(KEY_STRIKE_TIMER, nextStrike, true);
        }

        if (!active) {
            if (grabId(data) > -1) {
                releaseGrab(entity, entry.getConfig(), data);
            }
            if (data.getBoolean(KEY_STRIKE_CHARGING)) {
                data.set(KEY_STRIKE_CHARGING, false, true);
            }
            if (data.getFloat(KEY_STRIKE_CHARGE) != 0.0f) {
                data.set(KEY_STRIKE_CHARGE, 0.0f, true);
            }
            return;
        }

        JsonObject cfg = entry.getConfig();
        // Maintain grabbed target position
        int grabId = grabId(data);
        if (grabId > -1 && entity != null && !entity.level().isClientSide()) {
            Entity target = entity.level().getEntity(grabId);
            if (target == null || !target.isAlive() || target.distanceToSqr(entity) > 144.0) {
                releaseGrab(entity, cfg, data);
            } else {
                Vec3 holdPos = entity.getEyePosition().add(entity.getLookAngle().normalize().scale(3.5));
                Vec3 delta = holdPos.subtract(target.position()).scale(0.4);
                target.setDeltaMovement(delta);
                target.fallDistance = 0.0f;
                target.hurtMarked = true;
            }
        }

        // Tentacle climbing boost when against a wall — pull along nearby surfaces faster
        JsonObject climbCfg = CombatHelper.getObject(cfg, "climbing");
        if (climbCfg != null && entity != null && entity.horizontalCollision) {
            double climbSpeed = CombatHelper.getDouble(climbCfg, "speed", 0.1);
            Vec3 vel = entity.getDeltaMovement();
            Vec3 look = entity.getLookAngle().normalize();
            double targetY = Math.max(vel.y, climbSpeed * 3.5);
            if (look.y < -0.25) {
                targetY = Math.min(targetY, -climbSpeed * 2.0);
            }
            entity.setDeltaMovement(vel.x + look.x * 0.05, targetY, vel.z + look.z * 0.05);
            entity.fallDistance = 0.0f;
            entity.hurtMarked = true;
        }

        // Charged strike progression
        if (data.getBoolean(KEY_STRIKE_CHARGING)) {
            JsonObject strikeCfg = CombatHelper.getObject(cfg, "tentacleStrike");
            int chargeTime = Math.max(1, CombatHelper.getInt(strikeCfg, "chargeTime", 20));
            float prevCharge = data.getFloat(KEY_STRIKE_CHARGE);
            float next = Math.min(1.0f, prevCharge + (1.0f / chargeTime));
            if (next != prevCharge) {
                data.set(KEY_STRIKE_CHARGE, next, true);
            }
            if (prevCharge < 1.0f && next >= 1.0f) {
                CombatHelper.playConfiguredSound(entity, cfg, "STRIKE_CHARGED", 0.9f, 1.0f);
            }
        }
    }

    public boolean performJab(LivingEntity attacker, ModifierEntry entry, IHeroData data) {
        if (!data.getBoolean(KEY_TENTACLES) || getCooldown(data) > 0) return false;
        JsonObject cfg = entry.getConfig();
        double range = CombatHelper.getDouble(cfg, "range", 8.0);
        DamageProfile profile = CombatHelper.getDamageProfile(cfg, "tentacle_jab");

        CombatHelper.playConfiguredSound(attacker, cfg, "JAB_START", 0.9f, 1.0f);
        Vec3 dir = attacker.getLookAngle().normalize();
        CombatHelper.RaycastTarget hit = CombatHelper.raycast(attacker, range, 0.3);
        CombatHelper.spawnParticleLine(attacker.level(), ParticleTypes.CRIT, attacker.getEyePosition(), hit.hitPos(), 6);

        if (hit.entity() != null) {
            CombatHelper.applyDamageProfile(attacker, hit.entity(), profile, 8.0f, 1.0f, dir, 0.3f);
        } else if (hit.blockPos() != null && CombatHelper.getBoolean(cfg, "canBreakGlass", true)) {
            CombatHelper.breakGlassInRadius(attacker, hit.hitPos(), 1.0);
        }
        data.set(KEY_JAB_TIMER, 1.0f, true);
        data.set(KEY_JAB_COUNT, data.getInt(KEY_JAB_COUNT) + 1, true);
        setCooldown(data, 6);
        return true;
    }

    public boolean performStrike(LivingEntity attacker, ModifierEntry entry, IHeroData data) {
        if (!data.getBoolean(KEY_TENTACLES)) return false;
        JsonObject cfg = entry.getConfig();
        JsonObject strikeCfg = CombatHelper.getObject(cfg, "tentacleStrike");
        double range = CombatHelper.getDouble(cfg, "range", 8.0);
        DamageProfile profile = strikeCfg != null
                ? CombatHelper.getDamageProfile(strikeCfg, "tentacle_strike")
                : CombatHelper.getDamageProfile(cfg, "tentacle_strike");

        float charge = data.getFloat(KEY_STRIKE_CHARGE);
        float scale = 0.5f + 0.5f * charge;
        Vec3 dir = attacker.getLookAngle().normalize();
        CombatHelper.RaycastTarget hit = CombatHelper.raycast(attacker, range + 1.5, 0.45);

        if (hit.entity() != null) {
            CombatHelper.applyDamageProfile(attacker, hit.entity(), profile, 17.0f, scale, dir, 0.8f * scale);
        }
        if (CombatHelper.getBoolean(cfg, "canBreakGlass", true)) {
            CombatHelper.breakGlassInRadius(attacker, hit.hitPos(), 1.5);
        }
        data.set(KEY_STRIKE_CHARGING, false, true);
        data.set(KEY_STRIKE_CHARGE, 0.0f, true);
        data.set(KEY_STRIKE_TIMER, 1.0f, true);
        setCooldown(data, 15);
        return true;
    }

    public void toggleGrab(LivingEntity user, ModifierEntry entry, IHeroData data) {
        if (!data.getBoolean(KEY_TENTACLES)) return;
        JsonObject cfg = entry.getConfig();
        int current = grabId(data);
        if (current > -1) {
            releaseGrab(user, cfg, data);
            return;
        }
        double range = CombatHelper.getDouble(cfg, "range", 8.0);
        CombatHelper.RaycastTarget hit = CombatHelper.raycast(user, range, 0.4);
        if (hit.entity() != null) {
            data.set(KEY_GRAB_ID, hit.entity().getId(), true);
            CombatHelper.playConfiguredSound(user, cfg, "GRAB_START", 0.9f, 1.0f);
        }
    }

    private void releaseGrab(LivingEntity user, JsonObject cfg, IHeroData data) {
        data.set(KEY_GRAB_ID, -1, true);
        CombatHelper.playConfiguredSound(user, cfg, "RELEASE", 0.8f, 1.0f);
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        JsonObject cfg = entry.getConfig();
        switch (keyBindId) {
            case "TENTACLES" -> {
                if (!pressed) return;
                boolean next = !data.getBoolean(KEY_TENTACLES);
                data.set(KEY_TENTACLES, next, true);
                if (!next) {
                    data.set(KEY_GRAB_ID, -1, true);
                } else {
                    data.set(KEY_GRAB_ID, -1, false);
                }
                CombatHelper.playConfiguredSound(player, cfg, next ? "ENABLE" : "DISABLE", 0.9f, 1.0f);
            }
            case "TENTACLE_JAB" -> {
                if (pressed) performJab(player, entry, data);
            }
            case "TENTACLE_GRAB" -> {
                if (pressed) toggleGrab(player, entry, data);
            }
            case "TENTACLE_STRIKE" -> {
                if (pressed) {
                    data.set(KEY_STRIKE_CHARGING, true, false);
                    CombatHelper.playConfiguredSound(player, cfg, "STRIKE_START", 0.9f, 1.0f);
                } else if (data.getBoolean(KEY_STRIKE_CHARGING)) {
                    performStrike(player, entry, data);
                }
            }
            default -> {}
        }
    }
}
