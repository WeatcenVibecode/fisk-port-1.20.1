package com.fiskmods.heroes.common.hero.modifier.movement;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.modifier.IHeroModifier;
import com.fiskmods.heroes.common.hero.modifier.combat.CombatHelper;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Web-zip modifier ({@code fiskheroes:web_zip}).
 * Raycasts up to {@code range} (default 48.0) on {@code WEB_ZIP} keybind, pulls the player
 * rapidly toward the target point while tracking {@code fiskheroes:web_zip} and {@code cooldownTime}.
 */
public class WebZipModifier implements IHeroModifier {
    public static final ResourceLocation ID = MovementHelper.id("web_zip");
    public static final String DATA_WEB_ZIP = "fiskheroes:web_zip";
    public static final String DATA_COOLDOWN = "fiskheroes:web_zip_cooldown";
    public static final String DATA_ZIP_TICKS = "fiskheroes:web_zip_ticks";
    public static final String DATA_TARGET_X = "fiskheroes:web_zip_target_x";
    public static final String DATA_TARGET_Y = "fiskheroes:web_zip_target_y";
    public static final String DATA_TARGET_Z = "fiskheroes:web_zip_target_z";

    private static final double DEFAULT_RANGE = 48.0;
    private static final int DEFAULT_COOLDOWN = 20;
    private static final int DEFAULT_ZIP_DURATION_TICKS = 8;
    private static final double ZIP_SPEED = 2.4;

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        if (data == null) return;

        int cooldown = data.getInt(DATA_COOLDOWN);
        if (cooldown > 0) {
            data.set(DATA_COOLDOWN, cooldown - 1, false);
        }

        if (!data.getBoolean(DATA_WEB_ZIP)) {
            return;
        }

        int remaining = data.getInt(DATA_ZIP_TICKS);
        if (remaining <= 1) {
            data.set(DATA_WEB_ZIP, false, true);
            data.set(DATA_ZIP_TICKS, 0, false);
            return;
        }

        data.set(DATA_ZIP_TICKS, remaining - 1, false);
        if (entity != null) {
            entity.fallDistance = 0.0f;
            Vec3 target = new Vec3(data.getDouble(DATA_TARGET_X), data.getDouble(DATA_TARGET_Y), data.getDouble(DATA_TARGET_Z));
            double distSq = entity.position().distanceToSqr(target);
            if (distSq < 2.25) {
                data.set(DATA_WEB_ZIP, false, true);
                data.set(DATA_ZIP_TICKS, 0, false);
                // Slight upward hop when arriving at ledge
                Vec3 vel = entity.getDeltaMovement();
                entity.setDeltaMovement(vel.x * 0.4, Math.max(vel.y, 0.35), vel.z * 0.4);
                entity.hurtMarked = true;
            }
        }
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (!pressed || data == null) return;
        if (!MovementHelper.matchesKey(entry, keyBindId, "WEB_ZIP")) return;
        if (data.getInt(DATA_COOLDOWN) > 0) return;
        if (player != null && !player.getMainHandItem().isEmpty()) return; // original: needs an empty hand

        double range = entry != null ? MovementHelper.getDouble(entry.getConfig(), "range", DEFAULT_RANGE) : DEFAULT_RANGE;
        int cooldownTime = entry != null ? Math.max(0, MovementHelper.getInt(entry.getConfig(), "cooldownTime", DEFAULT_COOLDOWN)) : DEFAULT_COOLDOWN;

        if (player == null || player.level() == null) {
            return;
        }

        BlockHitResult hit = MovementHelper.raycastBlock(player, range, false);
        if (hit == null || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }

        Vec3 target = hit.getLocation();
        Vec3 launchVel = activateWebZip(data, player.position(), target, cooldownTime);
        player.setDeltaMovement(launchVel);
        player.fallDistance = 0.0f;
        player.hurtMarked = true;
        int steps = Math.min(28, Math.max(6, (int) (player.getEyePosition().distanceTo(target) * 1.5)));
        CombatHelper.spawnParticleLine(player.level(),
                new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.95f, 0.95f, 0.95f), 0.35f),
                player.getEyePosition().subtract(0.0, 0.25, 0.0), target, steps);
        MovementHelper.playSoundEvent(player, hero, entry, "SHOOT");
    }

    /**
     * Activates web-zip state on {@code data} toward {@code target} and returns the impulse velocity.
     */
    public static Vec3 activateWebZip(IHeroData data, Vec3 origin, Vec3 target, int cooldownTime) {
        Vec3 vel = computeZipVelocity(origin, target, ZIP_SPEED);
        data.set(DATA_TARGET_X, target.x, false);
        data.set(DATA_TARGET_Y, target.y, false);
        data.set(DATA_TARGET_Z, target.z, false);
        data.set(DATA_ZIP_TICKS, DEFAULT_ZIP_DURATION_TICKS, false);
        data.set(DATA_COOLDOWN, Math.max(0, cooldownTime), false);
        data.set(DATA_WEB_ZIP, true, true);
        return vel;
    }

    public static Vec3 computeZipVelocity(Vec3 origin, Vec3 target, double maxSpeed) {
        Vec3 delta = target.subtract(origin);
        double dist = delta.length();
        if (dist < 1e-5) {
            return Vec3.ZERO;
        }
        double speed = Math.min(maxSpeed, Math.max(0.8, dist * 0.28));
        Vec3 dir = delta.scale(1.0 / dist);
        return new Vec3(dir.x * speed, dir.y * speed + 0.18, dir.z * speed);
    }
}
