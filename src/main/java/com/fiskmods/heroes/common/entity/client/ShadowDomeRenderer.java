package com.fiskmods.heroes.common.entity.client;

import com.fiskmods.heroes.client.render.FiskRenderTypes;
import com.fiskmods.heroes.common.entity.ShadowDomeEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

import javax.annotation.Nonnull;

/** Original {@code RenderShadowDome}: a sphere of drifting shadow that closes from the top down. */
public class ShadowDomeRenderer extends EntityRenderer<ShadowDomeEntity> {
    private static final ResourceLocation TEXTURE = new ResourceLocation("fiskheroes", "textures/entity/shadow_dome.png");
    private static final int AROUND = 36;
    private static final int DOWN = 18;

    public ShadowDomeRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(@Nonnull ShadowDomeEntity dome, float yaw, float partialTick, @Nonnull PoseStack pose,
                       @Nonnull MultiBufferSource buffers, int light) {
        float radius = dome.getMaxRadius();
        float cast = dome.castTimer(partialTick);
        float drift = (dome.tickCount + partialTick) / 200.0f % 1.0f;
        pose.pushPose();
        pose.translate(0.0f, 0.5f, 0.0f);
        Matrix4f matrix = pose.last().pose();
        VertexConsumer out = buffers.getBuffer(FiskRenderTypes.shadowDome(TEXTURE));
        for (int i = 0; i < AROUND; i++) {
            for (int j = 0; j < DOWN; j++) {
                corner(out, matrix, radius, i + 1, j + 1, drift, cast);
                corner(out, matrix, radius, i + 1, j, drift, cast);
                corner(out, matrix, radius, i, j, drift, cast);
                corner(out, matrix, radius, i, j + 1, drift, cast);
            }
        }
        pose.popPose();
    }

    /** Ring {@code j} from the top, meridian {@code i}; the texture is mirrored, halved and slides down as it forms. */
    private static void corner(VertexConsumer out, Matrix4f matrix, float radius, int i, int j, float drift, float cast) {
        float down = (float) Math.PI * j / DOWN;
        float round = (float) (Math.PI * 2) * i / AROUND;
        float flat = Mth.sin(down) * radius;
        out.vertex(matrix, Mth.sin(round) * flat, Mth.cos(down) * radius, Mth.cos(round) * flat)
                .uv(-((float) i / AROUND + drift), 0.5f * ((float) j / DOWN + 1.0f - cast)).endVertex();
    }

    @Override
    public boolean shouldRender(@Nonnull ShadowDomeEntity dome, @Nonnull net.minecraft.client.renderer.culling.Frustum frustum,
                                double x, double y, double z) {
        return true;
    }

    @Nonnull
    @Override
    public ResourceLocation getTextureLocation(@Nonnull ShadowDomeEntity entity) {
        return TEXTURE;
    }
}
