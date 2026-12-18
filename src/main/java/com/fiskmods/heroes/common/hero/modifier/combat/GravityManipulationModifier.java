package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.google.gson.JsonObject;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * {@code fiskheroes:gravity_manipulation} — Alters local gravity between {@code minGravity} and {@code maxGravity}
 * over an area of {@code radius} (centered at aim hit within {@code range}, or around the user).
 */
public class GravityManipulationModifier extends AbstractCombatModifier {
    public static final String KEY_ACTIVE = "fiskheroes:gravity_manip";
    public static final String KEY_AMOUNT = "fiskheroes:gravity_amount";
    private static final float[] GRAVITY_PRESETS = {0.1f, 0.5f, 1.0f, 2.5f, 5.0f, 8.0f};

    public GravityManipulationModifier() {
        super("gravity_manipulation");
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        updateAimTimers(data, data.getBoolean("fiskheroes:aiming"));
        if (!data.getBoolean(KEY_ACTIVE)) return;

        JsonObject cfg = entry.getConfig();
        float minG = CombatHelper.getFloat(cfg, "minGravity", 0.1f);
        float maxG = CombatHelper.getFloat(cfg, "maxGravity", 8.0f);
        float gravity = clampGravity(data.getRaw(KEY_AMOUNT) != null ? data.getFloat(KEY_AMOUNT) : 1.0f, minG, maxG);
        if (Math.abs(gravity - 1.0f) < 0.02f) return;

        if (entity.level().isClientSide()) return;

        boolean affectsUser = CombatHelper.getBoolean(cfg, "affectsUser", true);
        double range = CombatHelper.getDouble(cfg, "range", 24.0);
        double radius = CombatHelper.getDouble(cfg, "radius", 16.0);

        Vec3 center = data.getBoolean("fiskheroes:aiming")
                ? CombatHelper.raycast(entity, range, 0.5).hitPos()
                : entity.position();

        AABB area = new AABB(center.x - radius, center.y - radius, center.z - radius,
                center.x + radius, center.y + radius, center.z + radius);
        List<LivingEntity> targets = entity.level().getEntitiesOfClass(LivingEntity.class, area,
                e -> e.isAlive() && !e.isSpectator() && (affectsUser || e != entity)
                        && e.position().distanceToSqr(center) <= radius * radius);

        for (LivingEntity target : targets) {
            applyGravityTick(target, gravity);
        }
    }

    public static void applyGravityTick(LivingEntity target, float gravity) {
        Vec3 vel = target.getDeltaMovement();
        if (gravity < 1.0f) {
            // Reduced gravity: counteracts downward pull and cushions fall distance
            double lift = (1.0f - gravity) * 0.06;
            target.setDeltaMovement(vel.x, Math.min(0.4, vel.y + lift), vel.z);
            target.fallDistance *= gravity;
            target.hurtMarked = true;
        } else {
            // Increased gravity: pulls targets forcefully downward
            double pull = (gravity - 1.0f) * 0.06;
            target.setDeltaMovement(vel.x * 0.88, Math.max(-2.0, vel.y - pull), vel.z * 0.88);
            target.hurtMarked = true;
        }
    }

    public float cycleGravityAmount(LivingEntity user, ModifierEntry entry, IHeroData data) {
        JsonObject cfg = entry.getConfig();
        float minG = CombatHelper.getFloat(cfg, "minGravity", 0.1f);
        float maxG = CombatHelper.getFloat(cfg, "maxGravity", 8.0f);
        float current = data.getRaw(KEY_AMOUNT) != null ? data.getFloat(KEY_AMOUNT) : 1.0f;

        float next = GRAVITY_PRESETS[0];
        for (float preset : GRAVITY_PRESETS) {
            if (preset > current + 0.05f && preset <= maxG + 0.01f) {
                next = preset;
                break;
            }
        }
        next = clampGravity(next, minG, maxG);
        data.set(KEY_AMOUNT, next, true);
        CombatHelper.playConfiguredSound(user, cfg, "WAVE", 0.8f, 1.0f);
        return next;
    }

    public static float clampGravity(float value, float minG, float maxG) {
        return Mth.clamp(value, minG, maxG);
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (matchesKeyBind(entry, keyBindId, "GRAVITY_MANIPULATION")) {
            if (!pressed) return;
            boolean next = !data.getBoolean(KEY_ACTIVE);
            data.set(KEY_ACTIVE, next, true);
            if (next && data.getRaw(KEY_AMOUNT) == null) {
                data.set(KEY_AMOUNT, 0.25f, true);
            }
            CombatHelper.playConfiguredSound(player, entry.getConfig(), "SWITCH", 0.9f, 1.0f);
        } else if ("AIM".equals(keyBindId)) {
            data.set("fiskheroes:aiming", pressed, true);
            if (pressed && data.getBoolean(KEY_ACTIVE)) {
                cycleGravityAmount(player, entry, data);
            }
        }
    }
}
