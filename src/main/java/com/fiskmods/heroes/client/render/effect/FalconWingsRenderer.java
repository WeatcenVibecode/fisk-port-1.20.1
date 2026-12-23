package com.fiskmods.heroes.client.render.effect;

import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import javax.annotation.Nullable;

/**
 * Original {@code HeroEffectWings} with {@code ModelFalconWings} and {@code DefaultWingAnimation}: eight hinged pieces a
 * side, each with a lower panel. Side 0 is the right wing.
 */
public final class FalconWingsRenderer {
    private static final float PI = (float) Math.PI;

    /** One hinged quad from (0, y0) to (width, y0 + 4), in model pixels. */
    private static final class Piece {
        float px, py, pz, rx, ry, rz;
        float width, y0, u0, u1, v;
        Piece panel, next;
    }

    private static final class Wing {
        float flexY, flexZ, rotX, rotY, rotZ;
    }

    private FalconWingsRenderer() {}

    public static void render(PoseStack pose, MultiBufferSource buffers, int light, ResourceLocation texture,
                              @Nullable ResourceLocation lights, LivingEntity entity, float wings, float shield,
                              float alpha) {
        Piece[][] model = build();
        float scale = 1.0f + wings * 0.5f;
        animate(model, entity, wings, shield);
        // Left first, as the original did
        for (int side = 1; side >= 0; side--) {
            float s = side == 0 ? Math.max(scale, 1.0f + shield * 0.5f) : scale;
            Piece root = model[side][0];
            pose.pushPose();
            pose.translate(root.px / 16.0f, root.py / 16.0f, root.pz / 16.0f);
            pose.scale(s, s, s);
            pose.translate(-root.px / 16.0f, -root.py / 16.0f, -root.pz / 16.0f);
            draw(pose, buffers.getBuffer(RenderType.entityTranslucent(texture)), root, light, alpha);
            if (lights != null) {
                draw(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(lights)), root, 0xF000F0, alpha);
            }
            pose.popPose();
        }
    }

    /**
     * Original {@code HeroEffectWings.renderFirstPerson}: the right wing beside the first-person arm, which wraps in front
     * as the shield. Drawn in the space of the arm pass.
     */
    public static void renderFirstPerson(PoseStack pose, MultiBufferSource buffers, int light, ResourceLocation texture,
                                         @Nullable ResourceLocation lights, float shield, float alpha,
                                         net.minecraft.client.model.geom.ModelPart rightArm) {
        Piece[] right = build()[0];
        Piece root = right[0];
        root.px += 12.0f;
        root.py -= 3.0f;
        root.pz += 2.0f;
        if (shield > 0.0f) {
            float open = curve(shield);
            float rest = 1.0f - open;
            for (Piece top : right) {
                for (Piece piece : new Piece[]{top, top.panel}) {
                    piece.rx *= rest;
                    piece.ry *= rest;
                    piece.rz *= rest;
                }
                top.panel.py += 4.0f * open;
            }
            root.rz += (open - open * open) * 3.0f;
            float[] turn = {0.0f, 0.0f, 0.0f, 0.1f, 0.3f, 0.2f, 0.1f, 0.1f};
            for (int seg = 3; seg < 8; seg++) {
                right[seg].ry -= turn[seg] * open;
            }
        }
        float scale = 1.0f + shield * 0.5f;
        pose.pushPose();
        rightArm.translateAndRotate(pose); // original: bipedRightArm.postRender
        pose.mulPose(Axis.ZP.rotationDegrees(-90.0f));
        pose.mulPose(Axis.XP.rotationDegrees(90.0f));
        pose.translate(root.px / 16.0f, root.py / 16.0f, root.pz / 16.0f);
        pose.scale(scale, scale, scale);
        pose.translate(-root.px / 16.0f, -root.py / 16.0f, -root.pz / 16.0f);
        draw(pose, buffers.getBuffer(RenderType.entityTranslucent(texture)), root, light, alpha);
        if (lights != null) {
            draw(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(lights)), root, 0xF000F0, alpha);
        }
        pose.popPose();
    }

    /** {@code [side][segment 0..7]}; the panel of a segment hangs off it. Angles and points of {@code resetAngles}. */
    private static Piece[][] build() {
        Piece[][] model = new Piece[2][8];
        for (int side = 0; side < 2; side++) {
            int i = side * 2 - 1;
            int prog = side == 0 ? 26 : 0;
            float[] fan = {PI / 2, PI / 5, 1.0821041f, 1.1693707f, 1.012291f, 1.1868238f, 1.2740904f, PI * 0.4f};
            for (int seg = 0; seg < 8; seg++) {
                int width = (seg != 0 && seg != 7 ? 3 : 4) * i;
                prog += width;
                Piece top = new Piece();
                top.width = width;
                top.y0 = seg == 0 ? -2.0f : 0.0f;
                top.u0 = prog - width;
                top.u1 = prog;
                top.v = 8 * side;
                Piece panel = new Piece();
                panel.width = -width;
                panel.u0 = prog;
                panel.u1 = prog - width;
                panel.v = 8 * side + 4;
                top.panel = panel;
                top.rz = fan[seg] * i;
                top.rx = -0.01f;
                panel.rx = 0.1f;
                if (seg > 0) {
                    top.px = panel.px = 3 * i;
                    model[side][seg - 1].next = top;
                }
                model[side][seg] = top;
            }
            Piece root = model[side][0];
            root.px = 2.0f * i;
            root.py = 2.0f;
            root.pz = 1.8f;
            root.panel.px = 4 * i;
            root.panel.py = -2.0f;
            model[side][1].px = 4 * i;
            model[side][1].py = -2.0f;
            model[side][7].panel.px += i;
        }
        return model;
    }

    private static void animate(Piece[][] model, LivingEntity entity, float wings, float shield) {
        if (entity instanceof Player) {
            Wing[] pair = pose(entity, wings);
            float unfold = wings * wings;
            for (int side = 0; side < 2; side++) {
                int i = side * 2 - 1;
                Wing w = pair[side];
                float flexY = w.flexY / 8.0f * 1.8f * unfold * i;
                float flexZ = w.flexZ / 8.0f * 1.8f;
                for (int seg = 0; seg < 8; seg++) {
                    Piece top = model[side][seg];
                    top.rx *= 1.0f - unfold;
                    top.rz *= 1.0f - unfold;
                    top.panel.py += 4.0f * unfold;
                    if (seg > 0) {
                        float prog = 1.0f - seg / 8.0f;
                        if (flexZ < 0.0f) {
                            top.px += Mth.sin(flexZ * PI) * 3.5f * prog * unfold * i;
                        }
                        prog = Mth.sin(prog * PI / 2.0f);
                        top.ry += flexY * prog;
                        top.rz += flexZ * prog * unfold * i;
                        top.rx += flexZ * prog * unfold * 0.04f;
                    }
                }
                Piece root = model[side][0];
                root.px += 1.5f * wings * i;
                root.py -= 1.5f * (1.0f - wings);
                root.pz += 1.5f * wings;
                root.rx = w.rotX * wings;
                root.ry = w.rotY * unfold * i;
                root.rz = Mth.lerp(wings, PI / 2, w.rotZ) * i;
            }
        }
        if (shield > 0.0f) {
            // The right wing wraps round to the front as a shield
            float t = curve(shield);
            float f = 1.0f - t;
            Piece[] right = model[0];
            for (int seg = 0; seg < 8; seg++) {
                right[seg].rz *= f;
                right[seg].rx *= f;
                right[seg].panel.rx *= f;
                right[seg].panel.py += ((seg == 0 ? 2 : 4) - right[seg].panel.py) * (1.0f - f);
            }
            Piece root = right[0];
            root.px -= 0.5f * t;
            root.py += 2.0f * t;
            root.pz += t;
            root.rz += 0.3f * t;
            root.rx -= 0.1f * t;
            root.ry += 0.1f * t + 0.8f * Mth.sin(t * PI);
            float[] turn = {0.0f, 1.2f, 1.1f, 0.4f, 0.3f, 0.1f, 0.1f, 0.1f};
            for (int seg = 1; seg < 8; seg++) {
                right[seg].ry -= turn[seg] * t;
            }
        }
    }

    /** Original {@code DefaultWingAnimation.apply}: gliding, diving and turning bend the wings. */
    private static Wing[] pose(LivingEntity entity, float timer) {
        float partial = Minecraft.getInstance().getFrameTime();
        Vec3 motion = new Vec3(entity.getX() - entity.xo, entity.getY() - entity.yo, entity.getZ() - entity.zo);
        float differential = Mth.lerp(partial, entity.yRotO - entity.yBodyRotO, entity.getYRot() - entity.yBodyRot) / 180.0f;
        float boost = 1.0f;
        float dive = 1.0f;
        float descent = 0.0f;
        float drag = 0.0f;
        float gliding = HeroDataProvider.get(entity)
                .map(data -> data.getFloat("fiskheroes:gliding_timer")).orElse(0.0f);
        if (gliding > 0.0f) {
            boost = Math.max(1.0f - timer, curve(gliding));
            drag = (float) Math.sqrt(motion.x * motion.x + motion.z * motion.z);
            drag = Mth.sqrt(curve(Math.min(drag / 2.0f, 1.0f)));
            int sign = motion.y < 0.0 ? -1 : 1;
            descent = Math.min(sign * (float) motion.y / 2.0f, 1.0f);
            descent = Mth.sqrt(curve(descent)) / 3.0f * sign;
        }
        if (motion.y < 0.0) {
            Vec3 direction = motion.normalize();
            dive -= (float) Math.pow(-direction.y, 1.5) * boost;
        }
        float swing = Mth.sin(Mth.sqrt(entity.getAttackAnim(partial)) * PI * 2.0f) * 0.18f;
        Wing[] pair = {new Wing(), new Wing()};
        for (int side = 0; side < 2; side++) {
            float turn = differential * (side == 0 ? -1.0f : 1.0f);
            Wing w = pair[side];
            w.rotX = Mth.lerp(boost, 0.2f + Math.abs(descent) * 0.8f, -0.2f);
            w.rotZ = 1.570796f * (1.0f - dive) - Mth.lerp(boost, 0.15f - descent * 0.9f, 0.4f);
            w.rotY = ((boost - 1.0f) * drag * 5.0f - 1.0f + turn * 2.0f) * 0.1f + (side == 0 ? swing : -swing);
            w.flexY = Mth.lerp(boost, 0.22222f + descent * 1.33333f + drag * 0.88888f, -0.333333f - turn * 0.88888f);
            w.flexZ = Mth.lerp(boost, Math.max(descent * 4.44444f, 0.0f) - 0.333333f, 0.444444f);
        }
        return pair;
    }

    private static float curve(float t) {
        return (Mth.sin((t * 2.0f - 1.0f) * PI / 2.0f) + 1.0f) / 2.0f;
    }

    private static void draw(PoseStack pose, VertexConsumer consumer, Piece piece, int light, float alpha) {
        pose.pushPose();
        pose.translate(piece.px / 16.0f, piece.py / 16.0f, piece.pz / 16.0f);
        pose.mulPose(Axis.ZP.rotation(piece.rz));
        pose.mulPose(Axis.YP.rotation(piece.ry));
        pose.mulPose(Axis.XP.rotation(piece.rx));
        Matrix4f matrix = pose.last().pose();
        Matrix3f normal = pose.last().normal();
        float x = piece.width / 16.0f;
        float y0 = piece.y0 / 16.0f;
        // The first upper piece starts two pixels higher; every piece is four pixels tall
        float y1 = (piece.y0 + 4.0f) / 16.0f;
        float u0 = piece.u0 / 32.0f;
        float u1 = piece.u1 / 32.0f;
        float top = piece.v / 16.0f;
        float bottom = (piece.v + 4.0f) / 16.0f;
        vertex(consumer, matrix, normal, 0.0f, y1, u0, bottom, light, alpha);
        vertex(consumer, matrix, normal, x, y1, u1, bottom, light, alpha);
        vertex(consumer, matrix, normal, x, y0, u1, top, light, alpha);
        vertex(consumer, matrix, normal, 0.0f, y0, u0, top, light, alpha);
        if (piece.panel != null) {
            draw(pose, consumer, piece.panel, light, alpha);
        }
        if (piece.next != null) {
            draw(pose, consumer, piece.next, light, alpha);
        }
        pose.popPose();
    }

    private static void vertex(VertexConsumer consumer, Matrix4f matrix, Matrix3f normal, float x, float y,
                               float u, float v, int light, float alpha) {
        consumer.vertex(matrix, x, y, 0.0f).color(1.0f, 1.0f, 1.0f, alpha).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(normal, 0.0f, 0.0f, 1.0f).endVertex();
    }
}
