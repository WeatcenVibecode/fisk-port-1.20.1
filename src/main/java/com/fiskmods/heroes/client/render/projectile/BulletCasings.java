package com.fiskmods.heroes.client.render.projectile;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Original {@code EntitySHBulletCasingFX}: the spent iron casing tumbling out of a pistol. */
final class BulletCasings {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation("fiskheroes", "textures/models/bullets/bullet_casing_iron.png");
    private static final Random RANDOM = new Random();
    private static final List<Casing> CASINGS = new ArrayList<>();

    private static final class Casing {
        Vec3 pos, prev, motion;
        float yaw, prevYaw, pitch, prevPitch;
        final float spinYaw = RANDOM.nextFloat() * 2.0f - 1.0f;
        final float spinPitch = RANDOM.nextFloat() * 2.0f - 1.0f;
        int age;
    }

    private BulletCasings() {
    }

    static void spawn(Vec3 pos, float yaw, float pitch) {
        Casing casing = new Casing();
        casing.pos = casing.prev = pos;
        casing.motion = new Vec3(RANDOM.nextDouble() * 2.0 - 1.0, RANDOM.nextDouble(), RANDOM.nextDouble() * 2.0 - 1.0)
                .normalize().scale(0.05 + RANDOM.nextDouble() * 0.1).add(0.0, 0.1, 0.0);
        casing.yaw = casing.prevYaw = yaw;
        casing.pitch = casing.prevPitch = pitch;
        CASINGS.add(casing);
    }

    static void clear() {
        CASINGS.clear();
    }

    static void tick(Level level) {
        CASINGS.removeIf(casing -> ++casing.age > 40);
        for (Casing casing : CASINGS) {
            casing.prev = casing.pos;
            casing.prevYaw = casing.yaw;
            casing.prevPitch = casing.pitch;
            casing.motion = casing.motion.add(0.0, -0.08, 0.0).scale(0.98);
            Vec3 next = casing.pos.add(casing.motion);
            BlockPos below = BlockPos.containing(next.x, next.y, next.z);
            if (level.getBlockState(below).isSolidRender(level, below)) {
                casing.motion = new Vec3(casing.motion.x * 0.6, 0.0, casing.motion.z * 0.6);
                casing.pos = new Vec3(next.x, below.getY() + 1.02, next.z);
            } else {
                casing.pos = next;
                casing.yaw = (casing.yaw + casing.spinYaw * 40.0f) * 0.9f;
                casing.pitch = (casing.pitch + casing.spinPitch * 40.0f) * 0.9f;
            }
        }
    }

    static void render(PoseStack poseStack, MultiBufferSource buffers, Level level, Vec3 camera, float partial) {
        if (CASINGS.isEmpty()) {
            return;
        }
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        for (Casing casing : CASINGS) {
            Vec3 at = casing.prev.lerp(casing.pos, partial);
            int light = LevelRenderer.getLightColor(level, BlockPos.containing(at));
            poseStack.pushPose();
            poseStack.translate(at.x - camera.x, at.y - camera.y, at.z - camera.z);
            poseStack.mulPose(Axis.YP.rotationDegrees(-Mth.lerp(partial, casing.prevYaw, casing.yaw) - 90.0f));
            poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(partial, casing.prevPitch, casing.pitch)));
            box(poseStack, out, 0.75f / 32.0f, 0.75f / 32.0f, 0.75f / 16.0f, light);
            poseStack.popPose();
        }
    }

    private static void box(PoseStack poseStack, VertexConsumer out, float x, float y, float z, int light) {
        float[][][] faces = {
                {{-x, -y, -z}, {x, -y, -z}, {x, y, -z}, {-x, y, -z}},
                {{-x, -y, z}, {-x, y, z}, {x, y, z}, {x, -y, z}},
                {{-x, -y, -z}, {-x, y, -z}, {-x, y, z}, {-x, -y, z}},
                {{x, -y, -z}, {x, -y, z}, {x, y, z}, {x, y, -z}},
                {{-x, -y, -z}, {-x, -y, z}, {x, -y, z}, {x, -y, -z}},
                {{-x, y, -z}, {x, y, -z}, {x, y, z}, {-x, y, z}}};
        // The box unwrap of the original model's 8x4 texture: u0, v0, u1, v1 of each face
        float[][] uvs = {{2, 2, 3, 3}, {5, 2, 6, 3}, {0, 2, 2, 3}, {3, 2, 5, 3}, {3, 0, 4, 2}, {2, 0, 3, 2}};
        var pose = poseStack.last();
        for (int f = 0; f < faces.length; f++) {
            float[][] face = faces[f];
            float[] r = uvs[f];
            float[][] uv = {{r[0] / 8, r[1] / 4}, {r[2] / 8, r[1] / 4}, {r[2] / 8, r[3] / 4}, {r[0] / 8, r[3] / 4}};
            for (int i = 0; i < 4; i++) {
                out.vertex(pose.pose(), face[i][0], face[i][1], face[i][2]).color(255, 255, 255, 255)
                        .uv(uv[i][0], uv[i][1]).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                        .normal(pose.normal(), 0.0f, 1.0f, 0.0f).endVertex();
            }
        }
    }
}
