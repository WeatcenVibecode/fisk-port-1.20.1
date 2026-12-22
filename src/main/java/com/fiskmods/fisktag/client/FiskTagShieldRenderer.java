package com.fiskmods.fisktag.client;

import com.fiskmods.fisktag.FiskTagShieldEntity;
import com.fiskmods.heroes.client.render.FiskShaders;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/** Original {@code FTShieldRenderer}: the honeycomb wall with bent edges, and its strength above it. */
public class FiskTagShieldRenderer extends EntityRenderer<FiskTagShieldEntity> {
    public FiskTagShieldRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(FiskTagShieldEntity shield, float yaw, float partial, PoseStack poseStack,
            MultiBufferSource buffers, int light) {
        float t = Mth.lerp(partial, shield.prevTimer, shield.timer);
        ShaderInstance shader = FiskShaders.getShieldShader();
        if (t <= 0.0f || shader == null) {
            return;
        }
        float w = FiskTagShieldEntity.MAX_WIDTH / 2.0f;
        float h = FiskTagShieldEntity.MAX_HEIGHT / 2.0f;
        float opacity = 1.0f;
        if (!shield.isStanding()) {
            opacity = t;
        } else {
            if (t < 1.0f) {
                opacity = (float) (Math.pow(2.0, -10.0 * t) * Math.sin((t * 10.0 - 0.75) * Math.PI * 2.0 / 3.0) + 1.0);
            }
            opacity *= 0.4f + 0.6f * shield.healthFraction();
            float grown = Math.min(t * 3.0f, 1.0f);
            w *= grown * grown * grown;
        }
        if (shield.flash > 0) {
            float f = (shield.flash - partial) / 6.0f;
            opacity *= 1.0f - 0.2f * Mth.sin(Mth.PI * f * 3.0f) - 0.2f * Mth.sin(Mth.PI * f);
        }
        if (w <= 0.0f) {
            return;
        }

        float indent = 0.3f;
        float xBend = Mth.sqrt(0.09f * w * w + indent * indent) / w;
        float yBend = Mth.sqrt(0.25f * h * h + indent * indent) / h;
        float totU = 2.0f + xBend * 2.0f;
        float totV = 2.0f + yBend * 2.0f;
        float ux = xBend / totU;
        float uy = yBend / totV;
        float outer = w * 1.3f;
        float tall = h * 1.5f;

        poseStack.pushPose();
        poseStack.translate(0.0f, h, 0.0f);
        poseStack.mulPose(Axis.YP.rotationDegrees(shield.bendYaw()));
        Matrix4f m = poseStack.last().pose();

        shader.safeGetUniform("Time").set((shield.tickCount + partial) / 20.0f);
        shader.safeGetUniform("Ar").set(w / h * totU / totV);
        shader.safeGetUniform("Size").set(5.0f * h);
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(770, 1);
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(() -> shader);

        int rgb = shield.team().getGameColor();
        int a = Mth.clamp(Math.round(255.0f * opacity), 0, 255);
        BufferBuilder out = Tesselator.getInstance().getBuilder();
        out.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
        float l = ux, r = 1.0f - ux, b = uy, u = 1.0f - uy;
        // The flat middle, then the four flaps bent back
        quad(out, m, rgb, a, new float[][]{{-w, h, 0, l, u}, {w, h, 0, r, u}, {w, -h, 0, r, b}, {-w, -h, 0, l, b}});
        quad(out, m, rgb, a, new float[][]{{-outer, h, indent, 0, u}, {-w, h, 0, l, u}, {-w, -h, 0, l, b}, {-outer, -h, indent, 0, b}});
        quad(out, m, rgb, a, new float[][]{{outer, h, indent, 1, u}, {w, h, 0, r, u}, {w, -h, 0, r, b}, {outer, -h, indent, 1, b}});
        quad(out, m, rgb, a, new float[][]{{-w, h, 0, l, u}, {w, h, 0, r, u}, {w, tall, indent, r, 1}, {-w, tall, indent, l, 1}});
        quad(out, m, rgb, a, new float[][]{{-w, -h, 0, l, b}, {w, -h, 0, r, b}, {w, -tall, indent, r, 0}, {-w, -tall, indent, l, 0}});
        // Corner triangles, as quads with a doubled point
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sy = -1; sy <= 1; sy += 2) {
                float cu = sx < 0 ? l : r, cv = sy < 0 ? b : u;
                float[] corner = {sx * w, sy * h, 0, cu, cv};
                float[] side = {sx * outer, sy * h, indent, sx < 0 ? 0 : 1, cv};
                float[] end = {sx * w, sy * tall, indent, cu, sy < 0 ? 0 : 1};
                quad(out, m, rgb, a, new float[][]{corner, side, end, end});
            }
        }
        Tesselator.getInstance().end();

        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
        poseStack.popPose();

        if (shield.isStanding() && this.entityRenderDispatcher.distanceToSqr(shield) <= 64.0 * 64.0) {
            healthBar(shield, poseStack, rgb);
        }
        RenderSystem.disableBlend();
    }

    /** Above the wall, facing the viewer and seen through everything. */
    private void healthBar(FiskTagShieldEntity shield, PoseStack poseStack, int rgb) {
        poseStack.pushPose();
        poseStack.translate(0.0f, FiskTagShieldEntity.MAX_HEIGHT * 1.25f, 0.0f);
        poseStack.mulPose(this.entityRenderDispatcher.cameraOrientation());
        Matrix4f m = poseStack.last().pose();
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder out = Tesselator.getInstance().getBuilder();
        out.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        bar(out, m, -0.4f, 0.4f, 0, 0x404040, 90);
        bar(out, m, -0.4f, -0.4f + 0.8f * shield.healthFraction(), 0, rgb, 200);
        Tesselator.getInstance().end();
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
        poseStack.popPose();
    }

    private static void bar(BufferBuilder out, Matrix4f m, float from, float to, float y, int rgb, int a) {
        float[][] corners = {{from, y}, {to, y}, {to, y + 0.08f}, {from, y + 0.08f}};
        for (float[] c : corners) {
            out.vertex(m, c[0], c[1], 0.0f).color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, a).endVertex();
        }
    }

    private static void quad(BufferBuilder out, Matrix4f m, int rgb, int a, float[][] corners) {
        for (float[] c : corners) {
            out.vertex(m, c[0], c[1], c[2]).color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, a).uv(c[3], c[4]).endVertex();
        }
    }

    @SuppressWarnings("deprecation")
    @Override
    public ResourceLocation getTextureLocation(FiskTagShieldEntity shield) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
