package com.fiskmods.heroes.client.render.effect;

import com.fiskmods.heroes.client.render.FiskRenderTypes;
import com.fiskmods.heroes.client.model.TabulaModel;
import com.fiskmods.heroes.client.pack.HeroRenderer;
import com.fiskmods.heroes.client.pack.HeroRendererRegistry;
import com.fiskmods.heroes.client.pack.RenderEntityProxy;
import com.fiskmods.heroes.client.pack.RenderScriptObjects;
import com.fiskmods.heroes.client.render.ClientRenderEntityBridge;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.entity.TentacleEntity;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.modifier.combat.TentaclesModifier;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Port of the original {@code EffectTentacles}: each arm is a quadratic Bezier curve from the wearer's back to its claw
 * entity, bent towards the arm's own direction, with segment models stacked along it and the claw model at the end. It is
 * drawn in the world, in third and first person alike.
 */
public final class TentacleEffectRenderer {
    /** Height of the neck of a standing player model above the feet, in blocks. */
    private static final double NECK_HEIGHT = 1.41;
    /** Scale the vanilla player renderer draws its model at. */
    private static final float PLAYER_MODEL_SCALE = 0.9375f;

    /** Pose of the body part the arms grow out of, taken while the wearer was drawn. */
    private record BodyPose(Vector3f pivot, Quaternionf rotation) {
    }

    private static final Map<LivingEntity, BodyPose> BODY_POSES = new WeakHashMap<>();

    private TentacleEffectRenderer() {
    }

