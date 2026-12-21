package com.fiskmods.heroes.client.render.effect;

import com.fiskmods.heroes.client.model.TabulaModel;
import com.fiskmods.heroes.client.pack.HeroRenderer;
import com.fiskmods.heroes.client.pack.RenderEntityProxy;
import com.fiskmods.heroes.client.pack.RenderScriptObjects;
import com.fiskmods.heroes.client.render.AdditiveVertexConsumer;
import com.fiskmods.heroes.client.render.TentacleGeometry;
import com.fiskmods.heroes.common.data.IHeroData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;

/**
 * Renders articulated suit tentacles (Doctor Octopus): segment chain ending in claw head,
 * anchored to the player's body part configured in the hero renderer.
 */
public final class TentacleEffectRenderer {
    private TentacleEffectRenderer() {}

    public static void renderTentacles(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            @Nullable HumanoidModel<?> model,
            HeroRenderer heroRenderer,
            RenderEntityProxy entityProxy,
            IHeroData data,
            @Nullable LivingEntity entity,
            float partialTick,
            float timeTicks
    ) {
        RenderScriptObjects.RenderProperty prop = heroRenderer.findProperty("fiskheroes:tentacles");
        if (prop == null || model == null || prop.tentacles.isEmpty() || !prop.isConditionMet(entityProxy)) {
            return;
        }
        float deploy = data.getFloat("fiskheroes:tentacles_timer");
        if (deploy <= 0.02f) {
            return;
        }
        float smooth = deploy * deploy * (3.0f - 2.0f * deploy);
        int maxSegments = Math.max(1, prop.segments);
        double segLen = prop.segmentLength > 0.0 ? prop.segmentLength : 1.8;
        float grab = data.getFloat("fiskheroes:tentacle_grab_timer");
        float strikeCharge = data.getFloat("fiskheroes:tentacle_strike_charge");
        float strikeLunge = data.getFloat("fiskheroes:tentacle_strike_timer");
        float jab = data.getFloat("fiskheroes:tentacle_jab_timer");
        int jabIndex = Math.floorMod(data.getInt("fiskheroes:tentacle_jab_count") - 1, Math.max(1, prop.tentacles.size()));
        int grabIndex = Math.min(2, prop.tentacles.size() - 1);
        Vec3 aimTarget = null;
        Vec3 grabTarget = null;
        float bodyYaw = 0.0f;
        if (entity != null) {
            bodyYaw = net.minecraft.util.Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
            Vec3 feet = entity.getPosition(partialTick);
            Vec3 eye = entity.getEyePosition(partialTick);
            Vec3 look = entity.getViewVector(partialTick);
            Vec3 end = eye.add(look.scale(7.0));
            net.minecraft.world.phys.HitResult blockHit = entity.pick(7.0, partialTick, false);
            Vec3 aimWorld = blockHit != null && blockHit.getType() != net.minecraft.world.phys.HitResult.Type.MISS
                    ? blockHit.getLocation() : end;
            net.minecraft.world.phys.EntityHitResult entityHit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(
                    entity, eye, aimWorld, entity.getBoundingBox().expandTowards(look.scale(7.0)).inflate(1.0),
                    e -> !e.isSpectator() && e.isPickable() && e != entity, aimWorld.distanceToSqr(eye));
            if (entityHit != null) {
                aimWorld = entityHit.getLocation();
            }
            aimTarget = TentacleGeometry.worldToModel(aimWorld.subtract(feet), bodyYaw);
            int grabId = data.getRaw("fiskheroes:tentacle_grab_id") == null ? -1 : data.getInt("fiskheroes:tentacle_grab_id");
            if (grabId > -1 && entity.level().getEntity(grabId) != null) {
                Entity grabbed = entity.level().getEntity(grabId);
                grabTarget = TentacleGeometry.worldToModel(
                        grabbed.getPosition(partialTick).add(0.0, grabbed.getBbHeight() * 0.5, 0.0).subtract(feet), bodyYaw);
            }
        }

        ModelPart anchor = EffectRenderUtil.resolveAnchorPart(model, prop.anchor.bone);
        for (int i = 0; i < prop.tentacles.size(); i++) {
            Map<String, Object> cfg = prop.tentacles.get(i);
            double[] off = EffectRenderUtil.toDoubleTriple(cfg.get("offset"), 0.0);
            double[] dir = EffectRenderUtil.toDoubleTriple(cfg.get("direction"), 0.0);
            Vec3 base = TentacleGeometry.scriptToModel(off[0], off[1], off[2]);
            Vec3 direction = TentacleGeometry.scriptToModel(dir[0], dir[1], dir[2]);
            // Bias resting tentacles toward the player's look direction instead of hanging flat behind
            if (entity != null && aimTarget != null) {
                Vec3 lookBias = aimTarget.subtract(base);
                if (lookBias.lengthSqr() > 1.0e-4) {
                    direction = direction.normalize().scale(0.55).add(lookBias.normalize().scale(0.45)).normalize();
                }
            }
            List<Vec3> joints = TentacleGeometry.buildChain(base, direction, segLen, maxSegments, smooth, timeTicks, i);
            if (joints.size() < 2) {
                continue;
            }
            float reach = 0.0f;
            Vec3 target = null;
            float grabAmount = 0.0f;
            float strikeAmount = 0.0f;
            if (i == grabIndex && grabTarget != null && grab > 0.01f) {
                reach = Math.max(reach, grab);
                target = grabTarget;
                grabAmount = grab;
            }
            if (i <= 1 && strikeLunge > 0.01f && aimTarget != null) {
                reach = Math.max(reach, (float) Math.sin(Math.PI * Math.min(1.0, (1.0 - strikeLunge) * 1.4 + 0.15)));
                target = aimTarget;
                strikeAmount = strikeLunge;
            } else if (i <= 1 && strikeCharge > 0.01f) {
                reach = Math.max(reach, strikeCharge);
                target = base.add(0.0, -22.0, 6.0);
                strikeAmount = strikeCharge;
            }
            if (i == jabIndex && jab > 0.01f && aimTarget != null && target == null) {
                reach = (float) Math.sin(Math.PI * (1.0 - jab));
                target = aimTarget;
            }
            if (target != null && reach > 0.01f) {
                Vec3 rest = joints.get(joints.size() - 1);
                Vec3 blended = rest.add(target.subtract(rest).scale(reach));
                List<Vec3> reachJoints = TentacleGeometry.buildReachChain(base, blended, segLen, maxSegments);
                if (reachJoints.size() >= 2) {
                    joints = reachJoints;
                }
            }

            poseStack.pushPose();
            if (anchor != null) {
                anchor.translateAndRotate(poseStack);
            }
            RenderEntityProxy tentacleProxy = entityProxy.withTentacle(i, grabAmount, strikeAmount);
            for (int j = 0; j < joints.size() - 1; j++) {
                double stretch = Math.max(1.0, TentacleGeometry.spacing(joints, j) / segLen);
                drawTentacleModel(poseStack, buffers, packedLight, heroRenderer, tentacleProxy, prop.segmentModel,
                        joints.get(j), joints.get(j + 1).subtract(joints.get(j)), (float) stretch);
            }
            Vec3 last = joints.get(joints.size() - 1);
            Vec3 lastDir = last.subtract(joints.get(joints.size() - 2));
            drawTentacleModel(poseStack, buffers, packedLight, heroRenderer, tentacleProxy, prop.headModel, last, lastDir, 1.0f);
            poseStack.popPose();
        }
    }

