package com.fiskmods.heroes.common.hero.modifier.movement;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.modifier.IHeroModifier;
import com.fiskmods.heroes.common.hero.modifier.combat.CombatHelper;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Web-swinging modifier ({@code fiskheroes:web_swinging}).
 * Maintains {@code fiskheroes:web_swinging} and {@code fiskheroes:ticks_since_swinging}
 * (consumed by Spider-Man's {@code fiskheroes:leaping|springboard} predicate),
 * attaches a pendulum anchor when airborne, and applies smooth swing physics.
 */
public class WebSwingingModifier implements IHeroModifier {
    public static final ResourceLocation ID = MovementHelper.id("web_swinging");
    public static final String DATA_WEB_SWINGING = "fiskheroes:web_swinging";
    public static final String DATA_TICKS_SINCE_SWINGING = "fiskheroes:ticks_since_swinging";
    public static final String DATA_COOLDOWN = "fiskheroes:web_swing_cooldown";
    public static final String DATA_ATTACHED = "fiskheroes:web_attached";
    public static final String DATA_ANCHOR_X = "fiskheroes:web_anchor_x";
    public static final String DATA_ANCHOR_Y = "fiskheroes:web_anchor_y";
    public static final String DATA_ANCHOR_Z = "fiskheroes:web_anchor_z";
    public static final String DATA_ROPE_LENGTH = "fiskheroes:web_rope_length";

    private static final double ANCHOR_SEARCH_RANGE = 48.0;
    private static final double MIN_ROPE_LENGTH = 4.0;
    private static final double MAX_ROPE_LENGTH = 40.0;
    private static final double MAX_SWING_SPEED = 2.2;

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        if (data == null) return;

        int cooldownTime = entry != null ? Math.max(0, MovementHelper.getInt(entry.getConfig(), "cooldownTime", 5)) : 5;
        int cooldown = data.getInt(DATA_COOLDOWN);
        if (cooldown > 0) {
            data.set(DATA_COOLDOWN, cooldown - 1, false);
        }

        boolean swinging = data.getBoolean(DATA_WEB_SWINGING);
        boolean attached = data.getBoolean(DATA_ATTACHED);

        if (entity == null) {
            tickHeadlessState(data, swinging, attached, cooldownTime);
            return;
        }

        if (!swinging || entity.isInWater()) {
            if (attached) {
                detach(entity, hero, entry, data, cooldownTime, true);
            }
            incrementTicksSinceSwinging(data);
            return;
        }

        if (entity.onGround()) {
            if (attached) {
                detach(entity, hero, entry, data, cooldownTime, false);
            }
            incrementTicksSinceSwinging(data);
            return;
        }

        // Airborne with web swinging active
        data.set(DATA_TICKS_SINCE_SWINGING, 0, false);

        if (!attached) {
            if (data.getInt(DATA_COOLDOWN) > 0) {
                return;
            }
            Vec3 anchor = findAnchorPoint(entity);
            double ropeLen = Math.max(MIN_ROPE_LENGTH, Math.min(MAX_ROPE_LENGTH, anchor.distanceTo(entity.position())));
            setAnchor(data, anchor, ropeLen);
            MovementHelper.playSoundEvent(entity, hero, entry, "SHOOT");
        }

        Vec3 anchor = new Vec3(data.getDouble(DATA_ANCHOR_X), data.getDouble(DATA_ANCHOR_Y), data.getDouble(DATA_ANCHOR_Z));
        double ropeLength = Math.max(MIN_ROPE_LENGTH, data.getDouble(DATA_ROPE_LENGTH));
        Vec3 nextVel = computePendulumVelocity(
                entity.position(),
                entity.getDeltaMovement(),
                anchor,
                ropeLength,
                entity.getLookAngle(),
                entity.isSprinting()
        );
        entity.setDeltaMovement(nextVel);
        entity.fallDistance = 0.0f;
        entity.hurtMarked = true;

        if (entity.level() instanceof ServerLevel && entity.tickCount % 2 == 0) {
            int steps = Math.min(24, Math.max(4, (int) (entity.position().distanceTo(anchor) * 1.5)));
            CombatHelper.spawnParticleLine(entity.level(),
                    new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.95f, 0.95f, 0.95f), 0.35f),
                    entity.getEyePosition().subtract(0.0, 0.25, 0.0), anchor, steps);
        }
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (!pressed || data == null) return;

        // Note: Spider-Man JS scripts use func_WEB_SWINGING which already flips fiskheroes:web_swinging
        // inside HeroKeyBindPacket before onKeyBind runs; avoid double-toggling for func_WEB_SWINGING.
        if ("func_WEB_SWINGING".equals(keyBindId)) {
            boolean active = data.getBoolean(DATA_WEB_SWINGING);
            MovementHelper.playSoundEvent(player, hero, entry, active ? "ENABLE" : "DISABLE");
            if (!active && data.getBoolean(DATA_ATTACHED)) {
                int cooldownTime = entry != null ? Math.max(0, MovementHelper.getInt(entry.getConfig(), "cooldownTime", 5)) : 5;
                detach(player, hero, entry, data, cooldownTime, true);
            }
            return;
        }

        if (MovementHelper.matchesKey(entry, keyBindId, "WEB_SWINGING")) {
            boolean next = !data.getBoolean(DATA_WEB_SWINGING);
            data.set(DATA_WEB_SWINGING, next, true);
            MovementHelper.playSoundEvent(player, hero, entry, next ? "ENABLE" : "DISABLE");
            if (!next && data.getBoolean(DATA_ATTACHED)) {
                int cooldownTime = entry != null ? Math.max(0, MovementHelper.getInt(entry.getConfig(), "cooldownTime", 5)) : 5;
                detach(player, hero, entry, data, cooldownTime, true);
            }
        }
    }

    public static void setAnchor(IHeroData data, Vec3 anchor, double ropeLength) {
        data.set(DATA_ANCHOR_X, anchor.x, false);
        data.set(DATA_ANCHOR_Y, anchor.y, false);
        data.set(DATA_ANCHOR_Z, anchor.z, false);
        data.set(DATA_ROPE_LENGTH, ropeLength, false);
        data.set(DATA_ATTACHED, true, true);
        data.set(DATA_TICKS_SINCE_SWINGING, 0, false);
    }

    /**
     * Computes one tick of pendulum swing velocity given the entity's position, current velocity,
     * anchor point, rope length, look vector, and sprint state.
     */
    public static Vec3 computePendulumVelocity(Vec3 pos, Vec3 currentVel, Vec3 anchor, double ropeLength, Vec3 lookDir, boolean sprinting) {
        Vec3 horizLook = new Vec3(lookDir.x, 0.0, lookDir.z);
        if (horizLook.lengthSqr() > 1e-6) {
            horizLook = horizLook.normalize();
        } else {
            horizLook = new Vec3(0.0, 0.0, 1.0);
        }

        double thrust = sprinting ? 0.095 : 0.065;
        Vec3 vel = currentVel.add(horizLook.scale(thrust));

        Vec3 fromAnchor = pos.subtract(anchor);
        double dist = fromAnchor.length();
        if (dist > 1e-5) {
            Vec3 radialDir = fromAnchor.scale(1.0 / dist);
            if (dist >= ropeLength) {
                // Remove outward radial velocity component so motion arcs along the pendulum sphere
                double outwardSpeed = vel.dot(radialDir);
                if (outwardSpeed > 0.0) {
                    vel = vel.subtract(radialDir.scale(outwardSpeed));
                }
                // Gentle inward tension proportional to stretch past ropeLength
                double stretch = Math.min(dist - ropeLength, 4.0);
                vel = vel.subtract(radialDir.scale(0.08 * (1.0 + stretch * 0.5)));
            }
        }

        // Slight lift near bottom of arc
        if (pos.y < anchor.y - 1.0 && vel.y < 0.05) {
            vel = vel.add(0.0, 0.025, 0.0);
        }

        double speed = vel.length();
        if (speed > MAX_SWING_SPEED) {
            vel = vel.scale(MAX_SWING_SPEED / speed);
        }
        return vel;
    }

    private static void detach(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data, int cooldownTime, boolean releaseBoost) {
        data.set(DATA_ATTACHED, false, true);
        data.set(DATA_COOLDOWN, cooldownTime, false);
        data.set(DATA_TICKS_SINCE_SWINGING, 0, false);
        if (releaseBoost && entity != null) {
            Vec3 vel = entity.getDeltaMovement();
            entity.setDeltaMovement(vel.x * 1.05, Math.max(vel.y, 0.25), vel.z * 1.05);
            entity.hurtMarked = true;
            MovementHelper.playSoundEvent(entity, hero, entry, "RELEASE");
        }
    }

    private static void tickHeadlessState(IHeroData data, boolean swinging, boolean attached, int cooldownTime) {
        if (swinging) {
            data.set(DATA_TICKS_SINCE_SWINGING, 0, false);
            if (!attached && data.getInt(DATA_COOLDOWN) <= 0) {
                data.set(DATA_ATTACHED, true, true);
            }
        } else {
            if (attached) {
                data.set(DATA_ATTACHED, false, true);
                data.set(DATA_COOLDOWN, cooldownTime, false);
                data.set(DATA_TICKS_SINCE_SWINGING, 0, false);
            } else {
                incrementTicksSinceSwinging(data);
            }
        }
    }

    private static void incrementTicksSinceSwinging(IHeroData data) {
        int ticks = data.getInt(DATA_TICKS_SINCE_SWINGING);
        if (ticks < 100) {
            data.set(DATA_TICKS_SINCE_SWINGING, ticks + 1, false);
        }
    }

    private static Vec3 findAnchorPoint(LivingEntity entity) {
        Vec3 eye = entity.getEyePosition(1.0f);
        Vec3 look = entity.getLookAngle();
        Vec3 biasedDir = new Vec3(look.x, Math.max(look.y, 0.45), look.z).normalize();
        BlockHitResult hit = entity.level().clip(new net.minecraft.world.level.ClipContext(
                eye,
                eye.add(biasedDir.scale(ANCHOR_SEARCH_RANGE)),
                net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE,
                entity
        ));
        if (hit.getType() == HitResult.Type.BLOCK) {
            return hit.getLocation();
        }
        // Fallback sky-line anchor ahead and above player so swinging works in open areas
        Vec3 horiz = new Vec3(look.x, 0.0, look.z);
        if (horiz.lengthSqr() > 1e-6) {
            horiz = horiz.normalize();
        } else {
            horiz = new Vec3(0.0, 0.0, 1.0);
        }
        return entity.position().add(horiz.scale(12.0)).add(0.0, 18.0, 0.0);
    }
}