    public static void captureBody(LivingEntity entity, ModelPart part) {
        BODY_POSES.put(entity, new BodyPose(new Vector3f(part.x, part.y, part.z),
                new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot)));
    }

    public static void renderAll(PoseStack poseStack, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        Vec3 camera = mc.gameRenderer.getMainCamera().getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        boolean drawn = false;
        for (Entity candidate : mc.level.entitiesForRendering()) {
            if (!(candidate instanceof LivingEntity entity)) {
                continue;
            }
            IHeroData data = HeroDataProvider.get(entity).orElse(null);
            if (data == null || !TentaclesModifier.isDeployed(data)) {
                continue;
            }
            Hero hero = HeroHelper.getHero(entity);
            HeroRenderer renderer = hero == null ? null : HeroRendererRegistry.get(hero.getId());
            RenderScriptObjects.RenderProperty prop = renderer == null ? null : renderer.findProperty("fiskheroes:tentacles");
            if (prop == null) {
                continue;
            }
            RenderEntityProxy proxy = ClientRenderEntityBridge.createRenderProxy(entity, data, partialTick);
            if (!prop.isConditionMet(proxy)) {
                continue;
            }
            poseStack.pushPose();
            poseStack.translate(-camera.x, -camera.y, -camera.z);
            render(poseStack, buffers, renderer, prop, proxy, data, entity, partialTick);
            poseStack.popPose();
            drawn = true;
        }
        if (drawn) {
            buffers.endBatch();
        }
    }

    private static void render(PoseStack poseStack, MultiBufferSource buffers, HeroRenderer renderer,
            RenderScriptObjects.RenderProperty prop, RenderEntityProxy proxy, IHeroData data, LivingEntity entity,
            float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        boolean self = entity == mc.player;
        boolean firstPerson = self && mc.options.getCameraType().isFirstPerson() && mc.getCameraEntity() == entity;
        int light = mc.getEntityRenderDispatcher().getPackedLightCoords(entity, partialTick);
        float size = data.getFloat("fiskheroes:scale");
        float scale = (firstPerson || !(size > 0.0f) ? 1.0f : size) / 16.0f;
        float yaw = firstPerson ? Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot())
                : Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        float turn = -yaw * Mth.DEG_TO_RAD;
        float extend = Mth.lerp(partialTick, data.getFloat(TentaclesModifier.KEY_PREV_EXTEND_TIMER),
                data.getFloat(TentaclesModifier.KEY_EXTEND_TIMER));
        float timer = (Mth.sin((extend * 2.0f - 1.0f) * Mth.HALF_PI) + 1.0f) / 2.0f;

        for (int id : TentaclesModifier.ids(data)) {
            if (!(entity.level().getEntity(id) instanceof TentacleEntity tentacle) || tentacle.distanceToSqr(entity) >= 65536.0
                    || tentacle.getIndex() >= prop.tentacles.size()) {
                continue;
            }
            Map<String, Object> config = prop.tentacles.get(tentacle.getIndex());
            double[] off = EffectRenderUtil.toDoubleTriple(
                    firstPerson && config.containsKey("firstPerson") ? config.get("firstPerson") : config.get("offset"), 0.0);
            double[] dir = EffectRenderUtil.toDoubleTriple(config.get("direction"), 0.0);
            RenderEntityProxy claw = proxy.withTentacle(tentacle.getIndex(),
                    Mth.lerp(partialTick, tentacle.prevGrabTimer, tentacle.grabTimer),
                    Mth.lerp(partialTick, tentacle.prevStrikeTimer, tentacle.strikeTimer));

            Vec3 src = firstPerson
                    ? new Vec3(off[0] * scale, off[1] * scale - 0.2, off[2] * scale - 0.2).yRot(turn)
                            .add(entity.getEyePosition(partialTick))
                    : attachment(entity, off, scale, partialTick).yRot(turn).add(entity.getPosition(partialTick));

            Vec3 dst = tentacle.getPosition(partialTick);
            float anchorTimer = 0.0f;
            Entity held = tentacle.getHookedEntity();
            if (held != null) {
                Vec3 point = TentacleEntity.holdingPoint(entity, held, tentacle.getBbWidth());
                Vec3 offset = point.subtract(held.position());
                dst = held.getPosition(partialTick).add(offset.x, offset.y + held.getBbHeight() / 2.0, offset.z);
            } else {
                anchorTimer = Mth.lerp(partialTick, tentacle.prevAnchorTimer, tentacle.anchorTimer);
                if (anchorTimer > 0.0f) {
                    dst = dst.add(tentacle.anchorDir.scale(-3.0f * scale));
                }
            }

            double distance = src.distanceTo(dst);
            Vec3 mid = new Vec3(dir[0], dir[1], dir[2]).scale(scale)
                    .scale(Math.max(Math.log(distance * 2.5), 1.5)).yRot(turn).add(src);
            if (timer < 1.0f) {
                dst = bezier(src, mid, dst, timer);
                mid = src.add(mid.subtract(src).scale(Math.min(timer * 1.25f, 1.0f)));
            }

            renderArm(poseStack, buffers, light, renderer, claw, prop, src, mid, dst);

            Vec3 facing = dst.subtract(mid);
            if (held != null) {
                facing = dst.subtract(self ? entity.getEyePosition(partialTick) : entity.getPosition(partialTick));
            } else if (anchorTimer > 0.0f) {
                float f = anchorTimer * timer;
                facing = facing.scale(1.0 - f).add(tentacle.anchorDir.scale(f));
            }
            poseStack.pushPose();
            poseStack.translate(dst.x, dst.y, dst.z);
            face(poseStack, facing);
            renderModel(poseStack, buffers, light, renderer, claw, prop.headModel);
            poseStack.popPose();
        }
    }

    /** Where an arm leaves the back, relative to the feet, before turning with the body. */
    private static Vec3 attachment(LivingEntity entity, double[] off, float scale, float partialTick) {
        BodyPose pose = BODY_POSES.get(entity);
        // Model space: x to the left, y down, -z forward
        Vector3f point = new Vector3f((float) off[0], (float) -off[1], (float) -off[2]);
        double neck = NECK_HEIGHT * 16.0 * scale;
        if (pose != null) {
            pose.rotation.transform(point).add(new Vector3f(pose.pivot).mul(PLAYER_MODEL_SCALE));
            if (entity.isCrouching()) {
                neck -= 0.125 * 16.0 * scale; // the renderer also lowers a sneaking model
            }
        }
        return new Vec3(point.x * scale, neck - point.y * scale, -point.z * scale);
    }

    private static Vec3 bezier(Vec3 a, Vec3 b, Vec3 c, float t) {
        return a.lerp(b, t).lerp(b.lerp(c, t), t);
    }

    /** Turns the pose so that model "up" (-Y) points along {@code direction} (original {@code faceVec} and -90°). */
    private static void face(PoseStack poseStack, Vec3 direction) {
        double flat = Math.sqrt(direction.x * direction.x + direction.z * direction.z);
        float yaw = (float) (Math.atan2(direction.z, direction.x) * 180.0 / Math.PI) - 90.0f;
        float pitch = (float) -(Math.atan2(direction.y, flat) * 180.0 / Math.PI);
        poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
        poseStack.mulPose(Axis.XP.rotationDegrees(-90.0f));
    }

    private static void renderArm(PoseStack poseStack, MultiBufferSource buffers, int light, HeroRenderer renderer,
            RenderEntityProxy proxy, RenderScriptObjects.RenderProperty prop, Vec3 src, Vec3 mid, Vec3 dst) {
        int segments = Math.max(1, prop.segments);
        float length = (float) prop.segmentLength / 16.0f;
        Vec3 from = src;
        for (int i = 1; i <= segments; i++) {
            Vec3 to = bezier(src, mid, dst, (float) i / segments);
            float chord = (float) from.distanceTo(to);
            poseStack.pushPose();
            poseStack.translate(from.x, from.y, from.z);
            face(poseStack, to.subtract(from));
            renderModel(poseStack, buffers, light, renderer, proxy, prop.segmentModel);
            float travelled = 0.0f;
            while (length > 0.0f && (travelled += length) <= chord) {
                poseStack.translate(0.0f, -Math.min(length, chord - travelled), 0.0f);
                renderModel(poseStack, buffers, light, renderer, proxy, prop.segmentModel);
            }
            poseStack.popPose();
            from = to;
        }
    }

    private static void renderModel(PoseStack poseStack, MultiBufferSource buffers, int light, HeroRenderer renderer,
            RenderEntityProxy proxy, @Nullable RenderScriptObjects.ModelResource model) {
        if (model == null || model.definition == null) {
            return;
        }
        TabulaModel.BakedTabulaModel baked = EffectRenderUtil.getOrBake(model.definition);
        baked.resetPoses();
        EffectRenderUtil.evaluateTabulaAnimations(baked, List.copyOf(model.animations), proxy);
        ResourceLocation texture = EffectRenderUtil.resolveAvailableTexture(renderer, proxy, model.texture.baseKey);
        ResourceLocation lights = EffectRenderUtil.resolveAvailableTexture(renderer, proxy, model.texture.lightsKey);
        if (texture != null) {
            VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
            baked.getRoot().render(poseStack, vc, light, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
        }
        if (lights != null) {
            VertexConsumer vc = buffers.getBuffer(FiskRenderTypes.armorLights(lights));
            baked.getRoot().render(poseStack, vc, 0xF000F0, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
        }
    }
}
