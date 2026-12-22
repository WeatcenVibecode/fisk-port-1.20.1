package com.fiskmods.heroes.client.render;

import com.fiskmods.fsk.FskEvalContext;
import com.fiskmods.heroes.client.animation.HeroPoseEvaluator;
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
        List<FskEvalContext.BodyOp> ops = evaluate(entity, partialTick);
        if (ops != null) {
            applyOps(ops, 1.0f, poseStack); // original passes 1 for the GLProxy.RENDER path
        }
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
        if (renderer == null || renderer.getCustomAnimations().isEmpty()) {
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
