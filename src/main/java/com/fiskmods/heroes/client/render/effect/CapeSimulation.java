package com.fiskmods.heroes.client.render.effect;

import com.fiskmods.heroes.client.pack.RenderScriptObjects;
import com.fiskmods.heroes.client.render.BodyTransformHook;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** 1:1 port of the original cape physics ({@code client/render/Cape.tick}), one state per wearer, ticked once per game tick. */
public final class CapeSimulation {

    public static final class State {
        private float angle;
        private float prevAngle;
        private float curve;
        private float prevCurve;
        private float flare;
        private float prevFlare;
        private float flutter;
        private float prevFlutter;
        private int lastTick = Integer.MIN_VALUE;

        public float angle(float partial) { return Mth.lerp(partial, prevAngle, angle); }
        public float curve(float partial) { return Mth.lerp(partial, prevCurve, curve); }
        public float flare(float partial) { return Mth.lerp(partial, prevFlare, flare); }
        public float flutter(float partial) { return Mth.lerp(partial, prevFlutter, flutter); }
    }

    private static final Map<Integer, State> STATES = new ConcurrentHashMap<>();

    private CapeSimulation() {}

    @Nullable
    public static State peek(LivingEntity entity) {
        return STATES.get(entity.getId());
    }

    public static State tick(LivingEntity entity, RenderScriptObjects.CapePhysicsResource physics) {
        State s = STATES.computeIfAbsent(entity.getId(), k -> new State());
        if (s.lastTick != entity.tickCount) {
            int steps = s.lastTick == Integer.MIN_VALUE ? 1 : Math.max(1, Math.min(5, entity.tickCount - s.lastTick));
            s.lastTick = entity.tickCount;
            Vec3 motion = new Vec3(entity.getX() - entity.xo, entity.getY() - entity.yo, entity.getZ() - entity.zo);
            float bodyAngle = BodyTransformHook.bodyPitch(entity);
            for (int i = 0; i < steps; i++) {
                step(s, motion, entity.yBodyRot, bodyAngle, (float) physics.weight, (float) physics.maxFlare,
                        (float) physics.flareDegree, (float) physics.flareFactor, (float) physics.flareElasticity,
                        (float) physics.headingAngle, (float) physics.restAngle, (float) physics.restFlare,
                        (float) physics.idleFlutter, (float) physics.flutterSpeed, (float) physics.flutterFactor);
            }
        }
        return s;
    }

    private static void step(State s, Vec3 m, float bodyYaw, float bodyAngle, float weight, float maxFlare, float flareDegree,
                             float flareFactor, float flareElasticity, float headingAngle, float restAngle, float restFlare,
                             float idleFlutter, float flutterSpeed, float flutterFactor) {
        s.prevAngle = s.angle;
        s.prevCurve = s.curve;
        s.prevFlare = s.flare;
        s.prevFlutter = s.flutter;

        float heading = -(float) (Math.atan2(m.y, Math.sqrt(m.x * m.x + m.z * m.z)) * 180.0 / Math.PI);
        float speed = (float) m.length();
        float angle = rotLerp(s.angle, heading + headingAngle - 6.0f, 0.4f * Math.min(speed / weight, 2.0f));
        s.flare += (float) ((Math.min(restFlare + flareDegree * Math.log1p(flareFactor * speed), 1.0) * maxFlare - s.flare)
                / Math.max(1.0f, flareElasticity));
        float angle0 = angle;
        angle -= bodyAngle + restAngle;
        angle += (Math.min(speed, 1.0f) - 1.0f) * angle / 14.0f * Mth.sqrt(weight);
        angle += bodyAngle + restAngle;
        s.curve = Mth.clamp((angle0 - angle) / 3.0f, 0.0f, 1.0f) * (1.0f - Math.min(speed, 1.0f));

        // Walking backwards pushes the cape against the body
        double yaw = Math.toRadians(bodyYaw);
        double localZ = m.z * Math.cos(yaw) - m.x * Math.sin(yaw);
        float reverse = 1.0f - 0.9f * Mth.clamp(-(float) localZ * 4.0f, 0.0f, 1.0f);
        angle = (angle - bodyAngle) * reverse + bodyAngle;
        s.curve *= reverse;

        float unwrapped = angle;
        angle = Mth.wrapDegrees(angle);
        if (angle != unwrapped) {
            s.prevAngle += angle - unwrapped;
        }
        if (angle < bodyAngle || Float.isNaN(angle)) {
            angle = bodyAngle;
        }
        s.angle = angle;
        s.flutter += (float) (idleFlutter + flutterSpeed * Math.log1p(flutterFactor * speed));
    }

    private static float rotLerp(float a, float b, float t) {
        return a + t * Mth.wrapDegrees(b - a);
    }
}
