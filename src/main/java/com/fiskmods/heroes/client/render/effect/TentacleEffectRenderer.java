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
                TentacleSimulation.forget(entity.getId());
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

        float bodyYaw = 0.0f;
        boolean lifting = false; // original TENTACLE_LIFT: anchoring only in that mode
        Vec3 feet = Vec3.ZERO;
        if (entity != null) {
            bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
            feet = entity.getPosition(partialTick);
            lifting = data.getBoolean("fiskheroes:tentacle_lift");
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

            double[] idleBlk = IDLE_OFFSETS_BLOCKS[i % IDLE_OFFSETS_BLOCKS.length];
            Vec3 tip = new Vec3(idleBlk[0] * 16.0, -idleBlk[1] * 16.0, -idleBlk[2] * 16.0); // used without an entity
            Vec3 anchorNormalModel = null;
            float anchorBlend = 0.0f;
            float grabAmount = i == grabIndex ? grab : 0.0f;
            float strikeAmount = i == strikeIndex ? Math.max(strikeLunge, strikeCharge) : 0.0f;

            if (entity != null && states != null && i < states.length) {
                // Block anchoring (original EntityTentacle.findAnchorPoint), only in lift mode
                AnchorState st = states[i];
                updateBlockAnchor(entity, st, i, bodyYaw, lifting && deploy > 0.85f);
                anchorBlend = st.blend;
                if (st.worldPos != null && st.blend > 0.01f && st.worldNormal != null) {
                    anchorNormalModel = TentacleGeometry.worldToModel(st.worldNormal, bodyYaw)
                            .subtract(TentacleGeometry.worldToModel(Vec3.ZERO, bodyYaw)).normalize();
                }
                tip = TentacleGeometry.worldToModel(
                        TentacleSimulation.tip(entity, data, i, partialTick, anchors(states, lifting)).subtract(feet), bodyYaw);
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
        if (entity == null) {
            return;
        }
        // The original renders the tentacle entities in the world, so their claws stay visible at the screen edges
        float grab = data.getFloat("fiskheroes:tentacle_grab_timer");
        float strikeCharge = data.getFloat("fiskheroes:tentacle_strike_charge");
        float strikeLunge = data.getFloat("fiskheroes:tentacle_strike_timer");
        int grabIndex = Math.floorMod(data.getInt("fiskheroes:tentacle_grab_index"), prop.tentacles.size());
        int strikeIndex = Math.floorMod(data.getInt("fiskheroes:tentacle_strike_index"), prop.tentacles.size());
        double segLen = prop.segmentLength > 0.0 ? prop.segmentLength : 1.8;
        float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        Vec3 feet = entity.getPosition(partialTick);
        net.minecraft.client.Camera camera = net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera();
        boolean lifting = data.getBoolean("fiskheroes:tentacle_lift");
        AnchorState[] states = ANCHOR_STATES.get(entity.getId());

        for (int i = 0; i < prop.tentacles.size(); i++) {
            Map<String, Object> cfg = prop.tentacles.get(i);
            double[] off = EffectRenderUtil.toDoubleTriple(cfg.get("offset"), 0.0);
            double[] dir = EffectRenderUtil.toDoubleTriple(cfg.get("direction"), 0.0);
            Vec3 base = TentacleGeometry.scriptToModel(off[0], off[1], off[2]);
            Vec3 direction = TentacleGeometry.scriptToModel(dir[0], dir[1], dir[2]);
            Vec3 tip = TentacleGeometry.worldToModel(
                    TentacleSimulation.tip(entity, data, i, partialTick, states == null ? null : anchors(states, lifting)).subtract(feet), bodyYaw);
            Vec3 control = TentacleGeometry.computeControlPoint(base, direction, tip);
            List<Vec3> curvePts = TentacleGeometry.sampleBezier(base, control, tip, Math.max(1, prop.segments));
            if (curvePts.size() < 2) continue;

            List<Vec3> view = new java.util.ArrayList<>(curvePts.size());
            for (Vec3 p : curvePts) {
                view.add(modelToView(p, bodyYaw, feet, camera));
            }
            RenderEntityProxy tentacleProxy = entityProxy.withTentacle(i, i == grabIndex ? grab : 0.0f,
                    i == strikeIndex ? Math.max(strikeLunge, strikeCharge) : 0.0f);
            poseStack.pushPose();
            poseStack.scale(1.0f, -1.0f, 1.0f); // the points are in model convention (Y down)
            stampTentacleSegments(poseStack, buffers, packedLight, heroRenderer, tentacleProxy, prop.segmentModel, view, segLen);
            Vec3 head = view.get(view.size() - 1);
            drawTentacleModel(poseStack, buffers, packedLight, heroRenderer, tentacleProxy, prop.headModel, head,
                    head.subtract(modelToView(control, bodyYaw, feet, camera)));
            poseStack.popPose();
        }
    }

    /** Entity model pixels to camera space pixels (Y down, -Z forward). */
    private static Vec3 modelToView(Vec3 model, float bodyYawDeg, Vec3 feet, net.minecraft.client.Camera camera) {
        double theta = Math.toRadians(180.0 - bodyYawDeg);
        double cos = Math.cos(theta);
        double sin = Math.sin(theta);
        double lx = -model.x / 16.0;
        double lz = model.z / 16.0;
        Vec3 d = new Vec3(feet.x + lx * cos + lz * sin, feet.y + (24.0 - model.y) / 16.0, feet.z - lx * sin + lz * cos)
                .subtract(camera.getPosition());
        org.joml.Vector3f forward = camera.getLookVector();
        org.joml.Vector3f up = camera.getUpVector();
        org.joml.Vector3f left = camera.getLeftVector();
        double x = -(d.x * left.x() + d.y * left.y() + d.z * left.z());
        double y = d.x * up.x() + d.y * up.y() + d.z * up.z();
        double z = -(d.x * forward.x() + d.y * forward.y() + d.z * forward.z());
        return new Vec3(x * 16.0, -y * 16.0, z * 16.0);
    }

    @Nullable
    private static Vec3[] anchors(AnchorState[] states, boolean lifting) {
        if (!lifting) return null;
        Vec3[] out = new Vec3[states.length];
        for (int i = 0; i < states.length; i++) {
            out[i] = states[i].worldPos;
        }
        return out;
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
