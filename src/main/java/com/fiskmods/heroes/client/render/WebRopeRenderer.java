package com.fiskmods.heroes.client.render;

import com.fiskmods.heroes.client.animation.ClientAnimations;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hook.MixinHooks;
import com.fiskmods.heroes.common.web.WebRopeEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.Map;
import java.util.WeakHashMap;

/** Port of 1.7.10's {@code RenderWebRope}: the sagging line from the hand to the rope and the patch it sticks with. */
public class WebRopeRenderer extends EntityRenderer<WebRopeEntity> {
    private static final ResourceLocation BASE = new ResourceLocation("fiskheroes", "textures/models/web.png");
    private static final ResourceLocation ROPE = new ResourceLocation("fiskheroes", "textures/models/web_rope.png");
    /** The last hand position of each detached line, where its free end starts to fall from. */
    private static final Map<WebRopeEntity, Boolean> RELEASED = new WeakHashMap<>();

    public WebRopeRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    /** The suit's own web textures, if its renderer sets them ({@code fiskheroes:webs}). */
    private static ResourceLocation webTexture(LivingEntity shooter, float partialTick, boolean base) {
        ResourceLocation fallback = base ? BASE : ROPE;
        var hero = com.fiskmods.heroes.common.hero.HeroHelper.getHero(shooter);
        var renderer = hero == null ? null : com.fiskmods.heroes.client.pack.HeroRendererRegistry.get(hero.getId());
        var webs = renderer == null ? null : renderer.findProperty("fiskheroes:webs");
        var data = com.fiskmods.heroes.common.data.HeroDataProvider.get(shooter).orElse(null);
        String key = webs == null ? null : base ? webs.textureRopeBase.baseKey : webs.textureRope.baseKey;
        if (key == null || data == null) {
            return fallback;
        }
        ResourceLocation texture = com.fiskmods.heroes.client.render.effect.EffectRenderUtil.resolveAvailableTexture(
                renderer, ClientRenderEntityBridge.createRenderProxy(shooter, data, partialTick), key);
        return texture != null ? texture : fallback;
    }

    @Override
    public ResourceLocation getTextureLocation(WebRopeEntity entity) {
        return ROPE;
    }

    @Override
    public boolean shouldRender(WebRopeEntity entity, net.minecraft.client.renderer.culling.Frustum frustum, double x, double y, double z) {
        return true; // the line reaches far beyond the entity's own box
    }

    @Override
    public void render(WebRopeEntity rope, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        LivingEntity shooter = rope.shooter();
        Vec3 origin = rope.getPosition(partialTick);
        float alpha = rope.isDetached() ? Mth.clamp(1.0f - (rope.ticksDetached() + partialTick) / 60.0f, 0.0f, 1.0f) : 1.0f;
        Entity hooked = rope.getHooked();
        float hookYaw = 0.0f;

        if (shooter != null) {
            int light = LevelRenderer.getLightColor(shooter.level(), shooter.blockPosition());
            ResourceLocation ropeTexture = webTexture(shooter, partialTick, false);
            Vec3 src = origin.add(0.0, rope.getBbHeight() / 2.0, 0.0);
            if (hooked != null) {
                Vec3 pos = hooked.getPosition(partialTick);
                Vec3 to = shooter.getPosition(partialTick).subtract(pos);
                double len = Math.sqrt(to.x * to.x + to.z * to.z);
                hookYaw = (float) -(Math.atan2(to.z, to.x) + Math.PI / 2.0);
                double reach = (hooked.getBbWidth() + rope.getBbWidth()) / 3.0;
                src = pos.add(len > 1.0e-4 ? to.x / len * reach : 0.0, hooked.getBbHeight() / 2.0, len > 1.0e-4 ? to.z / len * reach : 0.0);
            }
            Vec3 dst = handPoint(shooter, partialTick, rope.arm() == WebRopeEntity.Arm.LEFT);
            if (rope.isDetached()) {
                // The free end starts where the hand was and then falls (the entity simulates it)
                if (RELEASED.put(rope, true) == null) {
                    rope.endX = rope.prevEndX = dst.x;
                    rope.endY = rope.prevEndY = dst.y;
                    rope.endZ = rope.prevEndZ = dst.z;
                }
                dst = new Vec3(Mth.lerp(partialTick, rope.prevEndX, rope.endX), Mth.lerp(partialTick, rope.prevEndY, rope.endY),
                        Mth.lerp(partialTick, rope.prevEndZ, rope.endZ));
            }
            float tension = 1.0f - Mth.lerp(partialTick, rope.prevTension, rope.tension);
            rope(poseStack, buffers.getBuffer(RenderType.entityTranslucent(ropeTexture)), origin, src, dst, tension, alpha, light);
        }

        if (rope.isInGround() || hooked != null) {
            poseStack.pushPose();
            Direction side = rope.getBlockSide();
            if (hooked != null) {
                poseStack.mulPose(Axis.YP.rotationDegrees((float) Math.toDegrees(hookYaw) + 180.0f));
            } else if (side.getStepY() != 0) {
                poseStack.mulPose(Axis.XP.rotationDegrees(-90.0f * side.getStepY()));
            } else {
                poseStack.mulPose(Axis.YP.rotationDegrees(switch (side) {
                    case NORTH -> 180.0f;
                    case WEST -> 270.0f;
                    case EAST -> 90.0f;
                    default -> 0.0f;
                }));
            }
            float grapple = Mth.lerp(partialTick, rope.prevGrappleTimer, rope.grappleTimer);
            float in = Mth.lerp(grapple, 6.0f, hooked != null ? -5.0f : -2.0f) * 0.0625f;
            float w = Mth.lerp(grapple, 0.125f, 0.25f);
            Vector3f normal = hooked != null ? new Vector3f(0, 1, 0) : side.step();
            patch(poseStack.last(), buffers.getBuffer(RenderType.entityTranslucent(shooter == null ? BASE : webTexture(shooter, partialTick, true))), w, in, alpha, packedLight, normal);
            poseStack.popPose();
        }
        super.render(rope, yaw, partialTick, poseStack, buffers, packedLight);
    }

