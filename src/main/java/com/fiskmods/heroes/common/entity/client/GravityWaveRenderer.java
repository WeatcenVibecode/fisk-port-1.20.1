package com.fiskmods.heroes.common.entity.client;

import com.fiskmods.heroes.client.pack.HeroRenderer;
import com.fiskmods.heroes.client.pack.HeroRendererRegistry;
import com.fiskmods.heroes.client.pack.RenderScriptObjects;
import com.fiskmods.heroes.common.entity.GravityWaveEntity;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4f;

/** Original {@code RenderGravityWave}: a fading ring that grows to the field's radius across the face it hit. */
public class GravityWaveRenderer extends EntityRenderer<GravityWaveEntity> {
    private static final int DEFAULT_COLOR = 3334399;

    public GravityWaveRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public boolean shouldRender(GravityWaveEntity wave, Frustum frustum, double x, double y, double z) {
        return true;
    }

    @Override
    public void render(GravityWaveEntity wave, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        float progress = Math.min((wave.tickCount + partialTick) / 16.0f, 1.0f);
        float alpha = (1.0f - progress) / 2.0f;
        if (alpha <= 0.0f) {
            return;
        }
        float outer = wave.radius() / 2.0f * progress;
        float inner = outer / 1.5f;
        int rgb = color(wave);
        float r = (rgb >> 16 & 0xFF) / 255.0f;
        float g = (rgb >> 8 & 0xFF) / 255.0f;
        float b = (rgb & 0xFF) / 255.0f;

        poseStack.pushPose();
        poseStack.translate(0.0, wave.getBbHeight() / 2.0, 0.0);
        if (wave.side() == 2 || wave.side() == 3) {
            poseStack.mulPose(Axis.XP.rotationDegrees(90.0f));
        } else if (wave.side() > 3) {
            poseStack.mulPose(Axis.ZP.rotationDegrees(90.0f));
        }
        Matrix4f pose = poseStack.last().pose();
        VertexConsumer out = buffers.getBuffer(RenderType.lightning());
        for (int i = 0; i < 36; i++) {
            double a0 = Math.toRadians(i * 10.0);
            double a1 = Math.toRadians((i + 1) * 10.0);
            float x0 = (float) -Math.sin(a0);
            float z0 = (float) Math.cos(a0);
            float x1 = (float) -Math.sin(a1);
            float z1 = (float) Math.cos(a1);
            // Seen from both sides: the original drew without face culling
            out.vertex(pose, x0 * outer, 0.0f, z0 * outer).color(r, g, b, alpha).endVertex();
            out.vertex(pose, x1 * outer, 0.0f, z1 * outer).color(r, g, b, alpha).endVertex();
            out.vertex(pose, x1 * inner, 0.0f, z1 * inner).color(r, g, b, 0.0f).endVertex();
            out.vertex(pose, x0 * inner, 0.0f, z0 * inner).color(r, g, b, 0.0f).endVertex();
            out.vertex(pose, x0 * inner, 0.0f, z0 * inner).color(r, g, b, 0.0f).endVertex();
            out.vertex(pose, x1 * inner, 0.0f, z1 * inner).color(r, g, b, 0.0f).endVertex();
            out.vertex(pose, x1 * outer, 0.0f, z1 * outer).color(r, g, b, alpha).endVertex();
            out.vertex(pose, x0 * outer, 0.0f, z0 * outer).color(r, g, b, alpha).endVertex();
        }
        poseStack.popPose();
    }

    private static int color(GravityWaveEntity wave) {
        Hero hero = wave.caster() instanceof LivingEntity caster ? HeroHelper.getHero(caster) : null;
        HeroRenderer renderer = hero == null ? null : HeroRendererRegistry.get(hero.getId());
        if (renderer != null) {
            for (RenderScriptObjects.RenderProperty property : renderer.getBoundProperties()) {
                if ("fiskheroes:gravity_manipulation".equals(property.type)) {
                    return property.color.rgb;
                }
            }
        }
        return DEFAULT_COLOR;
    }

    @Override
    @SuppressWarnings("deprecation")
    public ResourceLocation getTextureLocation(GravityWaveEntity wave) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
