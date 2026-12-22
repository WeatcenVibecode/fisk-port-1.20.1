package com.fiskmods.heroes.common.entity.client;

import com.fiskmods.heroes.client.render.FiskRenderTypes;
import com.fiskmods.heroes.common.projectile.EnergyProjectileEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Geometry of the original thrown projectiles: {@code RenderEnergyBolt}, {@code RenderFireBlast} and {@code ModelSpike}. */
final class ThrownShotModels {
    static final ResourceLocation ICE = new ResourceLocation("textures/block/packed_ice.png");
    static final ResourceLocation CACTUS = new ResourceLocation("fiskheroes", "textures/blocks/cactus_spike.png");

    private ThrownShotModels() {
    }

    /** A block long glow ahead of the entity: nested additive boxes around a white core. */
    static void bolt(PoseStack poseStack, MultiBufferSource buffers, EnergyProjectileEntity entity, int color,
            float partialTick) {
        Vec3 motion = entity.getDeltaMovement();
        if (motion.lengthSqr() < 1.0e-8) {
            return;
        }
        Vec3 dir = motion.normalize();
        double flat = Math.sqrt(dir.x * dir.x + dir.z * dir.z);
        poseStack.mulPose(Axis.YP.rotationDegrees(-((float) (Math.atan2(dir.z, dir.x) * 180.0 / Math.PI) - 90.0f)));
        poseStack.mulPose(Axis.XP.rotationDegrees((float) -(Math.atan2(dir.y, flat) * 180.0 / Math.PI)));

        int layers = Minecraft.getInstance().options.ambientOcclusion().get() ? 50 : 10;
        ResourceLocation white = RendererHelper.WHITE_TEXTURE;
        VertexConsumer glow = buffers.getBuffer(FiskRenderTypes.beamAdditive(white, false));
        for (int i = 0; i < layers; i++) {
            float size = 0.325f + i * (2.5f / layers);
            float end = (1.0f - i * (1.0f / layers)) * 0.1f;
            box(poseStack, glow, 0.0625f * size, -end, 1.0f + end, color, Math.max(1, Math.round(255.0f / layers / 2.0f)));
        }
        VertexConsumer core = buffers.getBuffer(FiskRenderTypes.beamAdditive(white, true));
        box(poseStack, core, 0.0625f * 0.325f, 0.0f, 1.0f, 0xFFFFFF, 255);
    }

    /** A box along +Z, both sides of every face as the original drew it without culling. */
    private static void box(PoseStack poseStack, VertexConsumer vc, float r, float from, float to, int color, int alpha) {
        float[][][] faces = {
                {{-r, r, to}, {r, r, to}, {r, r, from}, {-r, r, from}},
                {{r, -r, from}, {r, -r, to}, {-r, -r, to}, {-r, -r, from}},
                {{-r, -r, from}, {-r, -r, to}, {-r, r, to}, {-r, r, from}},
                {{r, r, to}, {r, -r, to}, {r, -r, from}, {r, r, from}},
                {{r, -r, to}, {r, r, to}, {-r, r, to}, {-r, -r, to}},
                {{r, -r, from}, {r, r, from}, {-r, r, from}, {-r, -r, from}}};
        for (float[][] face : faces) {
            for (int i = 0; i < 4; i++) {
                vertex(poseStack, vc, face[i][0], face[i][1], face[i][2], 0.0f, 0.0f, color, alpha, LightTexture.FULL_BRIGHT);
            }
            for (int i = 3; i >= 0; i--) {
                vertex(poseStack, vc, face[i][0], face[i][1], face[i][2], 0.0f, 0.0f, color, alpha, LightTexture.FULL_BRIGHT);
            }
        }
    }

    /** Ten small blocks of fire tumbling through each other. */
    static void fireball(PoseStack poseStack, MultiBufferSource buffers, EnergyProjectileEntity entity, float partialTick) {
        float ticks = entity.tickCount + partialTick;
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
        TextureAtlasSprite first = ModelBakery.FIRE_0.sprite();
        TextureAtlasSprite second = ModelBakery.FIRE_1.sprite();
        for (int i = 0; i < 10; i++) {
            float angle = ticks * 2.0f + i * 10000;
            poseStack.pushPose();
            poseStack.mulPose(Axis.XP.rotationDegrees(angle));
            poseStack.mulPose(Axis.YP.rotationDegrees(angle));
            poseStack.mulPose(Axis.ZP.rotationDegrees(angle));
            poseStack.mulPose(Axis.XP.rotationDegrees(180.0f));
            poseStack.scale(0.25f, 0.25f, 0.25f);
            // Block fire: slanted sheets along both horizontal axes
            flame(poseStack, vc, first, -0.3f, 0.2f, true);
            flame(poseStack, vc, first, 0.3f, -0.2f, true);
            flame(poseStack, vc, second, 0.3f, -0.2f, false);
            flame(poseStack, vc, second, -0.3f, 0.2f, false);
            flame(poseStack, vc, second, -0.4f, -0.5f, true);
            flame(poseStack, vc, second, 0.4f, 0.5f, true);
            flame(poseStack, vc, first, 0.4f, 0.5f, false);
            flame(poseStack, vc, first, -0.4f, -0.5f, false);
            poseStack.popPose();
        }
    }

