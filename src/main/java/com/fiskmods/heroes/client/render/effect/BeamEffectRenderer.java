package com.fiskmods.heroes.client.render.effect;

import com.fiskmods.heroes.client.model.BeamModelDefinition;
import com.fiskmods.heroes.client.model.ShapeModelDefinition;
import com.fiskmods.heroes.client.pack.HeroRenderer;
import com.fiskmods.heroes.client.pack.RenderEntityProxy;
import com.fiskmods.heroes.client.pack.RenderScriptObjects;
import com.fiskmods.heroes.client.render.BeamTrailRenderer;
import com.fiskmods.heroes.client.render.FiskRenderTypes;
import com.fiskmods.heroes.common.data.IHeroData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import javax.annotation.Nullable;
import java.util.Map;

/**
 * Renders bound beams (energy_projection, charged_beam, heat_vision), radial charge/cooldown rings,
 * and shape/mandala energy line effects (corresponding to 1.7.10 HeroEffectBeam).
 */
public final class BeamEffectRenderer {
    private BeamEffectRenderer() {}

    public static void renderActiveBeams(
            PoseStack poseStack,
            MultiBufferSource buffers,
            @Nullable HumanoidModel<?> model,
            HeroRenderer heroRenderer,
            @Nullable LivingEntity entity,
            IHeroData data,
            RenderEntityProxy entityProxy,
            boolean isFirstPersonArm,
            float timeTicks
    ) {
        boolean energyProj = data.getBoolean("fiskheroes:energy_projection");
        boolean chargedBeam = data.getBoolean("fiskheroes:beam_shooting");
        boolean heatVision = data.getBoolean("fiskheroes:heat_vision");
        boolean charging = !chargedBeam && data.getBoolean("fiskheroes:beam_charging");
        float charge = charging ? (float) entityProxy.getInterpolatedData("fiskheroes:beam_charge") : 0.0f;
        if (charging && charge <= 0.01f) {
            charge = data.getFloat("fiskheroes:beam_charge");
        }
        int cdTicks = data.getInt("fiskheroes:cooldown");
        boolean coolingDown = !chargedBeam && !charging && cdTicks > 0;
        float cdProgress = coolingDown ? Math.max(0.0f, Math.min(1.0f, cdTicks / 40.0f)) : 0.0f;
        boolean showChargeRing = charging && charge > 0.01f;
        boolean showCooldownRing = coolingDown && cdProgress > 0.01f && heroRenderer.findProperty("fiskheroes:charged_beam") != null;
        if (!energyProj && !chargedBeam && !heatVision && !showChargeRing && !showCooldownRing) {
            return;
        }

        if (energyProj) {
            renderBoundBeamProperty(poseStack, buffers, model, entity, heroRenderer.findProperty("fiskheroes:energy_projection"), entityProxy, isFirstPersonArm, timeTicks, 24.0f, false, false);
        }
        if (chargedBeam) {
            renderBoundBeamProperty(poseStack, buffers, model, entity, heroRenderer.findProperty("fiskheroes:charged_beam"), entityProxy, isFirstPersonArm, timeTicks, 32.0f, true, false);
        }
        if (heatVision) {
            renderBoundBeamProperty(poseStack, buffers, model, entity, heroRenderer.findProperty("fiskheroes:heat_vision"), entityProxy, isFirstPersonArm, timeTicks, 28.0f, false, true);
        }
        // Render translucent radial charge ring (fills 0->1) or cooldown ring (drains 1->0) in both 1st and 3rd person
        if (showChargeRing) {
            renderChargedBeamRing(poseStack, buffers, model, heroRenderer.findProperty("fiskheroes:charged_beam"), isFirstPersonArm, charge, false);
        } else if (showCooldownRing) {
            renderChargedBeamRing(poseStack, buffers, model, heroRenderer.findProperty("fiskheroes:charged_beam"), isFirstPersonArm, cdProgress, true);
        }
    }

