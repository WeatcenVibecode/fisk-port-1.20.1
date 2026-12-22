package com.fiskmods.fisktag.client.weapon;

import com.fiskmods.fisktag.FiskTagWeaponAnimation;
import com.fiskmods.fisktag.FiskTagWeaponDef;
import com.fiskmods.fsk.FskEvalContext;
import com.fiskmods.heroes.client.animation.HeroPoseEvaluator;
import com.fiskmods.heroes.client.pack.RenderScriptObjects;
import com.fiskmods.heroes.client.render.ClientRenderEntityBridge;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;

import java.util.Comparator;

/** Arm pose of a held weapon (original {@code ItemFTWeapon.applyItemAnimations}), after the hero's own animations. */
final class WeaponPose {
    private WeaponPose() {}

    static void apply(Object modelObj, LivingEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks,
                      float netHeadYaw, float headPitch) {
        if (!(modelObj instanceof HumanoidModel<?> model) || entity == null) {
            return;
        }
        FiskTagWeaponDef def = FiskTagWeaponAnimation.heldWeapon(entity);
        WeaponRenderer renderer = def == null ? null : WeaponRenderers.of(entity.getMainHandItem());
        if (renderer == null) {
            return;
        }
        float partial = Minecraft.getInstance().getFrameTime();
        boolean leftHanded = entity.getMainArm() == HumanoidArm.LEFT;
        ModelPart main = leftHanded ? model.leftArm : model.rightArm;
        ModelPart off = leftHanded ? model.rightArm : model.leftArm;

        if (WeaponItemRenderer.isDouble(def)) {
            float side = leftHanded ? -1 : 1;
            float f = 0.25f;
            main.xRot *= f;
            main.yRot *= f;
            main.zRot *= f;
            off.xRot *= f / 2;
            off.yRot *= f;
            off.zRot *= f;
            main.x -= side * 0.5f;
            main.z += 1;
            main.xRot -= 0.8f;
            main.yRot -= side * 0.7f;
            main.zRot += side * 0.1f;
            off.xRot -= model.crouching ? 0.9f : 0.7f;
            off.yRot += side * 0.4f;
            off.zRot -= side * 0.2f;

            float aiming = WeaponClientState.aiming(entity, partial);
            if (aiming > 0) {
                float headX = Math.min(Mth.wrapDegrees(headPitch) * Mth.DEG_TO_RAD, 0.6f);
                float headY = side * Mth.wrapDegrees(netHeadYaw) * Mth.DEG_TO_RAD;
                float deg = Math.abs(headY) / (Mth.PI / 2);
                aiming = WeaponItemRenderer.curve(aiming);
                main.x += side * aiming;
                main.xRot += aiming * (0.1f + headX);
                main.yRot += side * aiming * (0.4f + headY - headX * 0.25f);
                main.z += aiming * (1.5f + Math.min(headY * 4, 0) * (1 - deg) - deg * 2);
                off.x -= side * aiming * (1.5f + Math.max(headY, -0.5f));
                off.z -= aiming * (0.5f + Math.max(headY, -0.5f));
                off.y = 2 + aiming;
                off.xRot -= aiming * (0.5f - headX * 1.3f + Math.min(headX + 1, 0));
                off.yRot += side * aiming * (0.4f + Math.min(headY, 0.5f) * 1.25f - headX * 0.25f + 0.4f * Math.min(headX, 0));
                off.zRot += side * aiming * (0.2f + Math.max(headX, 0) + Math.min(headX, 0) * 0.7f);
            }
        } else if (WeaponItemRenderer.isDual(def) && entity.getOffhandItem().isEmpty()) {
            // 1.7.10 holds the second gun with the same raised arm as the first
            off.xRot = off.xRot * 0.5f - Mth.PI / 10;
        }
        playerAnimations(model, renderer, entity, limbSwing, limbSwingAmount, partial);
        if (model instanceof PlayerModel<?> player) {
            player.leftSleeve.copyFrom(player.leftArm);
            player.rightSleeve.copyFrom(player.rightArm);
        }
    }

    private static void playerAnimations(HumanoidModel<?> model, WeaponRenderer renderer, LivingEntity entity,
                                         float limbSwing, float limbSwingAmount, float partial) {
        if (renderer.script().playerAnimations.isEmpty()) {
            return;
        }
        IHeroData data = HeroDataProvider.get(entity).orElse(null);
        if (data == null) {
            return;
        }
        WeaponEntity view = new WeaponEntity(entity, partial);
        FskEvalContext ctx = new FskEvalContext();
        HeroPoseEvaluator.seedHumanoidBones(ctx, model);
        ClientRenderEntityBridge.populateFskContext(ctx, entity, data, limbSwing, limbSwingAmount, 1.0f);
        renderer.script().playerAnimations.stream()
                .sorted(Comparator.comparingInt((RenderScriptObjects.JsAnimationResource a) -> a.priority))
                .forEach(animation -> animation.evaluateCustom(view, ctx));
        HeroPoseEvaluator.applyToHumanoidModel(ctx, model);
    }
}
