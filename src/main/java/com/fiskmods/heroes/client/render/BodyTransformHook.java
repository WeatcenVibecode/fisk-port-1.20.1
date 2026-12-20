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
        Hero hero = HeroHelper.getHero(entity);
        if (hero == null) {
            return;
        }
        HeroRenderer renderer = HeroRendererRegistry.get(hero.getId());
        if (renderer == null || renderer.getCustomAnimations().isEmpty()) {
            return;
        }
        IHeroData data = HeroDataProvider.get(entity).orElse(null);
        if (data == null) {
            return;
        }
        float limbSwingAmount = entity.walkAnimation.speed(partialTick);
        float limbSwing = entity.walkAnimation.position(partialTick);
        FskEvalContext ctx = new FskEvalContext();
        ClientRenderEntityBridge.populateFskContext(ctx, entity, data, limbSwing, limbSwingAmount, partialTick);
        HeroPoseEvaluator.evaluateAnimations(renderer.getCustomAnimations().values(),
                ClientRenderEntityBridge.createRenderProxy(entity, data, partialTick), ctx);
        applyOps(ctx.getOut().ops, 1.0f, poseStack); // original passes 1 for the GLProxy.RENDER path
    }

    /** Pure application of the ordered directives; third-person only (first-person ops belong to the hand renderer). */
    static void applyOps(List<FskEvalContext.BodyOp> ops, float scale, PoseStack poseStack) {
        float px = 0, py = 0, pz = 0;
        boolean pivotSet = false;
        for (FskEvalContext.BodyOp op : ops) {
            if (op.firstPerson()) {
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
                        poseStack.mulPose(new Quaternionf().fromAxisAngleDeg(op.x() / len, op.y() / len, op.z() / len, op.angle()));
                    }
                    if (pivotSet) {
                        poseStack.translate(-px * 0.6f * scale, -py * 1.8f * scale, -pz * 0.6f * scale);
                    }
                }
                case TRANSLATE -> poseStack.translate(op.x() * scale, op.y() * scale, op.z() * scale);
            }
        }
    }
}
