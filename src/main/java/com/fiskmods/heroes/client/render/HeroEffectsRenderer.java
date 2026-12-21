package com.fiskmods.heroes.client.render;

import com.fiskmods.fsk.FskEvalContext;
import com.fiskmods.heroes.client.animation.HeroPoseEvaluator;
import com.fiskmods.heroes.client.model.BeamModelDefinition;
import com.fiskmods.heroes.client.model.MeshDefinition;
import com.fiskmods.heroes.client.model.ShapeModelDefinition;
import com.fiskmods.heroes.client.model.TabulaModel;
import com.fiskmods.heroes.client.pack.HeroRenderer;
import com.fiskmods.heroes.client.pack.RenderEntityProxy;
import com.fiskmods.heroes.client.pack.RenderScriptObjects;
import com.fiskmods.heroes.common.data.IHeroData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Renders FiskHeroes script-driven 3D armor attachments: Tabula models, opening masks,
 * dynamic double-sided capes with lights, wings/wingsuits, curved shields/blades, booster flames,
 * mandalas/cannon energy lines, bound beams, metal heat, vibration blur, chest/ears/antennae, and overlays.
 */
public final class HeroEffectsRenderer {
    private static final ResourceLocation WHITE_TEX = new ResourceLocation("minecraft", "textures/misc/white.png");
    private static final Map<TabulaModel, TabulaModel.BakedTabulaModel> BAKED_CACHE = new WeakHashMap<>();

    private HeroEffectsRenderer() {}

    public static void renderEffects(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            @Nullable HumanoidModel<?> model,
            HeroRenderer heroRenderer,
            RenderEntityProxy entityProxy,
            String renderLayer,
            boolean isFirstPersonArm,
            float timeTicks
    ) {
        List<RenderScriptObjects.EffectDrawCall> calls = heroRenderer.renderEffects(entityProxy, renderLayer, isFirstPersonArm);
        for (RenderScriptObjects.EffectDrawCall call : calls) {
            if (isFirstPersonArm && isThirdPersonOnlyEffect(call)) {
                continue;
            }
            if (isFirstPersonArm && call.ignoreAnchor()) {
                // Camera-centered effects (e.g. Mysterio's big charging rune) render in onRenderHand camera space
                continue;
            }
            renderSingleEffect(poseStack, buffers, packedLight, model, heroRenderer, entityProxy, renderLayer, call, timeTicks, false, isFirstPersonArm);
            if (call.mirror() && !isFirstPersonArm) {
                renderSingleEffect(poseStack, buffers, packedLight, model, heroRenderer, entityProxy, renderLayer, call, timeTicks, true, false);
            }
        }
    }

    public static void renderCameraCenteredFirstPersonEffects(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            @Nullable HumanoidModel<?> model,
            HeroRenderer heroRenderer,
            RenderEntityProxy entityProxy,
            String renderLayer,
            float timeTicks
    ) {
        List<RenderScriptObjects.EffectDrawCall> calls = heroRenderer.renderEffects(entityProxy, renderLayer, true);
        for (RenderScriptObjects.EffectDrawCall call : calls) {
            if (!call.ignoreAnchor() || isThirdPersonOnlyEffect(call)) {
                continue;
            }
            renderSingleEffect(poseStack, buffers, packedLight, model, heroRenderer, entityProxy, renderLayer, call, timeTicks, false, true);
        }
    }

    private static boolean isThirdPersonOnlyEffect(RenderScriptObjects.EffectDrawCall call) {
        return switch (call.type()) {
            case "fiskheroes:cape", "fiskheroes:wings", "fiskheroes:wingsuit",
                 "fiskheroes:opening_mask", "fiskheroes:ears", "fiskheroes:antennae",
                 "fiskheroes:chest", "fiskheroes:vibration" -> true;
            default -> false;
        };
    }

    public static void renderActiveBeams(
            PoseStack poseStack,
            MultiBufferSource buffers,
            @Nullable HumanoidModel<?> model,
            HeroRenderer heroRenderer,
            @Nullable LivingEntity entity,
            IHeroData data,
            RenderEntityProxy entityProxy,
            boolean isFirstPersonArm,
            float timeTicks
    ) {
        boolean energyProj = data.getBoolean("fiskheroes:energy_projection");
        boolean chargedBeam = data.getBoolean("fiskheroes:beam_shooting");
        boolean heatVision = data.getBoolean("fiskheroes:heat_vision");
        boolean charging = !chargedBeam && data.getBoolean("fiskheroes:beam_charging");
        float charge = charging ? (float) entityProxy.getInterpolatedData("fiskheroes:beam_charge") : 0.0f;
        if (charging && charge <= 0.01f) {
            charge = data.getFloat("fiskheroes:beam_charge");
        }
        int cdTicks = data.getInt("fiskheroes:cooldown");
        boolean coolingDown = !chargedBeam && !charging && cdTicks > 0;
        float cdProgress = coolingDown ? Math.max(0.0f, Math.min(1.0f, cdTicks / 40.0f)) : 0.0f;
        boolean showChargeRing = charging && charge > 0.01f;
        boolean showCooldownRing = coolingDown && cdProgress > 0.01f && heroRenderer.findProperty("fiskheroes:charged_beam") != null;
        if (!energyProj && !chargedBeam && !heatVision && !showChargeRing && !showCooldownRing) {
            return;
        }

        if (energyProj) {
            renderBoundBeamProperty(poseStack, buffers, model, entity, heroRenderer.findProperty("fiskheroes:energy_projection"), entityProxy, isFirstPersonArm, timeTicks, 24.0f, false, false);
        }
        if (chargedBeam) {
            renderBoundBeamProperty(poseStack, buffers, model, entity, heroRenderer.findProperty("fiskheroes:charged_beam"), entityProxy, isFirstPersonArm, timeTicks, 32.0f, true, false);
        }
        if (heatVision) {
            renderBoundBeamProperty(poseStack, buffers, model, entity, heroRenderer.findProperty("fiskheroes:heat_vision"), entityProxy, isFirstPersonArm, timeTicks, 28.0f, false, true);
        }
        // Render translucent radial charge ring (fills 0->1) or cooldown ring (drains 1->0) in both 1st and 3rd person
        if (showChargeRing) {
            renderChargedBeamRing(poseStack, buffers, model, heroRenderer.findProperty("fiskheroes:charged_beam"), isFirstPersonArm, charge, false);
        } else if (showCooldownRing) {
            renderChargedBeamRing(poseStack, buffers, model, heroRenderer.findProperty("fiskheroes:charged_beam"), isFirstPersonArm, cdProgress, true);
        }
    }

    /**
     * Draws the articulated suit tentacles (Doctor Octopus): a chain of segment models ending in a claw head, anchored
     * to a body part as configured by {@code renderer.bindProperty("fiskheroes:tentacles").setTentacles([...])}.
     */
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
        // Attack poses are an approximation (the 1.7.10 original simulates one EntityTentacle per arm):
        // grab -> tentacle 2, strike -> tentacles 0 and 1, jab -> tentacles in turn.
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

