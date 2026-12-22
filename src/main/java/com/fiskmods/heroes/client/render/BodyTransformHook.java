package com.fiskmods.heroes.client.render;

import com.fiskmods.fsk.FskEvalContext;
import com.fiskmods.heroes.client.animation.ClientAnimations;
import com.fiskmods.heroes.client.animation.HeroPoseEvaluator;
import com.fiskmods.heroes.common.web.WebRopeEntity;
import com.fiskmods.heroes.common.web.WebSwing;
import com.mojang.math.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import com.fiskmods.heroes.client.pack.HeroRenderer;
import com.fiskmods.heroes.client.pack.HeroRendererRegistry;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;

import java.util.List;

/**
 * Applies the whole-body {@code out "rotate" / "translate" / "pivot"} directives of the hero's {@code .fsk} animations (original
 * {@code BodyAnimation.listen}): the horizontal boost-flight pose, barrel roll, dives, web-swing lean and so on. Called from
 * {@code LivingEntityRenderer.render} right after {@code setupRotations}, the same place as 1.7.10's
 * {@code ModelHelper.rotateCorpse} (origin at the feet, Y up, yaw already applied).
 */
public final class BodyTransformHook {
    private BodyTransformHook() {}

    public static void apply(LivingEntity entity, float partialTick, PoseStack poseStack) {
        GlidePose.rotateBody(entity, partialTick, poseStack); // original rotateCorpse: gliding comes first
        rotateWebSwing(entity, partialTick, poseStack);
        List<FskEvalContext.BodyOp> ops = evaluate(entity, partialTick);
        if (ops != null) {
            applyOps(ops, 1.0f, poseStack); // original passes 1 for the GLProxy.RENDER path
        }
    }

    /**
     * Original {@code ModelHelper.rotateWebSwing}: while hanging from a rope the body leans along the arc of the swing
     * and rolls towards the anchor.
     */
    private static void rotateWebSwing(LivingEntity entity, float partialTick, PoseStack poseStack) {
        IHeroData data = HeroDataProvider.get(entity).orElse(null);
        if (data == null) {
            return;
        }
        float timer = ClientAnimations.swingTimer(data, partialTick) * (1.0f - data.getFloat(WebSwing.DATA_RAPPEL_TIMER));
        WebRopeEntity rope = timer > 0.0f ? WebSwing.ropeOf(entity, data) : null;
        if (rope == null) {
            return;
        }
        Vec3 pos = entity.getPosition(partialTick);
        Vec3 d = rope.getPosition(partialTick).add(0.0, rope.getBbHeight() / 2.0, 0.0).subtract(pos.x, pos.y + 1.62, pos.z);
        Vec3 motion = new Vec3(entity.getX() - entity.xo, entity.getY() - entity.yo, entity.getZ() - entity.zo);
        double yaw = Math.toRadians(Mth.lerp(partialTick, entity.yRotO, entity.getYRot()));
        double speed = Math.min(motion.length(), 1.0);
        Vec3 forward = rotateAroundY(new Vec3(0.0, 0.0, 1.0), yaw);
        // Not Vec3.normalize: a resting wearer must keep a zero motion here, like the original
        Vec3 heading = motion.normalize().add(entity.getViewVector(partialTick));
        heading = heading.scale(speed).add(forward.scale(1.0 - speed));

        double pitch = Math.toDegrees(Math.atan2(heading.y, Math.sqrt(heading.x * heading.x + heading.z * heading.z)));
        double roll = rotateAroundY(new Vec3(d.x, 0.0, d.z).normalize().scale(d.length()), yaw).x * speed;
        float f = (float) ((Math.sin((timer * 2.0 - 1.0) * Math.PI / 2.0) + 1.0) / 2.0); // FiskMath.curve
        poseStack.translate(0.0, 1.62, 0.0);
        poseStack.mulPose(Axis.XP.rotationDegrees((float) pitch * f));
        poseStack.mulPose(Axis.ZP.rotationDegrees((float) roll * f));
        poseStack.translate(0.0, -1.62, 0.0);
    }

