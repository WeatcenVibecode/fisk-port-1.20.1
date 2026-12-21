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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Renders articulated suit tentacles (Doctor Octopus) matching 1.7.10 {@code EffectTentacles}:
 * <ul>
 *   <li>Exact quadratic Bezier curve with {@code control = base + dir * max(1.5, log(dist * 2.5))}.</li>
 *   <li>Iconic symmetrical X-arch idle pose wrapping around the player's back and forward to the sides.</li>
 *   <li>Dynamic block-surface anchoring while walking/climbing (spider-stride across terrain, walls, trees).</li>
 *   <li>Discrete segment stamping (no stretched/distorted rings).</li>
 *   <li>Active jab, grab, and charged strike lunges in both 3rd-person and 1st-person.</li>
 * </ul>
 */
public final class TentacleEffectRenderer {
    private static final double[][] IDLE_OFFSETS_BLOCKS = {
            { 0.70,  0.00, 0.40},  // 0: upper right (front)
            {-0.70,  0.00, 0.40},  // 1: upper left (front)
            { 0.65, -0.90, 0.30},  // 2: lower right (back)
            {-0.65, -0.90, 0.30}   // 3: lower left (back)
    };

    private static final class AnchorState {
        @Nullable Vec3 worldPos;
        @Nullable Vec3 worldNormal;
        float blend = 0.0f;
        int cooldown = 0;
        long lastTick = -1;
    }