        ModelPart anchor = resolveAnchorPart(model, prop.anchor.bone);
        for (int i = 0; i < prop.tentacles.size(); i++) {
            Map<String, Object> cfg = prop.tentacles.get(i);
            double[] off = toDoubleTriple(cfg.get("offset"), 0.0);
            double[] dir = toDoubleTriple(cfg.get("direction"), 0.0);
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
            // Attack poses: blend the tip from its rest position to the action's target.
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
                // Wind-up: raise the tentacle above the head.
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
        TabulaModel.BakedTabulaModel baked = BAKED_CACHE.computeIfAbsent(res.definition, TabulaModel::bake);
        baked.resetPoses();
        if (!res.animations.isEmpty()) {
            FskEvalContext ctx = new FskEvalContext();
            for (Map.Entry<String, ModelPart> partEntry : baked.getPartsByName().entrySet()) {
                String boneName = partEntry.getKey();
                if (boneName.contains("#")) continue;
                ModelPart part = partEntry.getValue();
                ctx.set(boneName + "_rotX", part.xRot);
                ctx.set(boneName + "_rotY", part.yRot);
                ctx.set(boneName + "_rotZ", part.zRot);
                ctx.set(boneName + "_posX", part.x);
                ctx.set(boneName + "_posY", part.y);
                ctx.set(boneName + "_posZ", part.z);
            }
            HeroPoseEvaluator.evaluateAnimations(List.copyOf(res.animations), proxy, ctx);
            HeroPoseEvaluator.applyToNamedParts(ctx, baked.getPartsByName());
        }
        ResourceLocation baseTex = resolveAvailableTexture(heroRenderer, proxy, res.texture.baseKey);
        ResourceLocation lightsTex = resolveAvailableTexture(heroRenderer, proxy, res.texture.lightsKey);

        poseStack.pushPose();
        poseStack.translate(pivot.x / 16.0, pivot.y / 16.0, pivot.z / 16.0);
        // Tabula parts extend along model -Y; rotate that axis onto the chain direction.
        Vec3 d = direction.normalize();
        poseStack.mulPose(new org.joml.Quaternionf().rotationTo(0.0f, -1.0f, 0.0f, (float) d.x, (float) d.y, (float) d.z));
        if (axisStretch != 1.0f) {
            poseStack.scale(1.0f, axisStretch, 1.0f); // stretch along the segment axis when reaching far targets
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

    private static void renderBoundBeamProperty(
            PoseStack poseStack,
            MultiBufferSource buffers,
            @Nullable HumanoidModel<?> model,
            @Nullable LivingEntity entity,
            @Nullable RenderScriptObjects.RenderProperty prop,
            RenderEntityProxy entityProxy,
            boolean isFirstPersonArm,
            float timeTicks,
            float beamLength,
            boolean isChargedBeam,
            boolean isHeatVision
    ) {
        if (prop == null || prop.constellation == null || !prop.isConditionMet(entityProxy)) {
            return;
        }
        BeamModelDefinition beamDef = prop.beamRenderer != null ? prop.beamRenderer.definition : null;
        int rgb = prop.color.rgb;
        String defaultAnchor = prop.anchor.bone;

        float effectiveLength = beamLength;
        Vec3 worldDir = null;
        if (entity != null && entity.level() != null) {
            Vec3 eye = entity.getEyePosition();
            Vec3 look = entity.getLookAngle().normalize();
            net.minecraft.world.phys.HitResult hit = entity.pick(beamLength, 0.0f, false);
            if (hit != null && hit.getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
                effectiveLength = (float) Math.max(0.5, Math.min(beamLength, eye.distanceTo(hit.getLocation())));
            }
            worldDir = look;
        }

        // Convert world look direction (both yaw AND pitch!) into entity model space
        // (where -Z is body forward, -Y is up, -X is body right).
        Vec3 modelDir = new Vec3(0.0, 0.0, -1.0);
        if (!isFirstPersonArm && entity != null && worldDir != null) {
            double bodyRad = Math.toRadians(entity.yBodyRot);
            double sin = Math.sin(bodyRad);
            double cos = Math.cos(bodyRad);
            // Rotate world (wx, wy, wz) into entity model space matching LivingEntityRenderer.setupRotations
            double mx = worldDir.x * cos + worldDir.z * sin;
            double my = -worldDir.y;
            double mz = worldDir.x * sin - worldDir.z * cos;
            modelDir = new Vec3(mx, my, mz).normalize();
        }
        Vec3 targetModelPos = modelDir.scale(effectiveLength);

        for (Map<String, Object> entry : prop.constellation.beams) {
            String anchor = entry.get("anchor") instanceof String s ? s : defaultAnchor;
            if (isFirstPersonArm && isHeatVision && "head".equals(anchor) && !entry.containsKey("firstPerson")) {
                continue;
            }
            double[] off = toDoubleTriple(entry.get(isFirstPersonArm && entry.containsKey("firstPerson") ? "firstPerson" : "offset"), 0.0);
            double[] size = toDoubleTriple(entry.get("size"), 1.5);

            if (isFirstPersonArm) {
                // First-person: preserve signed Y so top emitters stay above camera, mid near eye level,
                // and bottom below camera — converging symmetrically onto the crosshair (0, 0, -effectiveLength).
                boolean multiBeam = prop.constellation.beams.size() > 1;
                float fx = (float) (-off[0] / 16.0) * (multiBeam ? 1.15f : 1.0f);
                float fy = multiBeam ? (float) ((off[1] - 1.5) / 16.0) * 0.95f : (float) (off[1] / 16.0) * 0.15f - 0.22f;
                float fz = (float) Math.min(-0.45, off[2] / 16.0);
                Vec3 from = new Vec3(fx, fy, fz);
                Vec3 to = new Vec3(0.0, 0.0, -effectiveLength);
                Vec3 dir = to.subtract(from);
                float len = (float) dir.length();
                if (len < 0.05f) continue;
                dir = dir.normalize();

                poseStack.pushPose();
                poseStack.translate(from.x, from.y, from.z);
                poseStack.mulPose(new org.joml.Quaternionf().rotationTo(0.0f, 0.0f, -1.0f, (float) dir.x, (float) dir.y, (float) dir.z));
                float fpScale = isChargedBeam && multiBeam ? 0.32f : 0.48f;
                BeamTrailRenderer.renderBeam(poseStack, buffers, beamDef, rgb, len, (float) size[0] * fpScale, (float) size[1] * fpScale, timeTicks);
                poseStack.popPose();
            } else {
                // Compute emitter origin in entity model space (without rotating the beam by arm/head tilt)
                float ex = (float) (-off[0] / 16.0);
                float ey = (float) (off[1] / 16.0);
                float ez = (float) (off[2] / 16.0);
                org.joml.Vector3f origin = new org.joml.Vector3f(ex, ey, ez);
                if (model != null) {
                    ModelPart part = resolveAnchorPart(model, anchor);
                    if (part != null) {
                        PoseStack temp = new PoseStack();
                        part.translateAndRotate(temp);
                        temp.last().pose().transformPosition(origin);
                    }
                }
                Vec3 from = new Vec3(origin.x, origin.y, origin.z);
                // Converge all emitters (e.g. Mysterio's 2 hands, MK85's 6 backpack fins) to the exact same aim point!
                Vec3 aimCenter = new Vec3(0.0, -0.05, 0.0).add(targetModelPos);
                Vec3 dir = aimCenter.subtract(from);
                float len = (float) dir.length();
                if (len < 0.05f) continue;
                dir = dir.normalize();

                poseStack.pushPose();
                poseStack.translate(from.x, from.y, from.z);
                poseStack.mulPose(new org.joml.Quaternionf().rotationTo(0.0f, 0.0f, -1.0f, (float) dir.x, (float) dir.y, (float) dir.z));
                float wScale = isChargedBeam && prop.constellation.beams.size() > 1 ? 0.55f : 1.0f;
                BeamTrailRenderer.renderBeam(poseStack, buffers, beamDef, rgb, len, (float) size[0] * wScale, (float) size[1] * wScale, timeTicks);
                poseStack.popPose();
            }
        }
    }

    /** Draws a translucent radial charge ring (fills 0->1) or cooldown ring (drains 1->0) in 1st and 3rd person. */
    private static void renderChargedBeamRing(
            PoseStack poseStack,
            MultiBufferSource buffers,
            @Nullable HumanoidModel<?> model,
            @Nullable RenderScriptObjects.RenderProperty prop,
            boolean isFirstPersonArm,
            float progress,
            boolean isCooldown
    ) {
        if (prop == null) {
            return;
        }
        int rgb = prop.color.rgb;
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        if (isCooldown) {
            // Soften tint slightly while draining on cooldown
            r = Math.round(r * 0.7f);
            g = Math.round(g * 0.7f);
            b = Math.round(b * 0.7f);
        }
        int a = Math.max(70, Math.min(210, Math.round((isCooldown ? 130f : 175f) * Math.min(1f, progress * 1.4f))));

        poseStack.pushPose();
        float innerR;
        float outerR;
        if (isFirstPersonArm) {
            // Diegetic crosshair ring in front of the camera
            poseStack.translate(0.0f, 0.0f, -1.55f);
            innerR = 0.095f;
            outerR = 0.145f;
        } else {
            if (model != null) {
                ModelPart part = resolveAnchorPart(model, prop.anchor.bone);
                if (part != null) {
                    part.translateAndRotate(poseStack);
                }
            }
            // Place clearly in front of the player's torso/head, facing forward along -Z
            poseStack.translate(0.0f, 0.12f, -0.45f);
            innerR = 0.30f;
            outerR = 0.48f;
        }
        VertexConsumer vc = buffers.getBuffer(FiskRenderTypes.beamCore(WHITE_TEX));
        org.joml.Matrix4f mat = poseStack.last().pose();
        int segments = 32;
        int active = Math.max(1, Math.round(segments * Math.max(0f, Math.min(1f, progress))));
        for (int i = 0; i < active; i++) {
            double a0 = -Math.PI * 0.5 + (2.0 * Math.PI * i) / segments;
            double a1 = -Math.PI * 0.5 + (2.0 * Math.PI * (i + 1)) / segments;
            float x0i = (float) Math.cos(a0) * innerR, y0i = (float) Math.sin(a0) * innerR;
            float x0o = (float) Math.cos(a0) * outerR, y0o = (float) Math.sin(a0) * outerR;
            float x1i = (float) Math.cos(a1) * innerR, y1i = (float) Math.sin(a1) * innerR;
            float x1o = (float) Math.cos(a1) * outerR, y1o = (float) Math.sin(a1) * outerR;
            vc.vertex(mat, x0i, y0i, 0f).color(r, g, b, a).uv(0f, 0f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0xF000F0).normal(0f, 0f, 1f).endVertex();
            vc.vertex(mat, x0o, y0o, 0f).color(r, g, b, a).uv(0f, 1f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0xF000F0).normal(0f, 0f, 1f).endVertex();
            vc.vertex(mat, x1o, y1o, 0f).color(r, g, b, a).uv(1f, 1f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0xF000F0).normal(0f, 0f, 1f).endVertex();
            vc.vertex(mat, x1i, y1i, 0f).color(r, g, b, a).uv(1f, 0f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0xF000F0).normal(0f, 0f, 1f).endVertex();
        }
        poseStack.popPose();
    }

    private static void renderSingleEffect(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            @Nullable HumanoidModel<?> model,
            HeroRenderer heroRenderer,
            RenderEntityProxy entityProxy,
            String renderLayer,
            RenderScriptObjects.EffectDrawCall call,
            float timeTicks,
            boolean mirroredPass,
            boolean isFirstPersonArm
    ) {
        if ("fiskheroes:opening_mask".equals(call.type())) {
            if (call.opacity() <= 0.005 || model == null || mirroredPass) {
                return;
            }
            ResourceLocation baseTex = resolveAvailableTexture(heroRenderer, entityProxy, call.baseTextureKey());
            ResourceLocation lightsTex = resolveAvailableTexture(heroRenderer, entityProxy, call.lightsTextureKey());
            float alpha = (float) Math.max(0.0, Math.min(1.0, call.opacity()));
            renderOpeningMaskEffect(poseStack, buffers, packedLight, model, baseTex, lightsTex, call, alpha);
            return;
        }

        if (call.opacity() <= 0.005 || call.unfold() <= 0.005 || call.progress() <= 0.005) {
            return;
        }

        ResourceLocation baseTex = resolveAvailableTexture(heroRenderer, entityProxy, call.baseTextureKey());
        ResourceLocation lightsTex = resolveAvailableTexture(heroRenderer, entityProxy, call.lightsTextureKey());
        ResourceLocation layerTex = baseTex != null ? baseTex : resolveLayerTexture(heroRenderer, entityProxy, renderLayer);
        float alpha = (float) Math.max(0.0, Math.min(1.0, call.opacity()));

        // Full-body / part-space effects must render WITHOUT extra anchorPart.translateAndRotate
        switch (call.type()) {
            case "fiskheroes:overlay", "fiskheroes:glowerlay" -> {
                if (!mirroredPass) {
                    renderOverlayPass(poseStack, buffers, packedLight, model, baseTex, lightsTex, alpha,
                            "fiskheroes:glowerlay".equals(call.type()));
                }
                return;
            }
            case "fiskheroes:arm_overlay" -> {
                if (!mirroredPass) {
                    renderArmOverlayPass(poseStack, buffers, packedLight, model, baseTex, lightsTex, call, alpha);
                }
                return;
            }
            case "fiskheroes:metal_heat" -> {
                if (!mirroredPass) {
                    renderMetalHeatPass(poseStack, buffers, model, layerTex, alpha);
                }
                return;
            }
            case "fiskheroes:vibration" -> {
                if (!mirroredPass) {
                    ResourceLocation vibLights = lightsTex != null ? lightsTex : resolveLayerLightsTexture(heroRenderer, entityProxy, renderLayer);
                    renderVibrationPass(poseStack, buffers, packedLight, model, layerTex, vibLights, alpha, timeTicks);
                }
                return;
            }
            default -> {}
        }

        poseStack.pushPose();
        if (!call.ignoreAnchor() && model != null) {
            String anchorName = mirroredPass ? mirrorAnchor(call.anchor()) : call.anchor();
            ModelPart anchorPart = resolveAnchorPart(model, anchorName);
            if (anchorPart != null) {
                anchorPart.translateAndRotate(poseStack);
            }
        }

        float xSign = mirroredPass ? 1.0f : -1.0f;
        float rotSign = mirroredPass ? -1.0f : 1.0f;
        boolean isCannonPart = Math.abs(call.rotY()) > 1.0 || Math.abs(call.rotZ()) > 45.0;
        boolean curvedFirstPersonShield = isFirstPersonArm && "fiskheroes:shield".equals(call.type())
                && !isCannonPart
                && (Math.abs(call.curveX()) > 0.01 || Math.abs(call.curveY()) > 0.01);
        if (curvedFirstPersonShield) {
            // Keep curved shields (MK50/MK85) oriented upright in front of the forearm in first-person
            // while leaving flat blades (curve == 0) untouched.
            poseStack.translate(call.offsetX() * xSign / 16.0f * 0.65f, 0.35f, -0.08f);
            poseStack.mulPose(Axis.XP.rotationDegrees(-15.0f));
            poseStack.mulPose(Axis.YP.rotationDegrees(15.0f * rotSign));
        } else {
            poseStack.translate(call.offsetX() * xSign / 16.0f, call.offsetY() / 16.0f, call.offsetZ() / 16.0f);
            // 1.7.10 AbstractHeroEffectPositioned applies RotationOrder.ZYX
            if (call.rotZ() != 0) {
                poseStack.mulPose(Axis.ZP.rotationDegrees((float) call.rotZ() * rotSign));
            }
            if (call.rotY() != 0) {
                poseStack.mulPose(Axis.YP.rotationDegrees((float) call.rotY() * rotSign));
            }
            if (call.rotX() != 0) {
                poseStack.mulPose(Axis.XP.rotationDegrees((float) call.rotX()));
            }
        }
        if (mirroredPass) {
            // Match 1.7.10 AbstractHeroEffectPositioned.MirrorScalingMode.ROTATED (glRotatef(180, 0, 1, 0))
            // instead of negative X scale, which inverted winding and warped mirrored shields/backpacks (e.g. MK85).
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0f));
        }
        float sx = (float) (call.scaleX() == 0.0 ? 1.0 : call.scaleX());
        float sy = (float) (call.scaleY() == 0.0 ? 1.0 : call.scaleY());
        float sz = (float) (call.scaleZ() == 0.0 ? 1.0 : call.scaleZ());
        if (sx != 1.0f || sy != 1.0f || sz != 1.0f) {
            poseStack.scale(sx, sy, sz);
        }

        switch (call.type()) {
            case "fiskheroes:model" -> renderTabulaEffect(poseStack, buffers, packedLight, baseTex, lightsTex, call, entityProxy, alpha);
            case "fiskheroes:cape" -> renderCapeEffect(poseStack, buffers, packedLight, baseTex, lightsTex, call, entityProxy, alpha);
            case "fiskheroes:wings", "fiskheroes:wingsuit" ->
                    renderWingsEffect(poseStack, buffers, packedLight, baseTex, lightsTex, call, alpha, "fiskheroes:wingsuit".equals(call.type()));
            case "fiskheroes:shield" -> renderShieldEffect(poseStack, buffers, packedLight, baseTex, lightsTex, call, alpha);
            case "fiskheroes:chest" -> renderChestEffect(poseStack, buffers, packedLight, layerTex, lightsTex, call, alpha);
            case "fiskheroes:ears" -> renderEarsEffect(poseStack, buffers, packedLight, layerTex, lightsTex, call, alpha);
            case "fiskheroes:antennae" -> renderAntennaeEffect(poseStack, buffers, packedLight, layerTex, lightsTex, call, alpha);
            case "fiskheroes:booster" -> renderBoosterEffect(poseStack, buffers, call, timeTicks, alpha);
            case "fiskheroes:lines" -> renderShapeLinesEffect(poseStack, buffers, call, alpha);
            default -> {}
        }

        poseStack.popPose();
    }

