package com.fiskmods.heroes.client.animation;

import com.fiskmods.fsk.FskEvalContext;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Evaluates a hero's active {@link AnimationResource} stack against a {@link FskEvalContext}
 * and applies bone transforms onto a Minecraft 1.20.1 {@link HumanoidModel} or named {@link ModelPart} tree.
 */
public final class HeroPoseEvaluator {
    private HeroPoseEvaluator() {}

    public static void seedHumanoidBones(FskEvalContext ctx, HumanoidModel<?> model) {
        seedPart(ctx, "head", model.head);
        seedPart(ctx, "body", model.body);
        seedPart(ctx, "rightArm", model.rightArm);
        seedPart(ctx, "leftArm", model.leftArm);
        seedPart(ctx, "rightLeg", model.rightLeg);
        seedPart(ctx, "leftLeg", model.leftLeg);
    }

    private static void seedPart(FskEvalContext ctx, String name, ModelPart part) {
        ctx.set(name + "_rotX", part.xRot);
        ctx.set(name + "_rotY", part.yRot);
        ctx.set(name + "_rotZ", part.zRot);
        ctx.set(name + "_posX", part.x);
        ctx.set(name + "_posY", part.y);
        ctx.set(name + "_posZ", part.z);
    }

    public static FskEvalContext evaluateAnimations(
            Collection<AnimationResource> animations,
            Object entityProxy,
            FskEvalContext ctx
    ) {
        List<AnimationResource> sorted = animations.stream()
                .sorted(Comparator.comparingInt(a -> a.priority))
                .toList();
        for (AnimationResource anim : sorted) {
            anim.evaluate(entityProxy, ctx);
        }
        return ctx;
    }

    /**
     * Evaluates the renderer's custom animations plus any active animation events
     * ({@code FLIGHT_DIVE}, {@code FLIGHT_DIVE_ROLL}) registered via {@code utils.addAnimationEvent}.
     */
    public static FskEvalContext evaluateWithEvents(
            com.fiskmods.heroes.client.pack.HeroRenderer renderer,
            com.fiskmods.heroes.common.data.IHeroData data,
            Object entityProxy,
            FskEvalContext ctx
    ) {
        renderer.getCustomAnimations().values().stream()
                .sorted(Comparator.comparingInt(a -> a.priority))
                .forEach(a -> a.evaluateCustom(entityProxy, ctx));
        Map<String, com.fiskmods.heroes.client.pack.RenderScriptObjects.AnimationEventResource> events = renderer.getAnimationEvents();
        if (!events.isEmpty() && data.getBoolean("fiskheroes:flight_diving")) {
            evaluateEvent(events.get("FLIGHT_DIVE"), entityProxy, ctx);
            if (data.getFloat("fiskheroes:barrel_roll_timer") != 0.0f) {
                evaluateEvent(events.get("FLIGHT_DIVE_ROLL"), entityProxy, ctx);
            }
        }
        return ctx;
    }

    private static void evaluateEvent(
            com.fiskmods.heroes.client.pack.RenderScriptObjects.AnimationEventResource event,
            Object entityProxy,
            FskEvalContext ctx
    ) {
        if (event == null || event.entries.isEmpty()) {
            return;
        }
        AnimationResource anim = event.entries.get(0).anim();
        if (anim != null) {
            anim.evaluate(entityProxy, ctx);
        }
    }

    public static void applyToHumanoidModel(FskEvalContext ctx, HumanoidModel<?> model) {
        Map<String, FskEvalContext.BoneTransform> bones = ctx.extractBoneTransforms();
        applyBone(bones.get("head"), model.head);
        applyBone(bones.get("head"), model.hat);
        applyBone(bones.get("body"), model.body);
        applyBone(bones.get("rightArm"), model.rightArm);
        applyBone(bones.get("leftArm"), model.leftArm);
        applyBone(bones.get("rightLeg"), model.rightLeg);
        applyBone(bones.get("leftLeg"), model.leftLeg);
    }

    public static void applyToNamedParts(FskEvalContext ctx, Map<String, ModelPart> parts) {
        Map<String, FskEvalContext.BoneTransform> bones = ctx.extractBoneTransforms();
        for (Map.Entry<String, FskEvalContext.BoneTransform> entry : bones.entrySet()) {
            ModelPart part = parts.get(entry.getKey());
            if (part != null) {
                applyBone(entry.getValue(), part);
            }
        }
    }

    private static void applyBone(FskEvalContext.BoneTransform bt, ModelPart part) {
        if (bt == null) {
            return;
        }
        part.xRot = bt.rotX;
        part.yRot = bt.rotY;
        part.zRot = bt.rotZ;
        part.x = bt.posX;
        part.y = bt.posY;
        part.z = bt.posZ;
    }
}
