package com.fiskmods.heroes.common.entity.client;

import com.fiskmods.heroes.common.projectile.EnergyProjectileEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import javax.annotation.Nonnull;

/**
 * 1.20.1 client renderer for {@link EnergyProjectileEntity}, rendering elongated glowing
 * laser bolts for repulsors/beams/bolts and glowing energy cores for fireballs/icicles/blasts.
 */
public class EnergyProjectileRenderer extends EntityRenderer<EnergyProjectileEntity> {
    // Iteration 4: radii/alphas reduced (bolt was ~0.23 blocks thick and washed out to white).
    static final float CORE_RADIUS = 0.02f;
    static final float MID_RADIUS = 0.045f;
    static final float OUTER_RADIUS = 0.075f;
    static final float CORE_WHITE_MIX = 0.4f;
    static final int MID_ALPHA = 190;
    static final int OUTER_ALPHA = 110;

    static int mixWhite(int rgb, float whiteAmount) {
        int r = Math.round(((rgb >> 16) & 0xFF) * (1f - whiteAmount) + 255f * whiteAmount);
        int g = Math.round(((rgb >> 8) & 0xFF) * (1f - whiteAmount) + 255f * whiteAmount);
        int b = Math.round((rgb & 0xFF) * (1f - whiteAmount) + 255f * whiteAmount);
        return (r << 16) | (g << 8) | b;
    }

    public EnergyProjectileRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(
            @Nonnull EnergyProjectileEntity entity,
            float entityYaw,
            float partialTick,
            @Nonnull PoseStack poseStack,
            @Nonnull MultiBufferSource buffer,
            int packedLight
    ) {
        poseStack.pushPose();
        float scale = entity.getRenderScale();
        float yaw;
        float pitch;
        net.minecraft.world.phys.Vec3 vel = entity.getDeltaMovement();
        if (vel.lengthSqr() > 1.0e-6) {
            double horiz = Math.sqrt(vel.x * vel.x + vel.z * vel.z);
            yaw = (float) Math.toDegrees(Math.atan2(-vel.z, vel.x));
            pitch = (float) Math.toDegrees(Math.atan2(vel.y, horiz));
        } else {
            yaw = Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot()) - 90.0f;
            pitch = Mth.rotLerp(partialTick, entity.xRotO, entity.getXRot());
        }
        poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
        poseStack.mulPose(Axis.ZP.rotationDegrees(pitch));

        EnergyProjectileEntity.Kind kind = entity.getKind();
        if (kind == EnergyProjectileEntity.Kind.REPULSOR
                || kind == EnergyProjectileEntity.Kind.BEAM
                || kind == EnergyProjectileEntity.Kind.BOLT) {
            float halfLen = (kind == EnergyProjectileEntity.Kind.REPULSOR ? 0.85f : 0.65f) * scale;
            float coreRad = CORE_RADIUS * scale;
            float midRad = MID_RADIUS * scale;
            float outerRad = OUTER_RADIUS * scale;

            // Core is white-hot but tinted, so stacked additive layers keep the bolt's own (golden) hue.
            RendererHelper.drawEmissiveBox(poseStack, buffer, halfLen, coreRad, coreRad,
                    mixWhite(entity.getColor(), CORE_WHITE_MIX), 255, false);
            RendererHelper.drawEmissiveBox(poseStack, buffer, halfLen * 1.05f, midRad, midRad,
                    entity.getColor(), MID_ALPHA, false);
            RendererHelper.drawEmissiveBox(poseStack, buffer, halfLen * 1.12f, outerRad, outerRad,
                    entity.getColor(), OUTER_ALPHA, false);
        } else {
            float length = 0.22f * scale;
            float radius = 0.14f * scale;
            RendererHelper.drawEmissiveBox(poseStack, buffer, length * 0.65f, radius * 0.65f, radius * 0.65f,
                    0xFFFFFF, 245, false);
            RendererHelper.drawEmissiveBox(poseStack, buffer, length, radius, radius,
                    entity.getColor(), 190, true);
        }

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    @Nonnull
    @Override
    public ResourceLocation getTextureLocation(@Nonnull EnergyProjectileEntity entity) {
        return RendererHelper.WHITE_TEXTURE;
    }
}