    @Nullable
    private static ResourceLocation resolveAvailableTexture(
            HeroRenderer heroRenderer,
            RenderEntityProxy entityProxy,
            @Nullable String textureKey
    ) {
        ResourceLocation tex = heroRenderer.resolveTextureKey(textureKey);
        if (tex == null) {
            return null;
        }
        tex = DynamicTxTextureManager.resolve(tex, entityProxy);
        if (DynamicTxTextureManager.isGenerated(tex)) {
            return tex;
        }
        ResourceManager rm = Minecraft.getInstance().getResourceManager();
        return rm.getResource(tex).isPresent() ? tex : null;
    }

    @Nullable
    private static ResourceLocation resolveLayerTexture(
            HeroRenderer heroRenderer,
            RenderEntityProxy entityProxy,
            String renderLayer
    ) {
        ResourceLocation tex = heroRenderer.resolveTexture(entityProxy, renderLayer);
        if (tex == null) return null;
        tex = DynamicTxTextureManager.resolve(tex, entityProxy);
        if (DynamicTxTextureManager.isGenerated(tex)) return tex;
        ResourceManager rm = Minecraft.getInstance().getResourceManager();
        return rm.getResource(tex).isPresent() ? tex : null;
    }

    @Nullable
    private static ResourceLocation resolveLayerLightsTexture(
            HeroRenderer heroRenderer,
            RenderEntityProxy entityProxy,
            String renderLayer
    ) {
        ResourceLocation tex = heroRenderer.resolveLightsTexture(entityProxy, renderLayer);
        if (tex == null) return null;
        tex = DynamicTxTextureManager.resolve(tex, entityProxy);
        if (DynamicTxTextureManager.isGenerated(tex)) return tex;
        ResourceManager rm = Minecraft.getInstance().getResourceManager();
        return rm.getResource(tex).isPresent() ? tex : null;
    }

