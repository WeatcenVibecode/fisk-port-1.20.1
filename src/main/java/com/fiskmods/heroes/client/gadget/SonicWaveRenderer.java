package com.fiskmods.heroes.client.gadget;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.projectile.GadgetEntities;
import com.fiskmods.heroes.common.projectile.SonicWaveEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/** Original {@code RenderSonicWave}: a short white tube with a flat ring on its near end, facing the way it flies. */
@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class SonicWaveRenderer extends EntityRenderer<SonicWaveEntity> {
    private SonicWaveRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(GadgetEntities.SONIC_WAVE.get(), SonicWaveRenderer::new);
    }

    @Override
    public ResourceLocation getTextureLocation(SonicWaveEntity entity) {
        return new ResourceLocation("minecraft", "textures/misc/white.png");
    }

    @Override
    public void render(SonicWaveEntity entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light) {
        float alpha = entity.opacity(partialTick);
        if (alpha <= 0.0f) {
            return;
        }
        pose.pushPose();
        pose.translate(0.0f, entity.getBbHeight() / 2.0f, 0.0f);
        pose.mulPose(Axis.YP.rotationDegrees(Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot())));
        pose.mulPose(Axis.XP.rotationDegrees(-Mth.lerp(partialTick, entity.xRotO, entity.getXRot())));
        Matrix4f matrix = pose.last().pose();
        VertexConsumer out = buffers.getBuffer(RenderType.debugQuads());
        float outer = entity.radius(partialTick);
        float inner = outer / 1.25f;
        float length = Math.max(outer / 5.0f, 0.1f);
        for (int i = 0; i < 36; i++) {
            float a = i * 10.0f * Mth.DEG_TO_RAD;
            float b = (i + 1) * 10.0f * Mth.DEG_TO_RAD;
            float sa = Mth.sin(a), ca = Mth.cos(a), sb = Mth.sin(b), cb = Mth.cos(b);
            quad(out, matrix, alpha, sb * outer, cb * outer, 0, sb * outer, cb * outer, length,
                    sa * outer, ca * outer, length, sa * outer, ca * outer, 0);
            quad(out, matrix, alpha, sb * inner, cb * inner, 0, sb * outer, cb * outer, 0,
                    sa * outer, ca * outer, 0, sa * inner, ca * inner, 0);
        }
        pose.popPose();
    }

    private static void quad(VertexConsumer out, Matrix4f m, float alpha, float... v) {
        for (int i = 0; i < 12; i += 3) {
            out.vertex(m, v[i], v[i + 1], v[i + 2]).color(1.0f, 1.0f, 1.0f, alpha).endVertex();
        }
    }
}