    private static void renderBoundBeamProperty(
            PoseStack poseStack,
            MultiBufferSource buffers,
            @Nullable HumanoidModel<?> model,
            @Nullable LivingEntity entity,
            @Nullable RenderScriptObjects.RenderProperty prop,
            RenderEntityProxy entityProxy,
            boolean isFirstPersonArm,
            float timeTicks,
            float beamLength,
            boolean isChargedBeam,
            boolean isHeatVision
    ) {
        if (prop == null || prop.constellation == null || !prop.isConditionMet(entityProxy)) {
            return;
        }
        BeamModelDefinition beamDef = prop.beamRenderer != null ? prop.beamRenderer.definition : null;
        int rgb = prop.color.rgb;
        String defaultAnchor = prop.anchor.bone;

        float effectiveLength = beamLength;
        Vec3 worldDir = null;
        if (entity != null && entity.level() != null) {
            Vec3 eye = entity.getEyePosition();
            Vec3 look = entity.getLookAngle().normalize();
            net.minecraft.world.phys.HitResult hit = entity.pick(beamLength, 0.0f, false);
            if (hit != null && hit.getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
                effectiveLength = (float) Math.max(0.5, Math.min(beamLength, eye.distanceTo(hit.getLocation())));
            }
            worldDir = look;
        }

        // Convert world look direction (both yaw AND pitch!) into entity model space
        // (where -Z is body forward, -Y is up, -X is body right).
        Vec3 modelDir = new Vec3(0.0, 0.0, -1.0);
        if (!isFirstPersonArm && entity != null && worldDir != null) {
            double bodyRad = Math.toRadians(entity.yBodyRot);
            double sin = Math.sin(bodyRad);
            double cos = Math.cos(bodyRad);
            // Rotate world (wx, wy, wz) into entity model space matching LivingEntityRenderer.setupRotations
            double mx = worldDir.x * cos + worldDir.z * sin;
            double my = -worldDir.y;
            double mz = worldDir.x * sin - worldDir.z * cos;
            modelDir = new Vec3(mx, my, mz).normalize();
        }
        Vec3 targetModelPos = modelDir.scale(effectiveLength);

        for (Map<String, Object> entry : prop.constellation.beams) {
            String anchor = entry.get("anchor") instanceof String s ? s : defaultAnchor;
            if (isFirstPersonArm && isHeatVision && "head".equals(anchor) && !entry.containsKey("firstPerson")) {
                continue;
            }
            double[] off = EffectRenderUtil.toDoubleTriple(entry.get(isFirstPersonArm && entry.containsKey("firstPerson") ? "firstPerson" : "offset"), 0.0);
            double[] size = EffectRenderUtil.toDoubleTriple(entry.get("size"), 1.5);

            if (isFirstPersonArm) {
                // First-person: match the visible raised hand/glyph center in view space (measured at NDC (±0.318, -0.259)
                // on autotest_12_mysterio_beam_fp.png) so hand beams shoot directly out of the palms instead of below screen.
                boolean multiBeam = prop.constellation.beams.size() > 1;
                boolean hasFpOverride = entry.containsKey("firstPerson");
                boolean isHandBeam = "rightArm".equals(anchor) || "leftArm".equals(anchor);
                float fx;
                float fy;
                float fz;
                if (hasFpOverride && isHandBeam && multiBeam) {
                    // Dual hand beams (e.g. Mysterio energy_projection): start directly at the center of each raised palm/glyph
                    fz = -0.58f;
                    fx = (float) (-Math.signum(off[0]) * 0.232);
                    fy = -0.105f;
                } else if (hasFpOverride) {
                    fz = (float) Math.min(-0.45, off[2] / 16.0);
                    fx = (float) (-off[0] / 16.0);
                    fy = (float) (-off[1] / 16.0) * 0.55f;
                } else {
                    fx = (float) (-off[0] / 16.0) * (multiBeam ? 1.15f : 1.0f);
                    fy = multiBeam ? (float) ((off[1] - 1.5) / 16.0) * 0.95f : (float) (off[1] / 16.0) * 0.12f - 0.18f;
                    fz = (float) Math.min(-0.45, off[2] / 16.0);
                }
                Vec3 from = new Vec3(fx, fy, fz);
                Vec3 to = new Vec3(0.0, 0.0, -effectiveLength);
                Vec3 dir = to.subtract(from);
                float len = (float) dir.length();
                if (len < 0.05f) continue;
                dir = dir.normalize();

                poseStack.pushPose();
                poseStack.translate(from.x, from.y, from.z);
                poseStack.mulPose(new org.joml.Quaternionf().rotationTo(0.0f, 0.0f, -1.0f, (float) dir.x, (float) dir.y, (float) dir.z));
                float fpScale = isChargedBeam && multiBeam ? 0.32f : 0.48f;
                BeamTrailRenderer.renderBeam(poseStack, buffers, beamDef, rgb, len, (float) size[0] * fpScale, (float) size[1] * fpScale, timeTicks);
                poseStack.popPose();
            } else {
                // Compute emitter origin in entity model space (without rotating the beam by arm/head tilt)
                float ex = (float) (-off[0] / 16.0);
                float ey = (float) (off[1] / 16.0);
                float ez = (float) (off[2] / 16.0);
                org.joml.Vector3f origin = new org.joml.Vector3f(ex, ey, ez);
                if (model != null) {
                    ModelPart part = EffectRenderUtil.resolveAnchorPart(model, anchor);
                    if (part != null) {
                        PoseStack temp = new PoseStack();
                        part.translateAndRotate(temp);
                        temp.last().pose().transformPosition(origin);
                    }
                }
                Vec3 from = new Vec3(origin.x, origin.y, origin.z);
                // Converge all emitters (e.g. Mysterio's 2 hands, MK85's 6 backpack fins) to the exact same aim point!
                Vec3 aimCenter = new Vec3(0.0, -0.05, 0.0).add(targetModelPos);
                Vec3 dir = aimCenter.subtract(from);
                float len = (float) dir.length();
                if (len < 0.05f) continue;
                dir = dir.normalize();

                poseStack.pushPose();
                poseStack.translate(from.x, from.y, from.z);
                poseStack.mulPose(new org.joml.Quaternionf().rotationTo(0.0f, 0.0f, -1.0f, (float) dir.x, (float) dir.y, (float) dir.z));
                float wScale = isChargedBeam && prop.constellation.beams.size() > 1 ? 0.55f : 1.0f;
                BeamTrailRenderer.renderBeam(poseStack, buffers, beamDef, rgb, len, (float) size[0] * wScale, (float) size[1] * wScale, timeTicks);
                poseStack.popPose();
            }
        }
    }