    private static void renderOpeningMaskEffect(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            HumanoidModel<?> model,
            @Nullable ResourceLocation baseTex,
            @Nullable ResourceLocation lightsTex,
            RenderScriptObjects.EffectDrawCall call,
            float alpha
    ) {
        ModelPart anchorPart = resolveAnchorPart(model, call.anchor());
        if (anchorPart == null || (baseTex == null && lightsTex == null)) {
            return;
        }
        ModelPart outerPart = "head".equals(call.anchor()) ? model.hat : null;

        float p = (float) Math.max(0.0, Math.min(1.0, call.progress()));
        float f1 = 1.0f - (float) Math.cos(p * (Math.PI / 2.0));
        float f2 = (float) Math.sin(p * (Math.PI / 2.0));
        float scale = 1.0f + 0.002f * p;

        float ax = anchorPart.x, ay = anchorPart.y, az = anchorPart.z;
        float arx = anchorPart.xRot, ary = anchorPart.yRot, arz = anchorPart.zRot;
        boolean aVis = anchorPart.visible;

        float ox = 0, oy = 0, oz = 0, orx = 0, ory = 0, orz = 0;
        boolean oVis = false;
        if (outerPart != null) {
            ox = outerPart.x; oy = outerPart.y; oz = outerPart.z;
            orx = outerPart.xRot; ory = outerPart.yRot; orz = outerPart.zRot;
            oVis = outerPart.visible;
        }

        poseStack.pushPose();
        anchorPart.translateAndRotate(poseStack);
        try {
            anchorPart.x = 0f; anchorPart.y = 0f; anchorPart.z = 0f;
            anchorPart.xRot = 0f; anchorPart.yRot = 0f; anchorPart.zRot = 0f;
            anchorPart.visible = true;
            if (outerPart != null) {
                outerPart.x = 0f; outerPart.y = 0f; outerPart.z = 0f;
                outerPart.xRot = 0f; outerPart.yRot = 0f; outerPart.zRot = 0f;
                outerPart.visible = true;
            }

            if (p > 0.001f) {
                poseStack.translate(
                        f2 * (float) call.offsetX() / 16.0f,
                        f1 * (float) call.offsetY() / 16.0f,
                        f2 * (float) call.offsetZ() / 16.0f
                );
                if (call.rotZ() != 0) poseStack.mulPose(Axis.ZP.rotationDegrees(p * (float) call.rotZ()));
                if (call.rotY() != 0) poseStack.mulPose(Axis.YP.rotationDegrees(p * (float) call.rotY()));
                if (call.rotX() != 0) poseStack.mulPose(Axis.XP.rotationDegrees(p * (float) call.rotX()));
                poseStack.scale(scale, scale, scale);
            }

            if (baseTex != null) {
                VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(baseTex));
                anchorPart.render(poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, alpha);
                if (outerPart != null) {
                    outerPart.render(poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, alpha);
                }
            }
            if (lightsTex != null) {
                VertexConsumer lvc = AdditiveVertexConsumer.of(buffers, lightsTex);
                anchorPart.render(poseStack, lvc, 0xF000F0, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, alpha);
                if (outerPart != null) {
                    outerPart.render(poseStack, lvc, 0xF000F0, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, alpha);
                }
            }
        } finally {
            anchorPart.x = ax; anchorPart.y = ay; anchorPart.z = az;
            anchorPart.xRot = arx; anchorPart.yRot = ary; anchorPart.zRot = arz;
            anchorPart.visible = aVis;
            if (outerPart != null) {
                outerPart.x = ox; outerPart.y = oy; outerPart.z = oz;
                outerPart.xRot = orx; outerPart.yRot = ory; outerPart.zRot = orz;
                outerPart.visible = oVis;
            }
            poseStack.popPose();
        }
    }

    private static void renderTabulaEffect(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            @Nullable ResourceLocation baseTex,
            @Nullable ResourceLocation lightsTex,
            RenderScriptObjects.EffectDrawCall call,
            RenderEntityProxy entityProxy,
            float alpha
    ) {
        if (call.model() == null || call.model().definition == null) {
            return;
        }
        TabulaModel.BakedTabulaModel baked = BAKED_CACHE.computeIfAbsent(call.model().definition, TabulaModel::bake);
        baked.resetPoses();

        if (!call.animations().isEmpty()) {
            FskEvalContext ctx = new FskEvalContext();
            for (Map.Entry<String, ModelPart> partEntry : baked.getPartsByName().entrySet()) {
                String boneName = partEntry.getKey();
                if (boneName.contains("#")) continue;
                ModelPart part = partEntry.getValue();
                ctx.set(boneName + "_rotX", part.xRot);
                ctx.set(boneName + "_rotY", part.yRot);
                ctx.set(boneName + "_rotZ", part.zRot);
                ctx.set(boneName + "_posX", part.x);
                ctx.set(boneName + "_posY", part.y);
                ctx.set(boneName + "_posZ", part.z);
            }
            HeroPoseEvaluator.evaluateAnimations(List.copyOf(call.animations()), entityProxy, ctx);
            HeroPoseEvaluator.applyToNamedParts(ctx, baked.getPartsByName());
        }

        if (baseTex != null) {
            VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(baseTex));
            baked.getRoot().render(poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, alpha);
        }
        if (lightsTex != null) {
            VertexConsumer vc = AdditiveVertexConsumer.of(buffers, lightsTex);
            baked.getRoot().render(poseStack, vc, 0xF000F0, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, alpha);
        }
    }

    private static void renderCapeEffect(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            @Nullable ResourceLocation baseTex,
            @Nullable ResourceLocation lightsTex,
            RenderScriptObjects.EffectDrawCall call,
            RenderEntityProxy entityProxy,
            float alpha
    ) {
        if (baseTex == null && lightsTex == null) {
            baseTex = WHITE_TEX;
        }
        int widthPx = Math.max(2, (int) Math.round(call.width() > 1.0 ? call.width() : 10.0));
        int lenPx = Math.max(8, (int) Math.round(call.length() > 1.0 ? call.length() : 24.0));
        float uWidth = widthPx / 64.0f;
        float vHeight = lenPx / 32.0f;

        poseStack.pushPose();
        // Exact 1.7.10 CapeRenderHandler attachment offset plus dynamic walking clearance so legs never clip through
        double motionLen = entityProxy.motionInterpolated().length();
        float walkFlare = (float) Math.min(28.0, motionLen * 120.0);
        float tiltDeg = 8.0f + Math.max(walkFlare, (float) Math.min(60.0, motionLen * 80.0));
        float zClearance = 0.165f + (float) Math.min(0.10, motionLen * 0.45);
        poseStack.translate(0.0f, -0.02f, zClearance);
        poseStack.mulPose(Axis.XP.rotationDegrees(tiltDeg));
        Matrix4f mat = poseStack.last().pose();

        MeshDefinition.EvaluatedGrid grid = (call.mesh() != null && call.mesh().definition != null)
                ? call.mesh().definition.evaluate(entityProxy, call.mesh().lastData, widthPx, lenPx)
                : null;

        if (baseTex != null) {
            VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(baseTex));
            drawCapePass(vc, mat, grid, widthPx, lenPx, uWidth, vHeight, alpha, packedLight, 0.0f);
        }
        if (lightsTex != null) {
            VertexConsumer lvc = AdditiveVertexConsumer.of(buffers, lightsTex);
            drawCapePass(lvc, mat, grid, widthPx, lenPx, uWidth, vHeight, alpha, 0xF000F0, 0.001f);
        }
        poseStack.popPose();
    }

    private static void drawCapePass(
            VertexConsumer vc,
            Matrix4f mat,
            @Nullable MeshDefinition.EvaluatedGrid grid,
            int widthPx,
            int lenPx,
            float uWidth,
            float vHeight,
            float alpha,
            int light,
            float zBias
    ) {
        if (grid != null) {
            MeshDefinition.MeshVertex[][] verts = grid.vertices();
            for (int r = 0; r < grid.rows(); r++) {
                float v0 = vHeight * ((float) r / grid.rows());
                float v1 = vHeight * ((float) (r + 1) / grid.rows());
                for (int c = 0; c < grid.cols(); c++) {
                    float u0 = uWidth * ((float) c / grid.cols());
                    float u1 = uWidth * ((float) (c + 1) / grid.cols());
                    MeshDefinition.MeshVertex a = verts[r][c];
                    MeshDefinition.MeshVertex b = verts[r + 1][c];
                    MeshDefinition.MeshVertex d = verts[r + 1][c + 1];
                    MeshDefinition.MeshVertex e = verts[r][c + 1];

                    float ax = (float) -a.vertX, ay = (float) a.vertY, az = (float) a.vertZ;
                    float bx = (float) -b.vertX, by = (float) b.vertY, bz = (float) b.vertZ;
                    float dx = (float) -d.vertX, dy = (float) d.vertY, dz = (float) d.vertZ;
                    float ex = (float) -e.vertX, ey = (float) e.vertY, ez = (float) e.vertZ;

                    // Front face [0..uWidth]
                    drawTexturedQuad(vc, mat,
                            ax, ay, az - zBias,
                            bx, by, bz - zBias,
                            dx, dy, dz - zBias,
                            ex, ey, ez - zBias,
                            u0, v0, u1, v1, 1f, 1f, 1f, alpha, light);
                    // Back face [uWidth..2*uWidth] with reversed winding
                    drawTexturedQuad(vc, mat,
                            ex, ey, ez + zBias,
                            dx, dy, dz + zBias,
                            bx, by, bz + zBias,
                            ax, ay, az + zBias,
                            u0 + uWidth, v0, u1 + uWidth, v1, 1f, 1f, 1f, alpha, light);
                }
            }
        } else {
            float hw = widthPx / 32.0f;
            float hl = lenPx / 16.0f;
            drawTexturedQuad(vc, mat,
                    -hw, 0f, -zBias,
                    -hw, hl, -zBias,
                    hw, hl, -zBias,
                    hw, 0f, -zBias,
                    0f, 0f, uWidth, vHeight, 1f, 1f, 1f, alpha, light);
            drawTexturedQuad(vc, mat,
                    hw, 0f, zBias,
                    hw, hl, zBias,
                    -hw, hl, zBias,
                    -hw, 0f, zBias,
                    uWidth, 0f, uWidth * 2f, vHeight, 1f, 1f, 1f, alpha, light);
        }
    }

    private static void renderWingsEffect(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            @Nullable ResourceLocation baseTex,
            @Nullable ResourceLocation lightsTex,
            RenderScriptObjects.EffectDrawCall call,
            float alpha,
            boolean isWingsuit
    ) {
        float unfold = (float) Math.max(0.0, Math.min(1.0, call.unfold()));
        float span = (isWingsuit ? 0.45f : 1.4f) * unfold;
        float height = isWingsuit ? 0.45f : 0.85f;
        ResourceLocation tex = baseTex != null ? baseTex : WHITE_TEX;

        for (int side : new int[]{-1, 1}) {
            poseStack.pushPose();
            if (isWingsuit) {
                poseStack.translate(side * 0.25f, 0.14f, 0.0f);
                poseStack.mulPose(Axis.YP.rotationDegrees(side * 8.0f));
            } else {
                poseStack.translate(side * 0.12f, 0.1f, 0.16f);
                poseStack.mulPose(Axis.YP.rotationDegrees(side * (15f - 10f * unfold)));
            }
            Matrix4f mat = poseStack.last().pose();
            float zOff = isWingsuit ? 0.0f : 0.12f;
            float zBot = isWingsuit ? 0.0f : 0.08f;

            VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(tex));
            drawTexturedQuad(vc, mat,
                    0f, 0f, 0f,
                    0f, height, 0f,
                    side * span, height * 0.9f, zOff,
                    side * span, -0.05f, zBot,
                    0f, 0f, 1f, 1f, 1f, 1f, 1f, alpha, packedLight);
            // Reverse winding for back face
            drawTexturedQuad(vc, mat,
                    side * span, -0.05f, zBot,
                    side * span, height * 0.9f, zOff,
                    0f, height, 0f,
                    0f, 0f, 0f,
                    1f, 0f, 0f, 1f, 1f, 1f, 1f, alpha, packedLight);

            if (lightsTex != null) {
                VertexConsumer lvc = AdditiveVertexConsumer.of(buffers, lightsTex);
                drawTexturedQuad(lvc, mat,
                        0f, 0f, 0.002f,
                        0f, height, 0.002f,
                        side * span, height * 0.9f, zOff + 0.002f,
                        side * span, -0.05f, zBot + 0.002f,
                        0f, 0f, 1f, 1f, 1f, 1f, 1f, alpha, 0xF000F0);
                drawTexturedQuad(lvc, mat,
                        side * span, -0.05f, zBot - 0.002f,
                        side * span, height * 0.9f, zOff - 0.002f,
                        0f, height, -0.002f,
                        0f, 0f, -0.002f,
                        1f, 0f, 0f, 1f, 1f, 1f, 1f, alpha, 0xF000F0);
            }
            poseStack.popPose();
        }
    }

    private static void renderShieldEffect(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            @Nullable ResourceLocation baseTex,
            @Nullable ResourceLocation lightsTex,
            RenderScriptObjects.EffectDrawCall call,
            float alpha
    ) {
        if (baseTex == null && lightsTex == null) {
            return;
        }
        boolean large = call.large();
        int segments = large ? 3 : 2;
        int rows = large ? 11 : 6;
        int centerRow = large ? 5 : 1;
        int cols = segments * 2 + 1;
        float texW = 32.0f;
        float texH = large ? 32.0f : 16.0f;
        float unfold = (float) Math.max(0.0, Math.min(1.0, call.unfold()));
        float cell = (2.0f / 16.0f) * unfold;

        double stepRadX = Math.toRadians(call.curveX() * unfold) / Math.max(1, rows - 2);
        double stepRadY = Math.toRadians(call.curveY() * unfold) / Math.max(1, segments);

        float[] rowY = new float[rows + 1];
        float[] rowZ = new float[rows + 1];
        float curY = -cell * 0.5f;
        float curZ = 0.0f;
        double pitch = 0.0;
        rowY[centerRow] = curY;
        rowZ[centerRow] = curZ;
        // Match 1.7.10 ModelRetractableShield: both positive curveX and positive curveY
        // bend toward +X in world space (which is local +Z before the YP(90) rotation below).
        for (int r = centerRow - 1; r >= 0; r--) {
            pitch -= stepRadX;
            curY -= (float) (cell * Math.cos(pitch));
            curZ -= (float) (cell * Math.sin(pitch));
            rowY[r] = curY;
            rowZ[r] = curZ;
        }
        curY = -cell * 0.5f;
        curZ = 0.0f;
        pitch = 0.0;
        for (int r = centerRow; r < rows; r++) {
            if (r > centerRow) {
                pitch += stepRadX;
            }
            curY += (float) (cell * Math.cos(pitch));
            curZ += (float) (cell * Math.sin(pitch));
            rowY[r + 1] = curY;
            rowZ[r + 1] = curZ;
        }

        float[] colX = new float[cols + 1];
        float[] colZ = new float[cols + 1];
        colX[segments] = -cell * 0.5f;
        colZ[segments] = 0.0f;
        colX[segments + 1] = cell * 0.5f;
        colZ[segments + 1] = 0.0f;

        float lx = colX[segments];
        float lz = 0.0f;
        double yawL = 0.0;
        for (int c = segments - 1; c >= 0; c--) {
            yawL += stepRadY;
            lx -= (float) (cell * Math.cos(yawL));
            lz += (float) (cell * Math.sin(yawL));
            colX[c] = lx;
            colZ[c] = lz;
        }
        float rx = colX[segments + 1];
        float rz = 0.0f;
        double yawR = 0.0;
        for (int c = segments + 2; c <= cols; c++) {
            yawR += stepRadY;
            rx += (float) (cell * Math.cos(yawR));
            rz += (float) (cell * Math.sin(yawR));
            colX[c] = rx;
            colZ[c] = rz;
        }

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(90.0f));
        Matrix4f mat = poseStack.last().pose();

        if (baseTex != null) {
            VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(baseTex));
            drawCurvedShieldGrid(vc, mat, rows, cols, texW, texH, rowY, rowZ, colX, colZ, alpha, packedLight, 0.0f, true);
        }
        if (lightsTex != null) {
            // Pure emissive shields (e.g. MK50 cannon_inner, MK85 energy shield) use fullbright translucent
            // so cyan/gold hues don't clip to flat white against the bright sky like additive blending does.
            VertexConsumer lvc = (baseTex == null)
                    ? buffers.getBuffer(RenderType.entityTranslucent(lightsTex))
                    : AdditiveVertexConsumer.of(buffers, lightsTex);
            drawCurvedShieldGrid(lvc, mat, rows, cols, texW, texH, rowY, rowZ, colX, colZ, alpha, 0xF000F0, 0.001f, baseTex == null);
        }
        poseStack.popPose();
    }

    private static void drawCurvedShieldGrid(
            VertexConsumer vc,
            Matrix4f mat,
            int rows,
            int cols,
            float texW,
            float texH,
            float[] rowY,
            float[] rowZ,
            float[] colX,
            float[] colZ,
            float alpha,
            int light,
            float zBias,
            boolean doubleSided
    ) {
        // Give curved shields a slight physical thickness (matching 1.7.10 ModelRetractableShield 3D boxes)
        float halfT = doubleSided ? 0.014f : 0.0f;
        for (int r = 0; r < rows; r++) {
            float v0 = (r * 2.0f) / texH;
            float v1 = ((r + 1) * 2.0f) / texH;
            for (int c = 0; c < cols; c++) {
                float u0 = (c * 2.0f) / texW;
                float u1 = ((c + 1) * 2.0f) / texW;

                float x0 = colX[c];
                float x1 = colX[c + 1];
                float y0 = rowY[r];
                float y1 = rowY[r + 1];
                float z00 = rowZ[r] + colZ[c] + zBias;
                float z10 = rowZ[r + 1] + colZ[c] + zBias;
                float z11 = rowZ[r + 1] + colZ[c + 1] + zBias;
                float z01 = rowZ[r] + colZ[c + 1] + zBias;

                drawTexturedQuad(vc, mat, x0, y0, z00 + halfT, x0, y1, z10 + halfT, x1, y1, z11 + halfT, x1, y0, z01 + halfT, u0, v0, u1, v1, 1f, 1f, 1f, alpha, light);
                if (doubleSided) {
                    drawTexturedQuad(vc, mat, x1, y0, z01 - halfT, x1, y1, z11 - halfT, x0, y1, z10 - halfT, x0, y0, z00 - halfT, u1, v0, u0, v1, 1f, 1f, 1f, alpha, light);
                }
            }
        }
    }

    private static void renderChestEffect(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            @Nullable ResourceLocation baseTex,
            @Nullable ResourceLocation lightsTex,
            RenderScriptObjects.EffectDrawCall call,
            float alpha
    ) {
        if (baseTex == null && lightsTex == null) {
            return;
        }
        float hw = 4.0f / 16.0f;
        float h = 4.0f / 16.0f;
        float extrudeDepth = Math.max(0.5f, (float) call.extrude()) * 1.5f / 16.0f;
        float u0 = 20.0f / 64.0f, u1 = 28.0f / 64.0f;
        float v0 = 20.0f / 64.0f, v1 = 24.0f / 64.0f;

        poseStack.pushPose();
        poseStack.translate(0.0f, (float) ((call.yOffset() + 2.0) / 16.0), -2.0f / 16.0f);
        poseStack.mulPose(Axis.XP.rotationDegrees(-28.0f));
        Matrix4f mat = poseStack.last().pose();

        if (baseTex != null) {
            VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(baseTex));
            drawChestPrism(vc, mat, hw, h, extrudeDepth, u0, v0, u1, v1, alpha, packedLight, 0.0f);
        }
        if (lightsTex != null) {
            VertexConsumer lvc = AdditiveVertexConsumer.of(buffers, lightsTex);
            drawChestPrism(lvc, mat, hw, h, extrudeDepth, u0, v0, u1, v1, alpha, 0xF000F0, 0.001f);
        }
        poseStack.popPose();
    }

    private static void drawChestPrism(
            VertexConsumer vc,
            Matrix4f mat,
            float hw,
            float h,
            float d,
            float u0,
            float v0,
            float u1,
            float v1,
            float alpha,
            int light,
            float bias
    ) {
        float zFront = -d - bias;
        float zBack = bias;
        // Front contoured face
        drawTexturedQuad(vc, mat, -hw, 0f, zFront, -hw, h, zFront, hw, h, zFront, hw, 0f, zFront,
                u0, v0, u1, v1, 1f, 1f, 1f, alpha, light);
        // Back face
        drawTexturedQuad(vc, mat, hw, 0f, zBack, hw, h, zBack, -hw, h, zBack, -hw, 0f, zBack,
                u1, v0, u0, v1, 1f, 1f, 1f, alpha, light);
        // Top & bottom caps
        drawTexturedQuad(vc, mat, -hw, 0f, zBack, -hw, 0f, zFront, hw, 0f, zFront, hw, 0f, zBack,
                u0, v0, u1, v0 + 0.01f, 1f, 1f, 1f, alpha, light);
        drawTexturedQuad(vc, mat, -hw, h, zFront, -hw, h, zBack, hw, h, zBack, hw, h, zFront,
                u0, v1 - 0.01f, u1, v1, 1f, 1f, 1f, alpha, light);
        // Left & right sides
        drawTexturedQuad(vc, mat, -hw, 0f, zBack, -hw, h, zBack, -hw, h, zFront, -hw, 0f, zFront,
                u0, v0, u0 + 0.01f, v1, 1f, 1f, 1f, alpha, light);
        drawTexturedQuad(vc, mat, hw, 0f, zFront, hw, h, zFront, hw, h, zBack, hw, 0f, zBack,
                u1 - 0.01f, v0, u1, v1, 1f, 1f, 1f, alpha, light);
    }

    private static void renderEarsEffect(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            @Nullable ResourceLocation baseTex,
            @Nullable ResourceLocation lightsTex,
            RenderScriptObjects.EffectDrawCall call,
            float alpha
    ) {
        if (baseTex == null && lightsTex == null) {
            return;
        }
        float w = 2.5f / 16.0f;
        float h = 5.0f / 16.0f;
        boolean customTex = call.baseTextureKey() != null;
        float u0 = customTex ? 0.0f : (8.0f / 64.0f);
        float u1 = customTex ? 1.0f : (16.0f / 64.0f);
        float v0 = 0.0f;
        float v1 = customTex ? 1.0f : (8.0f / 64.0f);

        for (int side : new int[]{-1, 1}) {
            poseStack.pushPose();
            poseStack.translate(side * (4.0f / 16.0f - (float) call.inset()), -6.0f / 16.0f, 0.0f);
            if (call.angle() != 0.0) {
                poseStack.mulPose(Axis.ZP.rotationDegrees(side * (float) call.angle()));
            }
            Matrix4f mat = poseStack.last().pose();
            if (baseTex != null) {
                VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(baseTex));
                drawTexturedQuad(vc, mat, -w * 0.5f, -h, 0f, -w * 0.5f, 0f, 0f, w * 0.5f, 0f, 0f, w * 0.5f, -h, 0f,
                        u0, v0, u1, v1, 1f, 1f, 1f, alpha, packedLight);
                drawTexturedQuad(vc, mat, w * 0.5f, -h, 0f, w * 0.5f, 0f, 0f, -w * 0.5f, 0f, 0f, -w * 0.5f, -h, 0f,
                        u1, v0, u0, v1, 1f, 1f, 1f, alpha, packedLight);
            }
            if (lightsTex != null) {
                VertexConsumer lvc = AdditiveVertexConsumer.of(buffers, lightsTex);
                drawTexturedQuad(lvc, mat, -w * 0.5f, -h, 0.001f, -w * 0.5f, 0f, 0.001f, w * 0.5f, 0f, 0.001f, w * 0.5f, -h, 0.001f,
                        u0, v0, u1, v1, 1f, 1f, 1f, alpha, 0xF000F0);
                drawTexturedQuad(lvc, mat, w * 0.5f, -h, -0.001f, w * 0.5f, 0f, -0.001f, -w * 0.5f, 0f, -0.001f, -w * 0.5f, -h, -0.001f,
                        u1, v0, u0, v1, 1f, 1f, 1f, alpha, 0xF000F0);
            }
            poseStack.popPose();
        }
    }

    private static void renderAntennaeEffect(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            @Nullable ResourceLocation baseTex,
            @Nullable ResourceLocation lightsTex,
            RenderScriptObjects.EffectDrawCall call,
            float alpha
    ) {
        ResourceLocation tex = baseTex != null ? baseTex : WHITE_TEX;
        float w = 0.8f / 16.0f;
        float h = 5.5f / 16.0f * (float) call.unfold();
        float tilt = call.angle() != 0.0 ? (float) call.angle() : 20.0f;
        boolean customTex = call.baseTextureKey() != null;
        float u0 = customTex ? 0.0f : (8.0f / 64.0f);
        float u1 = customTex ? 1.0f : (10.0f / 64.0f);
        float v0 = 0.0f;
        float v1 = customTex ? 1.0f : (8.0f / 64.0f);

        for (int side : new int[]{-1, 1}) {
            poseStack.pushPose();
            poseStack.translate(side * 2.5f / 16.0f, -8.0f / 16.0f, -2.5f / 16.0f);
            poseStack.mulPose(Axis.XP.rotationDegrees(tilt));
            poseStack.mulPose(Axis.ZP.rotationDegrees(side * 8.0f));
            Matrix4f mat = poseStack.last().pose();

            VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(tex));
            drawTexturedQuad(vc, mat, -w * 0.5f, -h, 0f, -w * 0.5f, 0f, 0f, w * 0.5f, 0f, 0f, w * 0.5f, -h, 0f,
                    u0, v0, u1, v1, 1f, 1f, 1f, alpha, packedLight);
            drawTexturedQuad(vc, mat, w * 0.5f, -h, 0f, w * 0.5f, 0f, 0f, -w * 0.5f, 0f, 0f, -w * 0.5f, -h, 0f,
                    u1, v0, u0, v1, 1f, 1f, 1f, alpha, packedLight);

            if (lightsTex != null) {
                VertexConsumer lvc = AdditiveVertexConsumer.of(buffers, lightsTex);
                drawTexturedQuad(lvc, mat, -w * 0.5f, -h, 0.001f, -w * 0.5f, 0f, 0.001f, w * 0.5f, 0f, 0.001f, w * 0.5f, -h, 0.001f,
                        u0, v0, u1, v1, 1f, 1f, 1f, alpha, 0xF000F0);
                drawTexturedQuad(lvc, mat, w * 0.5f, -h, -0.001f, w * 0.5f, 0f, -0.001f, -w * 0.5f, 0f, -0.001f, -w * 0.5f, -h, -0.001f,
                        u1, v0, u0, v1, 1f, 1f, 1f, alpha, 0xF000F0);
            }
            poseStack.popPose();
        }
    }

    private static void renderBoosterEffect(
            PoseStack poseStack,
            MultiBufferSource buffers,
            RenderScriptObjects.EffectDrawCall call,
            float timeTicks,
            float alpha
    ) {
        float prog = (float) Math.max(0.0, Math.min(1.0, call.progress()));
        if (prog <= 0.01f) return;
        float w = (float) Math.max(0.04f, call.width() * 0.04f * prog);
        float h = (float) Math.max(0.08f, call.height() * 0.06f * prog * (0.9f + 0.1f * Math.sin(timeTicks * 0.9f)));
        poseStack.pushPose();
        poseStack.mulPose(Axis.XP.rotationDegrees(90.0f));
        BeamTrailRenderer.renderBeam(poseStack, buffers, null, call.colorRgb(), h, w * 12f, w * 12f, timeTicks);
        poseStack.popPose();
    }

    private static void renderShapeLinesEffect(
            PoseStack poseStack,
            MultiBufferSource buffers,
            RenderScriptObjects.EffectDrawCall call,
            float alpha
    ) {
        if (call.shape() == null) return;
        VertexConsumer vc = buffers.getBuffer(FiskRenderTypes.beamCore(WHITE_TEX));
        Matrix4f mat = poseStack.last().pose();
        int rgb = call.colorRgb();
        float r = ((rgb >> 16) & 0xFF) / 255f;
        float g = ((rgb >> 8) & 0xFF) / 255f;
        float b = (rgb & 0xFF) / 255f;
        float lineAlpha = Math.min(alpha, 0.92f);
        float prog = (float) Math.max(0.0, Math.min(1.0, call.progress()));
        float maxScale = Math.max(0.5f, (float) Math.max(Math.abs(call.scaleX()), Math.abs(call.scaleY())));
        float thick = 0.012f / maxScale;

        if (call.shape().definition != null) {
            boolean isLines = "LINES".equalsIgnoreCase(call.shape().definition.getDataFormat());
            for (ShapeModelDefinition.ShapeEntry entry : call.shape().definition.getShapes()) {
                poseStack.pushPose();
                if (entry.rotX() != 0f) poseStack.mulPose(Axis.XP.rotationDegrees(entry.rotX()));
                if (entry.rotY() != 0f) poseStack.mulPose(Axis.YP.rotationDegrees(entry.rotY()));
                if (entry.rotZ() != 0f) poseStack.mulPose(Axis.ZP.rotationDegrees(entry.rotZ()));
                Matrix4f entryMat = poseStack.last().pose();

                float[] pts = entry.points();
                if ((isLines || (pts != null && pts.length >= 6)) && pts != null && pts.length >= 6) {
                    float unit = prog / 16.0f;
                    for (int i = 0; i <= pts.length - 6; i += 3) {
                        float x0 = pts[i] * unit;
                        float y0 = pts[i + 1] * unit;
                        float z0 = pts[i + 2] * unit;
                        float x1 = pts[i + 3] * unit;
                        float y1 = pts[i + 4] * unit;
                        float z1 = pts[i + 5] * unit;
                        drawShapeRibbonSegment(vc, entryMat, x0, y0, z0, x1, y1, z1, thick, r, g, b, alpha);
                    }
                } else if (entry.sides() >= 3 && entry.radius() > 0f) {
                    int sides = entry.sides();
                    float rad = entry.radius() * prog / 16.0f;
                    double maxRad = Math.toRadians(call.shape().definition.getMaxAngle());
                    for (int i = 0; i < sides; i++) {
                        double a0 = maxRad * i / sides;
                        double a1 = maxRad * (i + 1) / sides;
                        float x0 = (float) (Math.sin(a0) * rad);
                        float z0 = (float) (Math.cos(a0) * rad);
                        float x1 = (float) (Math.sin(a1) * rad);
                        float z1 = (float) (Math.cos(a1) * rad);
                        drawShapeRibbonSegment(vc, entryMat, x0, 0f, z0, x1, 0f, z1, thick, r, g, b, alpha);
                    }
                }
                poseStack.popPose();
            }
        }

        for (Map<String, Object> line : call.shape().boundLines) {
            double[] start = toDoubleTriple(line.get("start"), 0.0);
            double[] end = toDoubleTriple(line.get("end"), 0.0);
            double[] size = toDoubleTriple(line.get("size"), 1.0);
            float sx = (float) (-start[0] * prog / 16.0);
            float sy = (float) (start[1] * prog / 16.0);
            float sz = (float) (start[2] * prog / 16.0);
            float ex = (float) (-end[0] * prog / 16.0);
            float ey = (float) (end[1] * prog / 16.0);
            float ez = (float) (end[2] * prog / 16.0);
            float hw = (float) Math.max(0.005, (size[0] * 0.012 * prog) / maxScale);
            float hh = (float) Math.max(0.005, (size[1] * 0.012 * prog) / maxScale);
            float dx = ex - sx;
            float dz = ez - sz;
            float segLen = (float) Math.sqrt(dx * dx + dz * dz);
            float px = segLen > 1e-4f ? (-dz / segLen) * hw : hw;
            float pz = segLen > 1e-4f ? (dx / segLen) * hw : 0f;

            drawTexturedQuad(vc, mat, sx, sy - hh, sz, sx, sy + hh, sz, ex, ey + hh, ez, ex, ey - hh, ez,
                    0f, 0f, 1f, 1f, r, g, b, lineAlpha, 0xF000F0);
            drawTexturedQuad(vc, mat, sx - px, sy, sz - pz, sx + px, sy, sz + pz, ex + px, ey, ez + pz, ex - px, ey, ez - pz,
                    0f, 0f, 1f, 1f, r, g, b, lineAlpha, 0xF000F0);
        }
    }

    private static void drawShapeRibbonSegment(
            VertexConsumer vc,
            Matrix4f mat,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float thick,
            float r, float g, float b, float alpha
    ) {
        float dx = x1 - x0;
        float dz = z1 - z0;
        float segLen = (float) Math.sqrt(dx * dx + dz * dz);
        float px = segLen > 1e-4f ? (-dz / segLen) * thick : thick;
        float pz = segLen > 1e-4f ? (dx / segLen) * thick : 0f;

        drawTexturedQuad(vc, mat, x0, y0 - thick, z0, x0, y0 + thick, z0, x1, y1 + thick, z1, x1, y1 - thick, z1,
                0f, 0f, 1f, 1f, r, g, b, alpha, 0xF000F0);
        drawTexturedQuad(vc, mat, x1, y1 - thick, z1, x1, y1 + thick, z1, x0, y0 + thick, z0, x0, y0 - thick, z0,
                0f, 0f, 1f, 1f, r, g, b, alpha, 0xF000F0);
        drawTexturedQuad(vc, mat, x0 - px, y0, z0 - pz, x0 + px, y0, z0 + pz, x1 + px, y1, z1 + pz, x1 - px, y1, z1 - pz,
                0f, 0f, 1f, 1f, r, g, b, alpha, 0xF000F0);
        drawTexturedQuad(vc, mat, x1 - px, y1, z1 - pz, x1 + px, y1, z1 + pz, x0 + px, y0, z0 + pz, x0 - px, y0, z0 - pz,
                0f, 0f, 1f, 1f, r, g, b, alpha, 0xF000F0);
    }

    private static double[] toDoubleTriple(@Nullable Object raw, double def) {
        double[] out = new double[]{def, def, def};
        if (raw instanceof List<?> list) {
            for (int i = 0; i < Math.min(3, list.size()); i++) {
                if (list.get(i) instanceof Number n) {
                    out[i] = n.doubleValue();
                }
            }
        } else if (raw instanceof double[] arr) {
            System.arraycopy(arr, 0, out, 0, Math.min(3, arr.length));
        }
        return out;
    }

    private static void renderOverlayPass(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            @Nullable HumanoidModel<?> model,
            @Nullable ResourceLocation baseTex,
            @Nullable ResourceLocation lightsTex,
            float alpha,
            boolean emissiveBase
    ) {
        if (model == null) {
            return;
        }
        poseStack.pushPose();
        poseStack.scale(1.004f, 1.004f, 1.004f);
        if (baseTex != null) {
            int light = emissiveBase ? 0xF000F0 : packedLight;
            VertexConsumer vc = emissiveBase
                    ? AdditiveVertexConsumer.of(buffers, baseTex)
                    : buffers.getBuffer(RenderType.entityTranslucent(baseTex));
            model.renderToBuffer(poseStack, vc, light, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, alpha);
        }
        if (lightsTex != null) {
            if (lightsTex.getPath().contains("mysterio_mask")) {
                // Keep Mysterio's fishbowl mask translucent (never additive white blowout) during open/close animation
                VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(lightsTex));
                model.renderToBuffer(poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, alpha * 0.85f);
            } else {
                VertexConsumer vc = AdditiveVertexConsumer.of(buffers, lightsTex);
                model.renderToBuffer(poseStack, vc, 0xF000F0, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, alpha);
            }
        }
        poseStack.popPose();
    }

    private static void renderArmOverlayPass(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            @Nullable HumanoidModel<?> model,
            @Nullable ResourceLocation baseTex,
            @Nullable ResourceLocation lightsTex,
            RenderScriptObjects.EffectDrawCall call,
            float alpha
    ) {
        if (model == null || (baseTex == null && lightsTex == null)) {
            return;
        }
        String sideUpper = call.side() != null ? call.side().toUpperCase(Locale.ROOT) : "BOTH";
        boolean renderRight = "BOTH".equals(sideUpper) || "RIGHT".equals(sideUpper);
        boolean renderLeft = "BOTH".equals(sideUpper) || "LEFT".equals(sideUpper);

        poseStack.pushPose();
        poseStack.scale(1.006f, 1.006f, 1.006f);
        if (baseTex != null) {
            VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(baseTex));
            renderSelectedArmParts(poseStack, vc, packedLight, model, renderRight, renderLeft, alpha);
        }
        if (lightsTex != null) {
            VertexConsumer lvc = AdditiveVertexConsumer.of(buffers, lightsTex);
            renderSelectedArmParts(poseStack, lvc, 0xF000F0, model, renderRight, renderLeft, alpha);
        }
        poseStack.popPose();
    }

    private static void renderSelectedArmParts(
            PoseStack poseStack,
            VertexConsumer vc,
            int light,
            HumanoidModel<?> model,
            boolean renderRight,
            boolean renderLeft,
            float alpha
    ) {
        if (renderRight) {
            model.rightArm.render(poseStack, vc, light, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, alpha);
            if (model instanceof PlayerModel<?> pm && pm.rightSleeve.visible) {
                pm.rightSleeve.render(poseStack, vc, light, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, alpha);
            }
        }
        if (renderLeft) {
            model.leftArm.render(poseStack, vc, light, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, alpha);
            if (model instanceof PlayerModel<?> pm && pm.leftSleeve.visible) {
                pm.leftSleeve.render(poseStack, vc, light, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, alpha);
            }
        }
    }

    private static void renderMetalHeatPass(
            PoseStack poseStack,
            MultiBufferSource buffers,
            @Nullable HumanoidModel<?> model,
            @Nullable ResourceLocation tex,
            float alpha
    ) {
        if (model == null || alpha <= 0.005f) {
            return;
        }
        ResourceLocation targetTex = tex != null ? tex : WHITE_TEX;
        float r = 1.0f;
        float g = 0.25f + 0.45f * alpha;
        float b = 0.04f;
        poseStack.pushPose();
        poseStack.scale(1.006f, 1.006f, 1.006f);
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(targetTex));
        model.renderToBuffer(poseStack, vc, 0xF000F0, OverlayTexture.NO_OVERLAY, r, g, b, alpha);
        poseStack.popPose();
    }

    private static void renderVibrationPass(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            @Nullable HumanoidModel<?> model,
            @Nullable ResourceLocation baseTex,
            @Nullable ResourceLocation lightsTex,
            float alpha,
            float timeTicks
    ) {
        if (model == null || (baseTex == null && lightsTex == null)) {
            return;
        }
        final int count = 5;
        final float step = 0.2f;
        final float amp = 0.075f;
        final float freq = 18.0f;
        final float ghostAlpha = Math.max(0.05f, (1.0f / count) * alpha);

        for (int i = 0; i < count; i++) {
            double t = (timeTicks - i * step) * freq;
            double dx = Math.sin(t) * amp;
            double dz = -Math.cos(t * 2.0) * amp * 0.5;
            poseStack.pushPose();
            poseStack.translate(dx, 0.0, dz);
            if (baseTex != null) {
                VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(baseTex));
                model.renderToBuffer(poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, ghostAlpha);
            }
            if (lightsTex != null) {
                VertexConsumer lvc = AdditiveVertexConsumer.of(buffers, lightsTex);
                model.renderToBuffer(poseStack, lvc, 0xF000F0, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, ghostAlpha);
            }
            poseStack.popPose();
        }
    }

    private static String mirrorAnchor(String anchor) {
        return switch (anchor) {
            case "rightArm" -> "leftArm";
            case "leftArm" -> "rightArm";
            case "rightLeg" -> "leftLeg";
            case "leftLeg" -> "rightLeg";
            default -> anchor;
        };
    }

    @Nullable
    public static ModelPart resolveAnchorPart(@Nullable HumanoidModel<?> model, String anchor) {
        if (model == null) return null;
        return switch (anchor) {
            case "head" -> model.head;
            case "body" -> model.body;
            case "rightArm" -> model.rightArm;
            case "leftArm" -> model.leftArm;
            case "rightLeg" -> model.rightLeg;
            case "leftLeg" -> model.leftLeg;
            default -> model.body;
        };
    }

    private static void drawTexturedQuad(
            VertexConsumer vc,
            Matrix4f mat,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            float u0, float v0, float u1, float v1,
            float r, float g, float b, float a,
            int light
    ) {
        vc.vertex(mat, x0, y0, z0).color(r, g, b, a).uv(u0, v0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(0f, 0f, 1f).endVertex();
        vc.vertex(mat, x1, y1, z1).color(r, g, b, a).uv(u0, v1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(0f, 0f, 1f).endVertex();
        vc.vertex(mat, x2, y2, z2).color(r, g, b, a).uv(u1, v1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(0f, 0f, 1f).endVertex();
        vc.vertex(mat, x3, y3, z3).color(r, g, b, a).uv(u1, v0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(0f, 0f, 1f).endVertex();
    }
}
