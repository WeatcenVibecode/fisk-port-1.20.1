package com.fiskmods.heroes.client.render.effect;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.modifier.combat.TentaclesModifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client port of the tentacle heads of the original {@code EntityTentacle}: each tip is a point with momentum that is pulled
 * towards its target every tick ({@code v = v * 0.4 + (target - pos) * 0.2}), so tentacles trail behind fast camera turns;
 * jab and strike give the tip a velocity towards the aim point and the pull takes over again on arrival.
 */
final class TentacleSimulation {
    /** Idle positions of {@code mechanical_smart_arms.json}: x to the left, y from the eyes, z forward (blocks). */
    private static final double[][] POSITIONS = {{0.7, 0.0, 0.4}, {-0.7, 0.0, 0.4}, {0.65, -0.9, 0.3}, {-0.65, -0.9, 0.3}};
    private static final double RANGE = 8.0;

    private static final class Tip {
        Vec3 pos;
        Vec3 prev;
        Vec3 velocity = Vec3.ZERO;
        Vec3 lungeTarget;
    }

    private static final class State {
        final Tip[] tips = new Tip[TentaclesModifier.TENTACLE_COUNT];
        int lastTick = Integer.MIN_VALUE;
        float lastJab;
        float lastStrike;
        float lastCharge;
    }

    private static final Map<Integer, State> STATES = new ConcurrentHashMap<>();

    private TentacleSimulation() {}

    static void forget(int entityId) {
        STATES.remove(entityId);
    }

    /** Interpolated world position of tentacle {@code index}. */
    static Vec3 tip(LivingEntity entity, IHeroData data, int index, float partialTick, @Nullable Vec3[] anchors) {
        State state = STATES.computeIfAbsent(entity.getId(), k -> new State());
        if (state.lastTick != entity.tickCount) {
            int steps = state.lastTick == Integer.MIN_VALUE ? 1 : Math.max(1, Math.min(5, entity.tickCount - state.lastTick));
            state.lastTick = entity.tickCount;
            for (int s = 0; s < steps; s++) {
                step(entity, data, state, anchors);
            }
        }
        Tip tip = state.tips[Math.floorMod(index, state.tips.length)];
        return tip.prev.lerp(tip.pos, partialTick);
    }

    private static Vec3 offsetFromEyes(LivingEntity entity, double left, double up, double forward) {
        double yaw = Math.toRadians(entity.getYRot());
        double sin = Math.sin(yaw);
        double cos = Math.cos(yaw);
        return entity.position().add(left * cos - forward * sin, entity.getEyeHeight() + up, left * sin + forward * cos);
    }

    private static void step(LivingEntity entity, IHeroData data, State state, @Nullable Vec3[] anchors) {
        float jab = data.getFloat(TentaclesModifier.KEY_JAB_TIMER);
        float strike = data.getFloat(TentaclesModifier.KEY_STRIKE_TIMER);
        float charge = data.getFloat(TentaclesModifier.KEY_STRIKE_CHARGE);
        int grabId = data.getRaw(TentaclesModifier.KEY_GRAB_ID) == null ? -1 : data.getInt(TentaclesModifier.KEY_GRAB_ID);
        int count = state.tips.length;
        int jabIndex = Math.floorMod(data.getInt(TentaclesModifier.KEY_JAB_INDEX), count);
        int strikeIndex = Math.floorMod(data.getInt(TentaclesModifier.KEY_STRIKE_INDEX), count);
        int grabIndex = Math.floorMod(data.getInt(TentaclesModifier.KEY_GRAB_INDEX), count);
        boolean jabStarted = jab > state.lastJab + 0.5f;
        boolean strikeStarted = strike > state.lastStrike + 0.5f;
        float releasedCharge = Math.max(charge, state.lastCharge);
        Entity grabbed = grabId > -1 ? entity.level().getEntity(grabId) : null;
        Vec3 aim = jabStarted || strikeStarted ? aimPoint(entity) : null;

        for (int i = 0; i < count; i++) {
            double[] p = POSITIONS[i % POSITIONS.length];
            Vec3 target = offsetFromEyes(entity, p[0], p[1], p[2]);
            if (anchors != null && i < anchors.length && anchors[i] != null) {
                target = anchors[i];
            }
            if (charge > 0.0f && i == strikeIndex) {
                // Charging: the tentacle rears back beside the head (original offset 0.5 * side, 0, 0.5)
                target = offsetFromEyes(entity, 0.5 * Math.signum(p[0]), 0.0, 0.5);
            }
            if (grabbed != null && i == grabIndex) {
                target = grabbed.position().add(0.0, grabbed.getBbHeight() * 0.5, 0.0);
            }

            Tip tip = state.tips[i];
            if (tip == null) {
                tip = state.tips[i] = new Tip();
                tip.pos = tip.prev = target;
            }
            tip.prev = tip.pos;
            if (tip.pos.distanceToSqr(entity.position()) > 256.0) {
                tip.pos = tip.prev = target;
                tip.velocity = Vec3.ZERO;
            }
            if (jabStarted && i == jabIndex) {
                lunge(tip, aim, 2.0);
            }
            if (strikeStarted && i == strikeIndex) {
                double f = Math.min(1.0f, releasedCharge);
                lunge(tip, aim, 1.5 + f * f * 2.0);
            }

            if (tip.lungeTarget != null) {
                if (tip.pos.distanceTo(tip.lungeTarget) <= tip.velocity.length()) {
                    tip.pos = tip.lungeTarget;
                    tip.lungeTarget = null;
                } else {
                    tip.pos = tip.pos.add(tip.velocity);
                }
            } else {
                tip.velocity = tip.velocity.scale(0.4).add(target.subtract(tip.pos).scale(0.2));
                tip.pos = tip.pos.add(tip.velocity);
            }
        }
        state.lastJab = jab;
        state.lastStrike = strike;
        state.lastCharge = charge;
    }

    private static void lunge(Tip tip, Vec3 aim, double speed) {
        Vec3 direction = aim.subtract(tip.pos);
        if (direction.lengthSqr() > 1.0e-6) {
            tip.velocity = direction.normalize().scale(speed);
            tip.lungeTarget = aim;
        }
    }

    /** The entity or block the caster looks at, within tentacle range. */
    private static Vec3 aimPoint(LivingEntity entity) {
        Vec3 eye = entity.getEyePosition();
        Vec3 look = entity.getLookAngle();
        HitResult block = entity.pick(RANGE, 1.0f, false);
        Vec3 end = block.getType() != HitResult.Type.MISS ? block.getLocation() : eye.add(look.scale(RANGE));
        net.minecraft.world.phys.EntityHitResult hit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(
                entity, eye, end, entity.getBoundingBox().expandTowards(look.scale(RANGE)).inflate(1.0),
                e -> !e.isSpectator() && e.isPickable() && e != entity, end.distanceToSqr(eye));
        return hit != null ? hit.getLocation() : end;
    }
}