    /** Draws a translucent radial charge ring (fills 0->1) or cooldown ring (drains 1->0) in 1st and 3rd person. */
    private static void renderChargedBeamRing(
            PoseStack poseStack,
            MultiBufferSource buffers,
            @Nullable HumanoidModel<?> model,
            @Nullable RenderScriptObjects.RenderProperty prop,
            boolean isFirstPersonArm,
            float progress,
            boolean isCooldown
    ) {
        if (prop == null) {
            return;
        }
        int rgb = prop.color.rgb;
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        if (isCooldown) {
            // Soften tint slightly while draining on cooldown
            r = Math.round(r * 0.7f);
            g = Math.round(g * 0.7f);
            b = Math.round(b * 0.7f);
        }
        int a = Math.max(70, Math.min(210, Math.round((isCooldown ? 130f : 175f) * Math.min(1f, progress * 1.4f))));

        poseStack.pushPose();
        float innerR;
        float outerR;
        if (isFirstPersonArm) {
            // Diegetic crosshair ring in front of the camera
            poseStack.translate(0.0f, 0.0f, -1.55f);
            innerR = 0.095f;
            outerR = 0.145f;
        } else {
            if (model != null) {
                ModelPart part = EffectRenderUtil.resolveAnchorPart(model, prop.anchor.bone);
                if (part != null) {
                    part.translateAndRotate(poseStack);
                }
            }
            // Place clearly in front of the player's torso/head, facing forward along -Z
            poseStack.translate(0.0f, 0.12f, -0.45f);
            innerR = 0.30f;
            outerR = 0.48f;
        }
        VertexConsumer vc = buffers.getBuffer(FiskRenderTypes.beamCore(EffectRenderUtil.WHITE_TEX));
        Matrix4f mat = poseStack.last().pose();
        int segments = 32;
        int active = Math.max(1, Math.round(segments * Math.max(0f, Math.min(1f, progress))));
        for (int i = 0; i < active; i++) {
            double a0 = -Math.PI * 0.5 + (2.0 * Math.PI * i) / segments;
            double a1 = -Math.PI * 0.5 + (2.0 * Math.PI * (i + 1)) / segments;
            float x0i = (float) Math.cos(a0) * innerR, y0i = (float) Math.sin(a0) * innerR;
            float x0o = (float) Math.cos(a0) * outerR, y0o = (float) Math.sin(a0) * outerR;
            float x1i = (float) Math.cos(a1) * innerR, y1i = (float) Math.sin(a1) * innerR;
            float x1o = (float) Math.cos(a1) * outerR, y1o = (float) Math.sin(a1) * outerR;
            vc.vertex(mat, x0i, y0i, 0f).color(r, g, b, a).uv(0f, 0f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0xF000F0).normal(0f, 0f, 1f).endVertex();
            vc.vertex(mat, x0o, y0o, 0f).color(r, g, b, a).uv(0f, 1f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0xF000F0).normal(0f, 0f, 1f).endVertex();
            vc.vertex(mat, x1o, y1o, 0f).color(r, g, b, a).uv(1f, 1f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0xF000F0).normal(0f, 0f, 1f).endVertex();
            vc.vertex(mat, x1i, y1i, 0f).color(r, g, b, a).uv(1f, 0f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0xF000F0).normal(0f, 0f, 1f).endVertex();
        }
        poseStack.popPose();
    }