    private static Vec3 rotateAroundY(Vec3 v, double angle) {
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        return new Vec3(v.x * cos + v.z * sin, v.y, v.z * cos - v.x * sin);
    }

    /**
     * Original {@code HeroRenderer.applyFirstPerson}: the {@code out "firstPerson"} directives (aiming, dual aiming) turn the hand
     * right before the first-person arm is drawn. {@code mirrored} is the off-hand.
     */
    public static void applyFirstPerson(LivingEntity entity, float partialTick, PoseStack poseStack, boolean mirrored) {
        List<FskEvalContext.BodyOp> ops = evaluate(entity, partialTick);
        if (ops != null) {
            applyOps(ops, 1.0f, poseStack, true, mirrored);
        }
    }

    @javax.annotation.Nullable
    private static List<FskEvalContext.BodyOp> evaluate(LivingEntity entity, float partialTick) {
        Hero hero = HeroHelper.getHero(entity);
        if (hero == null) {
            return null;
        }
        HeroRenderer renderer = HeroRendererRegistry.get(hero.getId());
        if (renderer == null || renderer.getCustomAnimations().isEmpty() && renderer.getAnimationEvents().isEmpty()) {
            return null;
        }
        IHeroData data = HeroDataProvider.get(entity).orElse(null);
        if (data == null) {
            return null;
        }
        float limbSwingAmount = entity.walkAnimation.speed(partialTick);
        float limbSwing = entity.walkAnimation.position(partialTick);
        FskEvalContext ctx = new FskEvalContext();
        ClientRenderEntityBridge.populateFskContext(ctx, entity, data, limbSwing, limbSwingAmount, partialTick);
        HeroPoseEvaluator.evaluateWithEvents(renderer, data,
                ClientRenderEntityBridge.createRenderProxy(entity, data, partialTick), ctx);
        return ctx.getOut().ops;
    }

    /** How far the body animation tilts forward, in degrees (the original measures this from the Mocap matrix). */
    public static float bodyPitch(LivingEntity entity) {
        List<FskEvalContext.BodyOp> ops = evaluate(entity, 1.0f);
        float pitch = 0.0f;
        if (ops != null) {
            for (FskEvalContext.BodyOp op : ops) {
                if (!op.firstPerson() && op.kind() == FskEvalContext.BodyOp.Kind.ROTATE && Math.abs(op.x()) > 0.5f) {
                    pitch -= op.angle() * Math.signum(op.x());
                }
            }
        }
        return pitch;
    }

    /** Pure application of the ordered directives for the third-person body. */
    static void applyOps(List<FskEvalContext.BodyOp> ops, float scale, PoseStack poseStack) {
        applyOps(ops, scale, poseStack, false, false);
    }

    private static void applyOps(List<FskEvalContext.BodyOp> ops, float scale, PoseStack poseStack, boolean firstPerson,
                                 boolean mirrored) {
        float sign = mirrored ? -1.0f : 1.0f;
        float px = 0, py = 0, pz = 0;
        boolean pivotSet = false;
        for (FskEvalContext.BodyOp op : ops) {
            if (op.firstPerson() != firstPerson) {
                continue;
            }
            switch (op.kind()) {
                case PIVOT -> {
                    px = op.x();
                    py = op.y();
                    pz = op.z();
                    pivotSet = true;
                }
                case ROTATE -> {
                    if (pivotSet) {
                        poseStack.translate(px * 0.6f * scale, py * 1.8f * scale, pz * 0.6f * scale);
                    }
                    float len = (float) Math.sqrt(op.x() * op.x() + op.y() * op.y() + op.z() * op.z());
                    if (len > 1.0e-6f) {
                        poseStack.mulPose(new Quaternionf().fromAxisAngleDeg(op.x() / len, sign * op.y() / len, sign * op.z() / len, op.angle()));
                    }
                    if (pivotSet) {
                        poseStack.translate(-px * 0.6f * scale, -py * 1.8f * scale, -pz * 0.6f * scale);
                    }
                }
                case TRANSLATE -> poseStack.translate(sign * op.x() * scale, op.y() * scale, op.z() * scale);
            }
        }
    }
}