    /**
     * One sheet of fire one block wide and high.
     *
     * @param top    horizontal offset of the upper edge from the middle
     * @param bottom horizontal offset of the lower edge from the middle
     * @param alongZ whether the sheet runs along Z (offsets are in X) or along X
     */
    private static void flame(PoseStack poseStack, VertexConsumer vc, TextureAtlasSprite sprite, float top, float bottom,
            boolean alongZ) {
        float[][] corners = {{top, 1.0f, 0.5f}, {bottom, 0.0f, 0.5f}, {bottom, 0.0f, -0.5f}, {top, 1.0f, -0.5f}};
        float[][] uv = {{sprite.getU1(), sprite.getV0()}, {sprite.getU1(), sprite.getV1()},
                {sprite.getU0(), sprite.getV1()}, {sprite.getU0(), sprite.getV0()}};
        for (int i = 0; i < 4; i++) {
            float x = alongZ ? corners[i][0] : corners[i][2];
            float z = alongZ ? corners[i][2] : corners[i][0];
            vertex(poseStack, vc, x, corners[i][1], z, uv[i][0], uv[i][1], 0xFFFFFF, 255, LightTexture.FULL_BRIGHT);
        }
    }

    /** Original {@code ModelSpike}: a square shaft topped by a point, one unit high before {@code scale}. */
    static void spike(PoseStack poseStack, MultiBufferSource buffers, ResourceLocation texture, int light, float width,
            float sharpness, float texScale, float scale, Matrix3f up) {
        float maxV = texScale / width;
        float length = 1.0f - sharpness;
        float tip = maxV * (length - sharpness);
        float w = width / 2.0f;
        poseStack.scale(scale, scale, scale);
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(texture));

        float[][][] quads = {
                {{w, 0, w, texScale, texScale}, {-w, 0, w, 0, texScale}, {-w, 0, -w, 0, 0}, {w, 0, -w, texScale, 0}},
                {{-w, 0, -w, 0, 0}, {-w, length, -w, 0, maxV * length}, {w, length, -w, texScale, maxV * length}, {w, 0, -w, texScale, 0}},
                {{w, length, w, texScale, maxV * length}, {-w, length, w, 0, maxV * length}, {-w, 0, w, 0, 0}, {w, 0, w, texScale, 0}},
                {{-w, length, w, texScale, maxV * length}, {-w, length, -w, 0, maxV * length}, {-w, 0, -w, 0, 0}, {-w, 0, w, texScale, 0}},
                {{w, 0, -w, 0, 0}, {w, length, -w, 0, maxV * length}, {w, length, w, texScale, maxV * length}, {w, 0, w, texScale, 0}},
                // the four triangles of the point, each closed with a repeated corner
                {{-w, length, -w, 0, tip}, {0, 1, 0, texScale / 2, 1}, {w, length, -w, texScale, tip}, {w, length, -w, texScale, tip}},
                {{0, 1, 0, texScale / 2, 1}, {-w, length, w, 0, tip}, {w, length, w, texScale, tip}, {w, length, w, texScale, tip}},
                {{0, 1, 0, texScale / 2, 1}, {-w, length, -w, 0, tip}, {-w, length, w, texScale, tip}, {-w, length, w, texScale, tip}},
                {{w, length, -w, 0, tip}, {0, 1, 0, texScale / 2, 1}, {w, length, w, texScale, tip}, {w, length, w, texScale, tip}}};
        for (float[][] quad : quads) {
            // Lit evenly from above, as the original had no per face normals
            for (float[] v : quad) {
                vc.vertex(poseStack.last().pose(), v[0], v[1], v[2]).color(255, 255, 255, 255).uv(v[3], v[4])
                        .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(up, 0.0f, 1.0f, 0.0f).endVertex();
            }
        }
    }

    private static void vertex(PoseStack poseStack, VertexConsumer vc, float x, float y, float z, float u, float v,
            int color, int alpha, int light) {
        Matrix4f pose = poseStack.last().pose();
        Matrix3f normal = poseStack.last().normal();
        vc.vertex(pose, x, y, z).color(color >> 16 & 255, color >> 8 & 255, color & 255, alpha).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(normal, 0.0f, 1.0f, 0.0f).endVertex();
    }
}