    public static void renderShapeLinesEffect(
            PoseStack poseStack,
            MultiBufferSource buffers,
            RenderScriptObjects.EffectDrawCall call,
            float alpha
    ) {
        if (call.shape() == null) return;
        VertexConsumer vc = buffers.getBuffer(FiskRenderTypes.beamCore(EffectRenderUtil.WHITE_TEX));
        Matrix4f mat = poseStack.last().pose();
        int rgb = call.colorRgb();
        float r = ((rgb >> 16) & 0xFF) / 255f;
        float g = ((rgb >> 8) & 0xFF) / 255f;
        float b = (rgb & 0xFF) / 255f;
        float lineAlpha = Math.min(alpha, 0.92f);
        float prog = (float) Math.max(0.0, Math.min(1.0, call.progress()));
        float maxScale = Math.max(0.5f, (float) Math.max(Math.abs(call.scaleX()), Math.abs(call.scaleY())));
        float thick = 0.012f / maxScale;

        if (call.shape().definition != null) {
            boolean isLines = "LINES".equalsIgnoreCase(call.shape().definition.getDataFormat());
            for (ShapeModelDefinition.ShapeEntry entry : call.shape().definition.getShapes()) {
                poseStack.pushPose();
                if (entry.rotX() != 0f) poseStack.mulPose(Axis.XP.rotationDegrees(entry.rotX()));
                if (entry.rotY() != 0f) poseStack.mulPose(Axis.YP.rotationDegrees(entry.rotY()));
                if (entry.rotZ() != 0f) poseStack.mulPose(Axis.ZP.rotationDegrees(entry.rotZ()));
                Matrix4f entryMat = poseStack.last().pose();

                float[] pts = entry.points();
                if ((isLines || (pts != null && pts.length >= 6)) && pts != null && pts.length >= 6) {
                    float unit = prog / 16.0f;
                    for (int i = 0; i <= pts.length - 6; i += 3) {
                        float x0 = pts[i] * unit;
                        float y0 = pts[i + 1] * unit;
                        float z0 = pts[i + 2] * unit;
                        float x1 = pts[i + 3] * unit;
                        float y1 = pts[i + 4] * unit;
                        float z1 = pts[i + 5] * unit;
                        drawShapeRibbonSegment(vc, entryMat, x0, y0, z0, x1, y1, z1, thick, r, g, b, alpha);
                    }
                } else if (entry.sides() >= 3 && entry.radius() > 0f) {
                    int sides = entry.sides();
                    float rad = entry.radius() * prog / 16.0f;
                    double maxRad = Math.toRadians(call.shape().definition.getMaxAngle());
                    for (int i = 0; i < sides; i++) {
                        double a0 = maxRad * i / sides;
                        double a1 = maxRad * (i + 1) / sides;
                        float x0 = (float) (Math.sin(a0) * rad);
                        float z0 = (float) (Math.cos(a0) * rad);
                        float x1 = (float) (Math.sin(a1) * rad);
                        float z1 = (float) (Math.cos(a1) * rad);
                        drawShapeRibbonSegment(vc, entryMat, x0, 0f, z0, x1, 0f, z1, thick, r, g, b, alpha);
                    }
                }
                poseStack.popPose();
            }
        }

        for (Map<String, Object> line : call.shape().boundLines) {
            double[] start = EffectRenderUtil.toDoubleTriple(line.get("start"), 0.0);
            double[] end = EffectRenderUtil.toDoubleTriple(line.get("end"), 0.0);
            double[] size = EffectRenderUtil.toDoubleTriple(line.get("size"), 1.0);
            float sx = (float) (-start[0] * prog / 16.0);
            float sy = (float) (start[1] * prog / 16.0);
            float sz = (float) (start[2] * prog / 16.0);
            float ex = (float) (-end[0] * prog / 16.0);
            float ey = (float) (end[1] * prog / 16.0);
            float ez = (float) (end[2] * prog / 16.0);
            float hw = (float) Math.max(0.005, (size[0] * 0.012 * prog) / maxScale);
            float hh = (float) Math.max(0.005, (size[1] * 0.012 * prog) / maxScale);
            float dx = ex - sx;
            float dz = ez - sz;
            float segLen = (float) Math.sqrt(dx * dx + dz * dz);
            float px = segLen > 1e-4f ? (-dz / segLen) * hw : hw;
            float pz = segLen > 1e-4f ? (dx / segLen) * hw : 0f;

            EffectRenderUtil.drawTexturedQuad(vc, mat, sx, sy - hh, sz, sx, sy + hh, sz, ex, ey + hh, ez, ex, ey - hh, ez,
                    0f, 0f, 1f, 1f, r, g, b, lineAlpha, 0xF000F0);
            EffectRenderUtil.drawTexturedQuad(vc, mat, sx - px, sy, sz - pz, sx + px, sy, sz + pz, ex + px, ey, ez + pz, ex - px, ey, ez - pz,
                    0f, 0f, 1f, 1f, r, g, b, lineAlpha, 0xF000F0);
        }
    }