    private static final Map<Integer, AnchorState[]> ANCHOR_STATES = new ConcurrentHashMap<>();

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
            if (entity != null) {
                ANCHOR_STATES.remove(entity.getId());
            }
            return;
        }
        float smooth = deploy * deploy * (3.0f - 2.0f * deploy);
        int maxSegments = Math.max(1, prop.segments);
        double segLen = prop.segmentLength > 0.0 ? prop.segmentLength : 1.8;
        float grab = data.getFloat("fiskheroes:tentacle_grab_timer");
        float strikeCharge = data.getFloat("fiskheroes:tentacle_strike_charge");
        float strikeLunge = data.getFloat("fiskheroes:tentacle_strike_timer");
        float jab = data.getFloat("fiskheroes:tentacle_jab_timer");
        int jabIndex = Math.floorMod(data.getInt("fiskheroes:tentacle_jab_index"), Math.max(1, prop.tentacles.size()));
        int grabIndex = Math.floorMod(data.getInt("fiskheroes:tentacle_grab_index"), Math.max(1, prop.tentacles.size()));
        int strikeIndex = Math.floorMod(data.getInt("fiskheroes:tentacle_strike_index"), Math.max(1, prop.tentacles.size()));

        Vec3 aimTarget = null;
        Vec3 grabTarget = null;
        float bodyYaw = 0.0f;
        boolean lifting = false; // original TENTACLE_LIFT: anchoring only in that mode
        Vec3 feet = Vec3.ZERO;
        if (entity != null) {
            bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
            feet = entity.getPosition(partialTick);
            double dx = entity.getX() - entity.xo;
            double dz = entity.getZ() - entity.zo;
            lifting = data.getBoolean("fiskheroes:tentacle_lift");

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

        ModelPart anchorPart = EffectRenderUtil.resolveAnchorPart(model, prop.anchor.bone);
        AnchorState[] states = entity != null
                ? ANCHOR_STATES.computeIfAbsent(entity.getId(), k -> {
                    AnchorState[] arr = new AnchorState[Math.max(4, prop.tentacles.size())];
                    for (int idx = 0; idx < arr.length; idx++) arr[idx] = new AnchorState();
                    return arr;
                })
                : null;

        for (int i = 0; i < prop.tentacles.size(); i++) {
            Map<String, Object> cfg = prop.tentacles.get(i);
            double[] off = EffectRenderUtil.toDoubleTriple(cfg.get("offset"), 0.0);
            double[] dir = EffectRenderUtil.toDoubleTriple(cfg.get("direction"), 0.0);

            // Convert script coordinates (Y up, +Z forward) into model pixels (Y down, -Z forward).
            Vec3 base = TentacleGeometry.scriptToModel(off[0], off[1], off[2]);
            Vec3 direction = TentacleGeometry.scriptToModel(dir[0], dir[1], dir[2]);

            // Default iconic X-arch idle tip (matches doctor_octopus.js + mechanical_smart_arms.json + docock_idle_front.png)
            double[] idleBlk = IDLE_OFFSETS_BLOCKS[i % IDLE_OFFSETS_BLOCKS.length];
            double swayX = Math.sin(timeTicks * 0.07 + i * 1.7) * 1.0;
            double swayY = Math.cos(timeTicks * 0.055 + i * 2.3) * 0.85;
            double swayZ = Math.sin(timeTicks * 0.045 + i * 0.9) * 0.9;
            Vec3 restTip = new Vec3(
                    idleBlk[0] * 16.0 + swayX,
                    -idleBlk[1] * 16.0 + swayY,
                    -idleBlk[2] * 16.0 + swayZ
            );

            // Gently track player pitch on the upper pair so tentacles feel alive with player view
            if (entity != null && i < 2) {
                float pitchRad = (float) Math.toRadians(Mth.clamp(Mth.lerp(partialTick, entity.xRotO, entity.getXRot()), -50f, 50f));
                restTip = restTip.add(0.0, Math.sin(pitchRad) * 6.0, 0.0);
            }

            Vec3 tip = restTip;
            Vec3 anchorNormalModel = null;
            float anchorBlend = 0.0f;
            float reach = 0.0f;
            Vec3 attackTarget = null;
            float grabAmount = 0.0f;
            float strikeAmount = 0.0f;

            if (i == grabIndex && grabTarget != null && grab > 0.01f) {
                reach = grab;
                attackTarget = grabTarget;
                grabAmount = grab;
            }
            if (i == strikeIndex && strikeLunge > 0.01f && aimTarget != null) {
                reach = Math.max(reach, (float) Math.sin(Math.PI * Math.min(1.0, (1.0 - strikeLunge) * 1.4 + 0.15)));
                attackTarget = aimTarget;
                strikeAmount = strikeLunge;
            } else if (i == strikeIndex && strikeCharge > 0.01f) {
                reach = Math.max(reach, strikeCharge);
                attackTarget = base.add((i % 2 == 0 ? 18.0 : -18.0), -20.0, 4.0);
                strikeAmount = strikeCharge;
            }
            if (i == jabIndex && jab > 0.01f && aimTarget != null && attackTarget == null) {
                reach = (float) Math.sin(Math.PI * (1.0 - jab));
                attackTarget = aimTarget;
            }

            if (attackTarget != null && reach > 0.01f) {
                tip = restTip.add(attackTarget.subtract(restTip).scale(reach));
            } else if (entity != null && states != null && i < states.length) {
                // Dynamic walking/climbing block anchoring (matches 1.7.10 EntityTentacle.findAnchorPoint)
                AnchorState st = states[i];
                updateBlockAnchor(entity, st, i, bodyYaw, lifting && deploy > 0.85f);
                anchorBlend = st.blend;
                if (st.worldPos != null && st.blend > 0.01f) {
                    Vec3 anchoredModel = TentacleGeometry.worldToModel(st.worldPos.subtract(feet), bodyYaw);
                    tip = restTip.add(anchoredModel.subtract(restTip).scale(st.blend));
                    if (st.worldNormal != null) {
                        anchorNormalModel = TentacleGeometry.worldToModel(st.worldNormal, bodyYaw)
                                .subtract(TentacleGeometry.worldToModel(Vec3.ZERO, bodyYaw)).normalize();
                    }
                }
            }

            // Compute exact 1.7.10 Bezier control point
            Vec3 control = TentacleGeometry.computeControlPoint(base, direction, tip);
            if (smooth < 1.0f) {
                tip = TentacleGeometry.bezier(base, control, tip, smooth);
                control = base.add(control.subtract(base).scale(Math.min(1.0, smooth * 1.25)));
            }

            List<Vec3> curvePts = TentacleGeometry.sampleBezier(base, control, tip, maxSegments);
            if (curvePts.size() < 2) {
                continue;
            }

            poseStack.pushPose();
            if (anchorPart != null) {
                anchorPart.translateAndRotate(poseStack);
            }
            RenderEntityProxy tentacleProxy = entityProxy.withTentacle(i, grabAmount, strikeAmount);
            // Exact 1.7.10 discrete segment stamping along each Bezier chord (zero squashing/stretching!)
            stampTentacleSegments(poseStack, buffers, packedLight, heroRenderer, tentacleProxy, prop.segmentModel, curvePts, segLen);

            // Claw head faces from control -> tip (blending toward block normal when anchored)
            Vec3 headPos = curvePts.get(curvePts.size() - 1);
            Vec3 headDir = tip.subtract(control);
            if (anchorNormalModel != null && anchorBlend > 0.01f) {
                Vec3 intoBlock = anchorNormalModel.scale(-1.0);
                headDir = headDir.normalize().scale(1.0 - anchorBlend * 0.75).add(intoBlock.scale(anchorBlend * 0.75));
            }
            if (headDir.lengthSqr() < 1.0e-6) {
                headDir = headPos.subtract(curvePts.get(curvePts.size() - 2));
            }
            drawTentacleModel(poseStack, buffers, packedLight, heroRenderer, tentacleProxy, prop.headModel, headPos, headDir);
            poseStack.popPose();
        }
    }

    /** Renders active tentacle jab/grab/strike lunges directly in first-person camera space. */
    public static void renderFirstPersonTentacles(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            HeroRenderer heroRenderer,
            RenderEntityProxy entityProxy,
            IHeroData data,
            @Nullable LivingEntity entity,
            float partialTick,
            float timeTicks
    ) {
        RenderScriptObjects.RenderProperty prop = heroRenderer.findProperty("fiskheroes:tentacles");
        if (prop == null || prop.tentacles.isEmpty() || !prop.isConditionMet(entityProxy)) {
            return;
        }
        float deploy = data.getFloat("fiskheroes:tentacles_timer");
        if (deploy <= 0.1f) {
            return;
        }
        float jab = data.getFloat("fiskheroes:tentacle_jab_timer");
        float strikeCharge = data.getFloat("fiskheroes:tentacle_strike_charge");
        float strikeLunge = data.getFloat("fiskheroes:tentacle_strike_timer");
        float grab = data.getFloat("fiskheroes:tentacle_grab_timer");
        if (jab <= 0.01f && strikeLunge <= 0.01f && strikeCharge <= 0.01f && grab <= 0.01f) {
            return;
        }

        double segLen = prop.segmentLength > 0.0 ? prop.segmentLength : 1.8;
        int jabIndex = Math.floorMod(data.getInt("fiskheroes:tentacle_jab_index"), Math.max(1, prop.tentacles.size()));
        int maxSegments = Math.max(6, Math.min(12, prop.segments));

        if (jab > 0.01f) {
            float reach = (float) Math.sin(Math.PI * (1.0 - jab));
            double side = (jabIndex % 2 == 0) ? 1.0 : -1.0;
            renderFpTentacleLunge(poseStack, buffers, packedLight, heroRenderer,
                    entityProxy.withTentacle(jabIndex, 0.0f, 0.0f), prop, side, reach, maxSegments, segLen);
        }
        if (strikeLunge > 0.01f || strikeCharge > 0.01f) {
            float reach = strikeLunge > 0.01f
                    ? (float) Math.sin(Math.PI * Math.min(1.0, (1.0 - strikeLunge) * 1.4 + 0.15))
                    : strikeCharge * 0.45f;
            float strikeAnim = Math.max(strikeLunge, strikeCharge);
            int strikeIndex = Math.floorMod(data.getInt("fiskheroes:tentacle_strike_index"), Math.max(1, prop.tentacles.size()));
            renderFpTentacleLunge(poseStack, buffers, packedLight, heroRenderer,
                    entityProxy.withTentacle(strikeIndex, 0.0f, strikeAnim), prop, strikeIndex % 2 == 0 ? 1.0 : -1.0, reach, maxSegments, segLen);
        }
        if (grab > 0.01f && data.getRaw("fiskheroes:tentacle_grab_id") != null && data.getInt("fiskheroes:tentacle_grab_id") > -1) {
            renderFpTentacleLunge(poseStack, buffers, packedLight, heroRenderer,
                    entityProxy.withTentacle(Math.floorMod(data.getInt("fiskheroes:tentacle_grab_index"), Math.max(1, prop.tentacles.size())), grab, 0.0f), prop, -1.0, grab * 0.85f, maxSegments, segLen);
        }
    }

    private static void renderFpTentacleLunge(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            HeroRenderer heroRenderer,
            RenderEntityProxy tentacleProxy,
            RenderScriptObjects.RenderProperty prop,
            double side,
            float reach,
            int maxSegments,
            double segLen
    ) {
        // View space in RenderHandEvent: +X right, +Y up, -Z forward (convert to model pixels: Y down)
        Vec3 base = new Vec3(side * 12.0, 9.0, 2.0);
        Vec3 tip = new Vec3(side * (9.5 - 8.0 * reach), 5.5 - 5.5 * reach, -8.0 - 28.0 * reach);
        Vec3 control = new Vec3(side * 16.0, 1.0, -4.0 - 8.0 * reach);
        List<Vec3> curvePts = TentacleGeometry.sampleBezier(base, control, tip, maxSegments);
        if (curvePts.size() < 2) return;

        poseStack.pushPose();
        // Flip Y so model pixels (Y down) align with view space (Y up)
        poseStack.scale(1.0f, -1.0f, 1.0f);
        stampTentacleSegments(poseStack, buffers, packedLight, heroRenderer, tentacleProxy, prop.segmentModel, curvePts, segLen);
        Vec3 headPos = curvePts.get(curvePts.size() - 1);
        Vec3 headDir = headPos.subtract(curvePts.get(curvePts.size() - 2));
        drawTentacleModel(poseStack, buffers, packedLight, heroRenderer, tentacleProxy, prop.headModel, headPos, headDir);
        poseStack.popPose();
    }

    private static void updateBlockAnchor(LivingEntity entity, AnchorState st, int index, float bodyYawDeg, boolean shouldAnchor) {
        if (st.lastTick != entity.tickCount) {
            st.lastTick = entity.tickCount;
            if (st.cooldown > 0) st.cooldown--;

            if (!shouldAnchor) {
                st.blend = Math.max(0.0f, st.blend - 0.14f);
                if (st.blend <= 0.01f) {
                    st.worldPos = null;
                    st.worldNormal = null;
                }
                return;
            }

            Level level = entity.level();
            Vec3 playerPos = entity.position();
            // Validate existing anchor (tolerance = 7 blocks, matching mechanical_smart_arms.json)
            if (st.worldPos != null) {
                double distSq = st.worldPos.distanceToSqr(playerPos);
                BlockPos bp = BlockPos.containing(st.worldPos.subtract(st.worldNormal != null ? st.worldNormal.scale(0.1) : Vec3.ZERO));
                if (distSq > 42.0 || level.isEmptyBlock(bp)) {
                    st.worldPos = null;
                    st.worldNormal = null;
                    st.cooldown = 3;
                }
            }

            if (st.worldPos == null && st.cooldown == 0) {
                Vec3 found = findNearbyAnchor(entity, index, bodyYawDeg, st);
                if (found == null) {
                    st.cooldown = 4;
                }
            }

            float target = st.worldPos != null ? 1.0f : 0.0f;
            st.blend += (target - st.blend) * 0.25f;
        }
    }

    @Nullable
    private static Vec3 findNearbyAnchor(LivingEntity entity, int index, float bodyYawDeg, AnchorState outState) {
        Level level = entity.level();
        // Match mechanical_smart_arms.json anchorPointZones:
        //   0: TOP, RIGHT, FRONT | 1: TOP, LEFT, FRONT | 2: BOTTOM, RIGHT, BACK | 3: BOTTOM, LEFT, BACK
        double sideSign = (index % 2 == 0) ? -1.0 : 1.0; // local right (-X) vs left (+X)
        boolean front = index < 2;
        double yawRad = Math.toRadians(bodyYawDeg);
        Vec3 forward = new Vec3(-Math.sin(yawRad), 0.0, Math.cos(yawRad));
        Vec3 right = new Vec3(Math.cos(yawRad), 0.0, Math.sin(yawRad));
        Vec3 vel = entity.getDeltaMovement();
        Vec3 bias = forward.scale(front ? 2.4 : -1.2).add(right.scale(sideSign * 2.2)).add(vel.x * 6.0, 0.0, vel.z * 6.0);

        Vec3 searchCenter = entity.position().add(bias);
        int cx = Mth.floor(searchCenter.x);
        int cy = Mth.floor(searchCenter.y);
        int cz = Mth.floor(searchCenter.z);

        double bestScore = Double.MAX_VALUE;
        Vec3 bestPos = null;
        Vec3 bestNormal = null;
        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();

        int yMin = front ? -1 : -2;
        int yMax = front ? 3 : 1;
        for (int dy = yMin; dy <= yMax; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    mpos.set(cx + dx, cy + dy, cz + dz);
                    BlockState state = level.getBlockState(mpos);
                    if (!state.isSolidRender(level, mpos)) continue;

                    // Pick the face facing the player
                    Vec3 blockCenter = new Vec3(mpos.getX() + 0.5, mpos.getY() + 0.5, mpos.getZ() + 0.5);
                    double distToPlayer = blockCenter.distanceTo(entity.position());
                    if (distToPlayer < 1.2 || distToPlayer > 5.0) continue;

                    Vec3 toPlayer = entity.position().add(0, 1.0, 0).subtract(blockCenter);
                    Direction face = Direction.getNearest(toPlayer.x, toPlayer.y, toPlayer.z);
                    BlockPos adj = mpos.relative(face);
                    if (level.getBlockState(adj).isSolidRender(level, adj)) continue;

                    double score = blockCenter.distanceToSqr(searchCenter);
                    if (score < bestScore) {
                        bestScore = score;
                        bestNormal = Vec3.atLowerCornerOf(face.getNormal());
                        bestPos = blockCenter.add(bestNormal.scale(0.52));
                    }
                }
            }
        }

        if (bestPos != null) {
            outState.worldPos = bestPos;
            outState.worldNormal = bestNormal;
        }
        return bestPos;
    }

    /** Exact 1.7.10 {@code EffectTentacles.renderTentacle}: stamps discrete segments with uniform spacing. */
    private static void stampTentacleSegments(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            HeroRenderer heroRenderer,
            RenderEntityProxy proxy,
            @Nullable RenderScriptObjects.ModelResource segmentModel,
            List<Vec3> curvePts,
            double segLenPx
    ) {
        if (segmentModel == null || segmentModel.definition == null) {
            return;
        }
        for (int k = 1; k < curvePts.size(); k++) {
            Vec3 p0 = curvePts.get(k - 1);
            Vec3 p1 = curvePts.get(k);
            Vec3 chord = p1.subtract(p0);
            double chordLen = chord.length();
            if (chordLen < 1.0e-5) continue;
            Vec3 dir = chord.scale(1.0 / chordLen);

            double traveled = 0.0;
            drawTentacleModel(poseStack, buffers, packedLight, heroRenderer, proxy, segmentModel, p0, dir);
            while ((traveled += segLenPx) <= chordLen) {
                double step = Math.min(traveled, chordLen - segLenPx * 0.15);
                if (step > 0.05) {
                    drawTentacleModel(poseStack, buffers, packedLight, heroRenderer, proxy, segmentModel,
                            p0.add(dir.scale(step)), dir);
                }
            }
        }
    }

    private static void drawTentacleModel(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            HeroRenderer heroRenderer,
            RenderEntityProxy proxy,
            @Nullable RenderScriptObjects.ModelResource res,
            Vec3 pivotPx,
            Vec3 direction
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
        poseStack.translate(pivotPx.x / 16.0, pivotPx.y / 16.0, pivotPx.z / 16.0);
        Vec3 d = direction.normalize();
        // Tabula parts extend along model -Y; orient -Y onto the tangent direction.
        poseStack.mulPose(new Quaternionf().rotationTo(0.0f, -1.0f, 0.0f, (float) d.x, (float) d.y, (float) d.z));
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
