package com.fiskmods.heroes.client.render;

import com.fiskmods.heroes.client.pack.HeroRenderer;
import com.fiskmods.heroes.client.pack.HeroRendererRegistry;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * The gliding pose of the original {@code ModelHelper}: the whole body lies down along the look direction
 * ({@code rotateGliding}) and the arms spread into the wings (the {@code GLIDING_TIMER} block of the model angles).
 */
public final class GlidePose {
    private GlidePose() {}

    /** Eased gliding progress between the previous and the current tick. */
    private static float progress(LivingEntity entity, float partialTick) {
        IHeroData data = HeroDataProvider.get(entity).orElse(null);
        if (data == null) {
            return 0.0f;
        }
        float now = data.getFloat("fiskheroes:gliding_timer");
        float prev = data.getRaw("fiskheroes:prev_gliding_timer") != null
                ? data.getFloat("fiskheroes:prev_gliding_timer") : now;
        float t = Mth.lerp(partialTick, prev, now);
        return t > 0.0f ? (float) ((Math.sin((t * 2.0 - 1.0) * Math.PI / 2.0) + 1.0) / 2.0) : 0.0f;
    }

    private static Vec3 motion(LivingEntity entity) {
        return new Vec3(entity.getX() - entity.xo, entity.getY() - entity.yo, entity.getZ() - entity.zo);
    }

    /** Body rotation; called with the origin at the feet and the body yaw already applied. */
    public static void rotateBody(LivingEntity entity, float partialTick, PoseStack poseStack) {
        float f = progress(entity, partialTick);
        if (f <= 0.0f) {
            return;
        }
        Vec3 look = entity.getViewVector(partialTick);
        Vec3 motion = motion(entity);
        double vel = motion.x * motion.x + motion.z * motion.z;
        double dir = look.x * look.x + look.z * look.z;
        poseStack.mulPose(Axis.XP.rotationDegrees(f * -(entity.getViewXRot(partialTick) + 90.0f)));
        if (vel > 0.0 && dir > 0.0) {
            double cos = Mth.clamp((motion.x * look.x + motion.z * look.z) / Math.sqrt(vel * dir), -1.0, 1.0);
            double cross = motion.x * look.z - motion.z * look.x;
            poseStack.mulPose(Axis.YP.rotationDegrees((float) (Math.signum(cross) * Math.acos(cos) * 180.0 / Math.PI)));
        }
    }

    /** Arm and head angles, applied to the vanilla pose before the hero's {@code .fsk} animations. */
    public static void apply(HumanoidModel<?> model, LivingEntity entity, float partialTick) {
        float t = progress(entity, partialTick);
        if (t <= 0.0f) {
            return;
        }
        Hero hero = HeroHelper.getHero(entity);
        HeroRenderer renderer = hero != null ? HeroRendererRegistry.get(hero.getId()) : null;
        if (renderer == null) {
            return;
        }
        boolean cape = renderer.getCreatedEffects().stream().anyMatch(e -> "fiskheroes:cape".equals(e.type));
        boolean wingsuit = renderer.getCreatedEffects().stream().anyMatch(e -> "fiskheroes:wingsuit".equals(e.type));
        float swing = entity.getAttackAnim(partialTick);
        float f = 1.0f - (swing > 0.5f ? 1.0f - swing : swing) * 2.0f;
        float dive = 1.0f;
        Vec3 motion = motion(entity);
        if (motion.y < 0.0) {
            dive = 1.0f - (float) Math.pow(-motion.normalize().y, 1.5);
        }
        float spread = dive * -1.570796f - (1.0f - dive) * 0.261799f;

        model.head.xRot = model.head.xRot * (1.0f - t) - t * (float) (Math.PI / 4.0);
        model.hat.xRot = model.head.xRot;

        // The running swing dies away as the body spreads into the glide: arms and legs are held still
        float still = 1.0f - t;
        if (swing <= 0.0f) {
            model.rightArm.xRot *= still;
        }
        model.leftArm.xRot *= still;
        model.rightLeg.xRot *= still;
        model.leftLeg.xRot *= still;

        boolean rightBusy = !entity.getMainHandItem().isEmpty();
        boolean leftBusy = !entity.getOffhandItem().isEmpty();
        if (cape) {
            if (!rightBusy) {
                model.rightArm.zRot -= t * spread * 0.8f * f;
                model.rightArm.xRot -= t * 0.025f * f;
            }
            if (!leftBusy) {
                model.leftArm.zRot += t * spread * 0.8f;
                model.leftArm.xRot -= t * 0.025f;
            }
        } else if (wingsuit) {
            model.rightArm.zRot -= t * spread * 0.8f * f;
            model.rightArm.xRot += t * 0.25f * f;
            model.leftArm.zRot += t * spread * 0.8f;
            model.leftArm.xRot += t * 0.25f;
            model.rightLeg.zRot -= t * spread * 0.1f * f;
            model.rightLeg.xRot += t * 0.15f * f;
            model.leftLeg.zRot += t * spread * 0.1f;
            model.leftLeg.xRot += t * 0.15f;
        } else {
            float turn = Mth.wrapDegrees(entity.getViewYRot(partialTick) - entity.yBodyRot) / 180.0f;
            if (!rightBusy) {
                model.rightArm.zRot -= t * spread * 0.8f * f;
                model.rightArm.xRot += (t * 0.2f - turn * 0.4f) * f;
            }
            if (!leftBusy) {
                model.leftArm.zRot += t * spread * 0.8f;
                model.leftArm.xRot += t * 0.2f + turn * 0.4f;
            }
        }
    }
}