    private static void drawShapeRibbonSegment(
            VertexConsumer vc,
            Matrix4f mat,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float thick,
            float r, float g, float b, float alpha
    ) {
        float dx = x1 - x0;
        float dz = z1 - z0;
        float segLen = (float) Math.sqrt(dx * dx + dz * dz);
        float px = segLen > 1e-4f ? (-dz / segLen) * thick : thick;
        float pz = segLen > 1e-4f ? (dx / segLen) * thick : 0f;

        EffectRenderUtil.drawTexturedQuad(vc, mat, x0, y0 - thick, z0, x0, y0 + thick, z0, x1, y1 + thick, z1, x1, y1 - thick, z1,
                0f, 0f, 1f, 1f, r, g, b, alpha, 0xF000F0);
        EffectRenderUtil.drawTexturedQuad(vc, mat, x1, y1 - thick, z1, x1, y1 + thick, z1, x0, y0 + thick, z0, x0, y0 - thick, z0,
                0f, 0f, 1f, 1f, r, g, b, alpha, 0xF000F0);
        EffectRenderUtil.drawTexturedQuad(vc, mat, x0 - px, y0, z0 - pz, x0 + px, y0, z0 + pz, x1 + px, y1, z1 + pz, x1 - px, y1, z1 - pz,
                0f, 0f, 1f, 1f, r, g, b, alpha, 0xF000F0);
        EffectRenderUtil.drawTexturedQuad(vc, mat, x1 - px, y1, z1 - pz, x1 + px, y1, z1 + pz, x0 + px, y0, z0 + pz, x0 - px, y0, z0 - pz,
                0f, 0f, 1f, 1f, r, g, b, alpha, 0xF000F0);
    }
}