    private static void drawTentacleModel(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            HeroRenderer heroRenderer,
            RenderEntityProxy proxy,
            @Nullable RenderScriptObjects.ModelResource res,
            Vec3 pivot,
            Vec3 direction,
            float axisStretch
    ) {
        if (res == null || res.definition == null || direction.lengthSqr() < 1.0e-9) {
            return;
        }
        TabulaModel.BakedTabulaModel baked = EffectRenderUtil.getOrBake(res.definition);
        baked.resetPoses();
        EffectRenderUtil.evaluateTabulaAnimations(baked, List.copyOf(res.animations), proxy);

        ResourceLocation baseTex = EffectRenderUtil.resolveAvailableTexture(heroRenderer, proxy, res.texture.baseKey);
        ResourceLocation lightsTex = EffectRenderUtil.resolveAvailableTexture(heroRenderer, proxy, res.texture.lightsKey);

        poseStack.pushPose();
        poseStack.translate(pivot.x / 16.0, pivot.y / 16.0, pivot.z / 16.0);
        // Tabula parts extend along model -Y; rotate that axis onto the chain direction.
        Vec3 d = direction.normalize();
        poseStack.mulPose(new org.joml.Quaternionf().rotationTo(0.0f, -1.0f, 0.0f, (float) d.x, (float) d.y, (float) d.z));
        if (axisStretch != 1.0f) {
            poseStack.scale(1.0f, axisStretch, 1.0f);
        }
        if (baseTex != null) {
            VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(baseTex));
            baked.getRoot().render(poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
        }
        if (lightsTex != null) {
            VertexConsumer vc = AdditiveVertexConsumer.of(buffers, lightsTex);
            baked.getRoot().render(poseStack, vc, 0xF000F0, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
        }
        poseStack.popPose();
    }
}