    /** Where a line leaves the wearer: the hand of one arm, following the current pose. */
    @SuppressWarnings("unchecked")
    public static Vec3 handPoint(LivingEntity shooter, float partialTick, boolean left) {
        Minecraft mc = Minecraft.getInstance();
        if (shooter == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) {
            return firstPersonHand(mc, shooter, partialTick);
        }
        Vec3 pos = shooter.getPosition(partialTick);
        if (!(mc.getEntityRenderDispatcher().getRenderer(shooter) instanceof LivingEntityRenderer<?, ?> renderer)
                || !(renderer.getModel() instanceof HumanoidModel<?> humanoid)) {
            return pos.add(0.0, shooter.getBbHeight() / 2.0, 0.0);
        }
        HumanoidModel<LivingEntity> model = (HumanoidModel<LivingEntity>) humanoid;
        float bodyYaw = Mth.rotLerp(partialTick, shooter.yBodyRotO, shooter.yBodyRot);
        float headYaw = Mth.rotLerp(partialTick, shooter.yHeadRotO, shooter.yHeadRot);
        float limbAmount = shooter.walkAnimation.speed(partialTick);
        float limbSwing = shooter.walkAnimation.position(partialTick);
        model.attackTime = shooter.getAttackAnim(partialTick);
        model.riding = shooter.isPassenger();
        model.young = false;
        model.crouching = shooter.isCrouching();
        model.prepareMobModel(shooter, limbSwing, limbAmount, partialTick);
        model.setupAnim(shooter, limbSwing, limbAmount, shooter.tickCount + partialTick, headYaw - bodyYaw,
                Mth.lerp(partialTick, shooter.xRotO, shooter.getXRot()));

        ModelPart arm = left ? model.leftArm : model.rightArm;
        float scale = MixinHooks.getScale(shooter);
        PoseStack pose = new PoseStack();
        if (shooter.isCrouching()) {
            pose.translate(0.0, -0.125 * scale, 0.0);
        }
        pose.scale(scale, scale, scale);
        pose.mulPose(Axis.YP.rotationDegrees(180.0f - bodyYaw));
        BodyTransformHook.apply(shooter, partialTick, pose);
        pose.scale(-1.0f, -1.0f, 1.0f);
        pose.scale(0.9375f, 0.9375f, 0.9375f);
        pose.translate(0.0f, -1.501f, 0.0f);
        arm.translateAndRotate(pose);
        Vector4f point = pose.last().pose().transform(new Vector4f((left ? 0.5f : -0.5f) / 16.0f, 8.0f / 16.0f, -2.0f / 16.0f, 1.0f));
        return pos.add(point.x(), point.y(), point.z());
    }

    /** A point just right of and below the view, turned with it (also upside down). */
    private static Vec3 firstPersonHand(Minecraft mc, LivingEntity shooter, float partialTick) {
        Camera camera = mc.gameRenderer.getMainCamera();
        IHeroData data = HeroDataProvider.get(shooter).orElse(null);
        float turn = ClientAnimations.invertTimer(shooter, partialTick)
                + (data != null ? data.getFloat("fiskheroes:web_rappel_timer") : 0.0f);
        double roll = turn * Math.PI;
        double right = 0.3;
        double up = -0.15;
        double x = right * Math.cos(roll) + up * Math.sin(roll);
        double y = -right * Math.sin(roll) + up * Math.cos(roll);
        Vec3 look = new Vec3(camera.getLookVector());
        Vec3 upVec = new Vec3(camera.getUpVector());
        Vec3 leftVec = new Vec3(camera.getLeftVector());
        return camera.getPosition().add(look.scale(0.4)).add(upVec.scale(y)).add(leftVec.scale(-x));
    }

