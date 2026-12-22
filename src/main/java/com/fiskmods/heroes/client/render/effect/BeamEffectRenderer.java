package com.fiskmods.heroes.client.render.effect;

import net.minecraft.client.Minecraft;
import com.fiskmods.heroes.common.combat.BlastEffect;
import com.fiskmods.heroes.client.model.BeamModelDefinition;
import com.fiskmods.heroes.client.model.RenderAssetsRegistry;
import com.fiskmods.heroes.client.model.ShapeModelDefinition;
import com.fiskmods.heroes.client.pack.HeroRenderer;
import com.fiskmods.heroes.client.pack.RenderEntityProxy;
import com.fiskmods.heroes.client.pack.RenderScriptObjects;
import com.fiskmods.heroes.client.render.LegacyBeamRenderer;
import com.fiskmods.heroes.common.hook.MixinHooks;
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
import net.minecraft.util.Mth;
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
        // Original EffectBeam draws while the modifier's interpolation timer is above zero, so beams fade in and out.
        float energyProj = data.getFloat("fiskheroes:energy_projection_timer");
        float chargedBeam = data.getFloat("fiskheroes:beam_shooting_timer");
        float heatVision = data.getFloat("fiskheroes:heat_vision_timer");
        float charge = data.getFloat("fiskheroes:beam_charge");
        boolean charging = data.getBoolean("fiskheroes:beam_charging");
        boolean shooting = data.getBoolean("fiskheroes:beam_shooting");
        boolean showChargeRing = charging && !shooting && charge > 0.01f && charge < 1.0f;
        // Original: the charge drains over cooldownTime after firing; the key works again only at zero
        boolean showCooldownRing = !charging && chargedBeam <= 0.0f && charge > 0.01f
                && heroRenderer.findProperty("fiskheroes:charged_beam") != null;

        renderBlast(poseStack, buffers, model, heroRenderer, entity, data, entityProxy, isFirstPersonArm, timeTicks);
        if (energyProj > 0.0f) {
            renderBoundBeamProperty(poseStack, buffers, model, entity, heroRenderer.findProperty("fiskheroes:energy_projection"),
                    entityProxy, isFirstPersonArm, timeTicks, 24.0f, energyProj);
        }
        if (chargedBeam > 0.0f) {
            renderBoundBeamProperty(poseStack, buffers, model, entity, heroRenderer.findProperty("fiskheroes:charged_beam"),
                    entityProxy, isFirstPersonArm, timeTicks, 32.0f, chargedBeam);
        }
        if (heatVision > 0.0f) {
            renderBoundBeamProperty(poseStack, buffers, model, entity, heroRenderer.findProperty("fiskheroes:heat_vision"),
                    entityProxy, isFirstPersonArm, timeTicks, 28.0f, heatVision);
        }
        // Render translucent radial charge ring (fills 0->1) or cooldown ring (drains 1->0) in both 1st and 3rd person
        if (showChargeRing) {
            renderChargedBeamRing(poseStack, buffers, model, heroRenderer.findProperty("fiskheroes:charged_beam"), isFirstPersonArm, charge, false);
        } else if (showCooldownRing) {
            renderChargedBeamRing(poseStack, buffers, model, heroRenderer.findProperty("fiskheroes:charged_beam"), isFirstPersonArm, charge, true);
        }
    }

    /** Original {@code RenderBlastEffect}: the bound beam to the point hit, swelling and fading over seven ticks. */
    private static void renderBlast(PoseStack poseStack, MultiBufferSource buffers, @Nullable HumanoidModel<?> model,
                                    HeroRenderer heroRenderer, @Nullable LivingEntity entity, IHeroData data,
                                    RenderEntityProxy entityProxy, boolean isFirstPersonArm, float timeTicks) {
        String[] blast = data.getAll().get(BlastEffect.KEY) instanceof String text ? text.split(";") : new String[0];
        if (entity == null || blast.length != 5) {
            return;
        }
        float age = entity.level().getGameTime() - Long.parseLong(blast[4]) + Minecraft.getInstance().getFrameTime();
        if (age < 0 || age >= BlastEffect.TICKS) {
            return;
        }
        Vec3 target = new Vec3(Double.parseDouble(blast[1]), Double.parseDouble(blast[2]), Double.parseDouble(blast[3]));
        renderBoundBeamProperty(poseStack, buffers, model, entity, heroRenderer.findProperty(blast[0]), entityProxy,
                isFirstPersonArm, timeTicks, 48.0f, Mth.sin((float) Math.PI * age / BlastEffect.TICKS), target);
    }

    /**
     * Port of the original {@code EffectBeam.renderBeams}: in first person every constellation entry starts at its
     * ({@code firstPerson}) offset in camera space and runs straight ahead; in third person it starts at the offset in its
     * anchor bone and all entries converge on the aim point.
     */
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
            float alpha
    ) {
        renderBoundBeamProperty(poseStack, buffers, model, entity, prop, entityProxy, isFirstPersonArm, timeTicks,
                beamLength, alpha, null);
    }

    /** As above, towards a fixed point of the world if one is given. */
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
            float alpha,
            @Nullable Vec3 target
    ) {
        if (prop == null || prop.constellation == null || !prop.isConditionMet(entityProxy)) {
            return;
        }
        BeamModelDefinition beamDef = prop.beamRenderer != null ? prop.beamRenderer.definition : null;
        if (beamDef == null) {
            return;
        }
        int rgb = prop.color.rgb;
        String defaultAnchor = prop.anchor.bone;
        float scale = entity != null ? MixinHooks.getScale(entity) : 1.0f;

        float effectiveLength = beamLength;
        Vec3 worldDir = null;
        if (entity != null && entity.level() != null) {
            Vec3 eye = entity.getEyePosition();
            net.minecraft.world.phys.HitResult hit = entity.pick(beamLength, 0.0f, false);
            if (hit != null && hit.getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
                effectiveLength = (float) Math.max(0.5, Math.min(beamLength, eye.distanceTo(hit.getLocation())));
            }
            worldDir = entity.getLookAngle().normalize();
            if (target != null) {
                Vec3 to = target.subtract(eye);
                effectiveLength = (float) Math.max(0.5, to.length());
                worldDir = to.normalize();
            }
        }

        // Convert the world look direction (yaw and pitch) into entity model space (-Z forward, -Y up, -X right)
        Vec3 modelDir = new Vec3(0.0, 0.0, -1.0);
        if (!isFirstPersonArm && worldDir != null) {
            double bodyRad = Math.toRadians(entity.yBodyRot);
            double sin = Math.sin(bodyRad);
            double cos = Math.cos(bodyRad);
            modelDir = new Vec3(
                    worldDir.x * cos + worldDir.z * sin,
                    -worldDir.y,
                    worldDir.x * sin - worldDir.z * cos).normalize();
        }
        Vec3 aim = new Vec3(0.0, -0.05, 0.0).add(modelDir.scale(effectiveLength / scale));

        int index = 0;
        for (Map<String, Object> entry : prop.constellation.beams) {
            String anchor = entry.get("anchor") instanceof String s ? s : defaultAnchor;
            double[] off = EffectRenderUtil.toDoubleTriple(entry.get(isFirstPersonArm && entry.containsKey("firstPerson") ? "firstPerson" : "offset"), 0.0);
            double[] size = EffectRenderUtil.toDoubleTriple(entry.get("size"), 1.0);
            long seed = (entity != null ? entity.getId() * 31L : 0L) + 1013L * ++index;

            Vec3 from;
            Vec3 to;
            if (isFirstPersonArm) {
                // 1.7.10: src = (x, -y, -z) * scale in a +Z-forward frame whose +X is the player's left
                from = new Vec3(-off[0], -off[1], off[2]).scale(scale / 16.0);
                to = new Vec3(0.0, 0.0, -effectiveLength);
            } else {
                org.joml.Vector3f origin = new org.joml.Vector3f((float) off[0] / 16.0f, (float) off[1] / 16.0f, (float) off[2] / 16.0f);
                if (model != null) {
                    ModelPart part = EffectRenderUtil.resolveAnchorPart(model, anchor);
                    if (part != null) {
                        PoseStack temp = new PoseStack();
                        part.translateAndRotate(temp);
                        temp.last().pose().transformPosition(origin);
                    }
                }
                from = new Vec3(origin.x, origin.y, origin.z);
                to = aim;
            }
            // In third person the pose stack already carries the entity scale
            float pixel = isFirstPersonArm ? scale / 16.0f : 1.0f / 16.0f;
            LegacyBeamRenderer.render(poseStack, buffers, beamDef, rgb, (float) size[0], (float) size[1], from, to, alpha,
                    timeTicks, seed, pixel);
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

    /**
     * Original {@code HeroEffectLines}: every line of the bound shape is drawn with the effect's beam renderer (heat vision
     * beam if none), growing from its start with the effect progress.
     */
    public static void renderShapeLinesEffect(
            PoseStack poseStack,
            MultiBufferSource buffers,
            RenderScriptObjects.EffectDrawCall call,
            float time,
            float alpha
    ) {
        if (call.shape() == null) return;
        BeamModelDefinition def = call.beamRenderer() != null ? call.beamRenderer().definition : null;
        if (def == null) {
            def = RenderAssetsRegistry.getBeam("fiskheroes:heat_vision");
        }
        float prog = (float) Math.max(0.0, Math.min(1.0, call.progress()));
        if (def == null || prog <= 0.0f) return;
        int rgb = call.colorRgb();
        long seed = 7919L;

        if (call.shape().definition != null) {
            shapeLines(poseStack, buffers, call.shape().definition, def, rgb, prog, alpha, time, seed);
        }

        for (Map<String, Object> bound : call.shape().boundLines) {
            double[] start = EffectRenderUtil.toDoubleTriple(bound.get("start"), 0.0);
            double[] end = EffectRenderUtil.toDoubleTriple(bound.get("end"), 0.0);
            double[] size = EffectRenderUtil.toDoubleTriple(bound.get("size"), 1.0);
            line(poseStack, buffers, def, rgb, new Vec3(start[0], start[1], start[2]), new Vec3(end[0], end[1], end[2]),
                    (float) size[0], (float) size[1], prog, alpha, time, ++seed);
        }
    }

    /**
     * Original {@code ShapeFormatLines} and {@code ShapeFormatCircles}: coordinates in pixels. {@code progress} morphs the
     * shape out of a ring rather than shortening its lines; rings spin and bob with time.
     */
    private static void shapeLines(PoseStack poseStack, MultiBufferSource buffers, ShapeModelDefinition shape,
                                   BeamModelDefinition def, int rgb, float progress, float alpha, float time, long seed) {
        boolean isLines = "LINES".equalsIgnoreCase(shape.getDataFormat());
        int index = 0;
        for (ShapeModelDefinition.ShapeEntry entry : shape.getShapes()) {
            if (isLines) {
                float[] pts = entry.points();
                float spread = progress / 2.0f;
                float f = (float) (pts.length * 360 / Math.PI);
                Vec3 prev = null;
                for (int j = 0; j < pts.length - 2; j += 3, index++) {
                    float sx = Mth.sin(index * f) * spread;
                    float sy = Mth.cos(index * f) * spread;
                    Vec3 curr = new Vec3(sx + (pts[j] - sx) * progress, sy + (pts[j + 1] - sy) * progress, pts[j + 2] * progress);
                    if (prev != null) {
                        line(poseStack, buffers, def, rgb, prev, curr, entry.sizeX(), entry.sizeY(), 1.0f, alpha, time,
                                seed += 35160L);
                    }
                    prev = curr;
                }
                continue;
            }
            int sides = entry.sides();
            if (sides > 0) {
                float spin = entry.spin() != null ? entry.spin() : Mth.sin(1 + index);
                float step = (float) Math.toRadians(shape.getMaxAngle() / sides) * progress;
                Vec3 point = new Vec3(0.0, Mth.sin((time + index) / 5.0f) / 30.0f, entry.radius())
                        .xRot((float) Math.toRadians(entry.rotX()))
                        .yRot((float) Math.toRadians(entry.rotY()) * progress + Mth.sin(1 + index) * 3.14f * (1.0f - progress)
                                - spin * time / 20.0f)
                        // The original rotates by the third angle around X again
                        .xRot((float) Math.toRadians(entry.rotZ()));
                for (int j = 0; j < sides; j++) {
                    Vec3 next = point.yRot(step);
                    line(poseStack, buffers, def, rgb, point, next, entry.sizeX(), entry.sizeY(), 1.0f, alpha, time,
                            seed += 35160L);
                    point = next;
                }
            }
            index++;
        }
    }

    private static void line(PoseStack poseStack, MultiBufferSource buffers, BeamModelDefinition def, int rgb, Vec3 from, Vec3 to,
                             float width, float height, float progress, float alpha, float time, long seed) {
        Vec3 a = from.scale(1.0 / 16.0);
        Vec3 b = a.add(to.scale(1.0 / 16.0).subtract(a).scale(progress));
        // Original HeroEffectLines passes scale / 16 for the widths (positions use scale): lines are 16x thinner than beams
        LegacyBeamRenderer.render(poseStack, buffers, def, rgb, width, height, a, b, alpha, time, seed, 1.0f / 256.0f);
    }
}