    private static Vec3 bezier(Vec3 a, Vec3 control, Vec3 b, float t) {
        return a.lerp(control, t).lerp(control.lerp(b, t), t);
    }

    private static void rope(PoseStack poseStack, VertexConsumer buffer, Vec3 origin, Vec3 src, Vec3 dst, float tension, float alpha,
                             int light) {
        int segments = tension <= 0.001f ? 1 : 24;
        Vec3 mid = src.y > dst.y ? new Vec3(src.x, Mth.lerp(tension * 2.0, src.y, dst.y), src.z)
                : new Vec3(dst.x, Mth.lerp(tension * 2.0, dst.y, src.y), dst.z);
        float w = 0.5f / 32.0f;
        float o = w / 2.0f;
        float minV = 0.0f;
        for (int i = 0; i < segments; i++) {
            Vec3 v0 = bezier(dst, mid, src, (float) i / segments);
            Vec3 v1 = bezier(dst, mid, src, (float) (i + 1) / segments);
            Vec3 d = v1.subtract(v0);
            float len = (float) d.length();
            float maxV = minV + len * 4.0f;
            poseStack.pushPose();
            poseStack.translate(v0.x - origin.x, v0.y - origin.y, v0.z - origin.z);
            poseStack.mulPose(Axis.YP.rotationDegrees(-((float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90.0f)));
            poseStack.mulPose(Axis.XP.rotationDegrees((float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)))));
            Quads q = new Quads(buffer, poseStack.last(), alpha, light, new Vector3f(0, 1, 0));
            q.quad(-w, o, 0, 0, minV, -w, o, len, 0, maxV, w, o, len, 0.25f, maxV, w, o, 0, 0.25f, minV);
            q.quad(w, -o, len, 0.5f, maxV, -w, -o, len, 0.75f, maxV, -w, -o, 0, 0.75f, minV, w, -o, 0, 0.5f, minV);
            q.quad(o, w, len, 0.25f, maxV, o, -w, len, 0.5f, maxV, o, -w, 0, 0.5f, minV, o, w, 0, 0.25f, minV);
            q.quad(-o, -w, 0, 0.75f, minV, -o, -w, len, 0.75f, maxV, -o, w, len, 1.0f, maxV, -o, w, 0, 1.0f, minV);
            q.quad(o, -o, 0, 0.0625f, 0, -o, -o, 0, 0.0625f, 0, -o, o, 0, 0.0625f, 0, o, o, 0, 0.0625f, 0);
            q.quad(-o, o, len, 0.0625f, 0, -o, -o, len, 0.0625f, 0, o, -o, len, 0.0625f, 0, o, o, len, 0.0625f, 0);
            poseStack.popPose();
            minV = maxV;
        }
    }

    private static void patch(PoseStack.Pose pose, VertexConsumer buffer, float w, float in, float alpha, int light, Vector3f normal) {
        Quads q = new Quads(buffer, pose, alpha, light, normal);
        q.quad(-w, 0, in, 0, 0.5f, 0, 0, 0, 0.5f, 0.5f, 0, w, in, 0.5f, 0, -w, w, in, 0, 0);
        q.quad(w, 0, in, 1, 0.5f, w, w, in, 1, 0, 0, w, in, 0.5f, 0, 0, 0, 0, 0.5f, 0.5f);
        q.quad(-w, 0, in, 0, 0.5f, -w, -w, in, 0, 1, 0, -w, in, 0.5f, 1, 0, 0, 0, 0.5f, 0.5f);
        q.quad(0, -w, in, 0.5f, 1, w, -w, in, 1, 1, w, 0, in, 1, 0.5f, 0, 0, 0, 0.5f, 0.5f);
    }

    private record Quads(VertexConsumer buffer, PoseStack.Pose pose, float alpha, int light, Vector3f normal) {
        void quad(float x1, float y1, float z1, float u1, float v1, float x2, float y2, float z2, float u2, float v2,
                  float x3, float y3, float z3, float u3, float v3, float x4, float y4, float z4, float u4, float v4) {
            vertex(x1, y1, z1, u1, v1);
            vertex(x2, y2, z2, u2, v2);
            vertex(x3, y3, z3, u3, v3);
            vertex(x4, y4, z4, u4, v4);
        }

        private void vertex(float x, float y, float z, float u, float v) {
            Matrix4f m = pose.pose();
            Matrix3f n = pose.normal();
            buffer.vertex(m, x, y, z).color(1.0f, 1.0f, 1.0f, alpha).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                    .normal(n, normal.x(), normal.y(), normal.z()).endVertex();
        }
    }
}
