package com.fiskmods.heroes.client.render.weapon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * The hand built disc and straps of the original {@code ModelCapsShield}: its constructor's vertex lists, in the
 * model's own units. Triangles are emitted as quads with the last corner repeated.
 */
final class CapsShieldShape {
    private static final float TEXTURE_SIZE = 32;
    static final CapsShieldShape INSTANCE = new CapsShieldShape();

    /** {@code ModelCapsShield.shape}: the disc, drawn 3.0875 times larger than its vertices. */
    final List<float[][]> disc = new ArrayList<>();
    /** {@code ModelCapsShield.straps}. */
    final List<float[][]> straps = new ArrayList<>();

    private final List<float[]> open = new ArrayList<>();

    private CapsShieldShape() {
        buildDisc();
        buildStraps();
    }

    private void vertex(Vec3 v, double u, double t) {
        open.add(new float[]{(float) v.x, (float) v.y, (float) v.z, (float) u / TEXTURE_SIZE, (float) t / TEXTURE_SIZE});
    }

    private void vertex(double x, double y, double z, double u, double t) {
        vertex(new Vec3(x, y, z), u, t);
    }

    private void build(List<float[][]> into) {
        float[][] face = new float[4][];
        for (int i = 0; i < 4; i++) {
            face[i] = open.get(Math.min(i, open.size() - 1));
        }
        into.add(face);
        open.clear();
    }

    /** {@code ShapeRenderer.mirrorFace}: the winding the other way round. */
    private void mirrorFace() {
        int other = open.size() == 3 ? 2 : open.size() - 2;
        float[] first = open.get(0);
        open.set(0, open.get(other));
        open.set(other, first);
    }

    private static Vec3 rotateY(Vec3 v, double angle) {
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        return new Vec3(v.x * cos + v.z * sin, v.y, v.z * cos - v.x * sin);
    }

    private static Vec3 rotateZ(Vec3 v, double angle) {
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        return new Vec3(v.x * cos + v.y * sin, v.y * cos - v.x * sin, v.z);
    }

    private static double radians(double degrees) {
        return Math.toRadians(degrees);
    }

    private void buildDisc() {
        float length = 0.88593745f;
        float res = 0.59259266f;
        float thickness = 0.033749998f;
        float angle = 72;
        Vec3 vec0 = new Vec3(0.33749998f, -0.4f - thickness, 0);
        float minU = 4;
        float minV = 16;

        // The star, its front face first
        for (int i = 0; i < 5; i++) {
            Vec3 tip = rotateY(new Vec3(length, vec0.y + thickness / 4 * 3, 0), radians(angle * i - 90));
            Vec3 a = rotateY(vec0, radians(angle * (i - 0.5f) - 90));
            Vec3 b = rotateY(vec0, radians(angle * (i + 0.5f) - 90));
            star(a, res, minU, minV);
            vertex(0, vec0.y, 0, minU, minV + 0.5f);
            star(b, res, minU, minV);
            build(disc);
            star(tip, res, minU, minV);
            star(a, res, minU, minV);
            star(b, res, minU, minV);
            build(disc);
        }

        for (int i = 0; i < 5; i++) {
            Vec3 tip = rotateY(new Vec3(length, vec0.y + thickness / 4 * 3, 0), radians(angle * i - 90));
            Vec3 a = rotateY(vec0, radians(angle * (i - 0.5f) - 90));
            Vec3 b = rotateY(vec0, radians(angle * (i + 0.5f) - 90));
            Vec3 tipTop = tip.add(0, thickness / 2, 0);
            star(tipTop, res, minU, minV);
            vertex(a.add(0, thickness, 0), a.x * res * 8 + minU, -a.z * res * 8 + minV + 0.5);
            star(a, res, minU, minV);
            star(tip, res, minU, minV);
            build(disc);
            star(b, res, minU, minV);
            vertex(b.add(0, thickness, 0), b.x * res * 8 + minU, -b.z * res * 8 + minV + 0.5);
            star(tipTop, res, minU, minV);
            star(tip, res, minU, minV);
            build(disc);
        }

        // The front and back of the plate
        Vec3 rim = new Vec3(0.9f, -0.4f, 0);
        angle = 7.5f;
        thickness = 0.5f;
        res = 0.5f;
        float f = thickness / 2;

        for (int i = 0; i < 48; i++) {
            Vec3 a = rotateY(rim, radians(angle * i - 90));
            Vec3 b = rotateY(rim, radians(angle * (i + 1) - 90));
            minU = 12;
            minV = 16;
            vertex(a, a.x * res * 8 + minU, -a.z * res * 8 + minV);
            vertex(0, -0.4f, 0, minU, minV);
            vertex(b, b.x * res * 8 + minU, -b.z * res * 8 + minV);
            build(disc);
            minU = 20;
            vertex(a.add(0, f, 0), -a.x * res * 8 + minU, -a.z * res * 8 + minV);
            vertex(b.add(0, f, 0), -b.x * res * 8 + minU, -b.z * res * 8 + minV);
            vertex(new Vec3(0, -0.4f + f, 0), minU, minV);
            build(disc);
        }

        // The domed rim, both sides
        float texW = 24;
        float texH = 6;
        for (int i = 0; i < 48; i++) {
            double a0 = radians(angle * i - 90);
            double a1 = radians(angle * (i + 1) - 90);
            Vec3 from = rotateY(rim.add(0, f, 0), a0);
            Vec3 to = rotateY(rim.add(0, f, 0), a1);
            float u0 = texW * i / 48;
            float u1 = texW * (i + 1) / 48;
            float texY = 1;
            float v = 6;

            for (int j = 1; j <= 6; j++) {
                float f1 = j / 6.0f;
                vertex(from, u0, v + texY * texH);
                vertex(to, u1, v + texY * texH);
                texY -= (j + 1) / 6.0f - f1;
                Vec3 next = new Vec3(0.9f + Math.sin(f1) * 1.5 / 0.9f, -0.4f + f1 * f + f, 0);
                to = rotateY(next, a1);
                from = rotateY(next, a0);
                vertex(to, u1, v + texY * texH);
                vertex(from, u0, v + texY * texH);
                mirrorFace();
                build(disc);
            }

            from = rotateY(rim, a0);
            to = rotateY(rim, a1);
            texY = 1;
            v = 0;

            for (int j = 1; j <= 6; j++) {
                float f1 = j / 6.0f;
                vertex(from, u0, v + texY * texH);
                vertex(to, u1, v + texY * texH);
                texY -= (j + 1) / 6.0f - f1;
                Vec3 next = new Vec3(0.9f + Math.sin(f1) * 1.5 / 0.9f, -0.4f + f1 * thickness, 0);
                to = rotateY(next, a1);
                from = rotateY(next, a0);
                vertex(to, u1, v + texY * texH);
                vertex(from, u0, v + texY * texH);
                build(disc);
            }
        }
    }

    private void star(Vec3 v, float res, float minU, float minV) {
        vertex(v, v.x * res * 8 + minU, -v.z * res * 8 + minV + 0.5);
    }

    private void buildStraps() {
        float edg = 7;
        float w = 4.5f;
        float indent = 0.1396f;
        float yOff = 0.3f;
        float minU = 0;
        float minV = 20.5f;
        float maxU = 1;
        float maxV = minV + w;

        for (int i = 0; i < 2; i++) {
            for (int j = 0; j < 2; j++) {
                float rot = (float) Math.toRadians(90 + (j * 2 - 1) * 40 + i * 180);
                float x = edg * Mth.sin(rot);
                float y = edg * Mth.cos(rot);
                rot++; // the original increments the angle by a radian before using it
                vertex(rotateY(rotateZ(new Vec3(w, 0, -0.5), indent), rot).add(x, yOff, y), minU, minV);
                vertex(rotateY(new Vec3(0, 0, -0.5), rot).add(x, yOff, y), minU, maxV);
                vertex(rotateY(new Vec3(0, 0, 0.5), rot).add(x, yOff, y), maxU, maxV);
                vertex(rotateY(rotateZ(new Vec3(w, 0, 0.5), indent), rot).add(x, yOff, y), maxU, minV);
                build(straps);
            }
        }

        float x = -2.625f;
        yOff = -0.37f;
        minU = 1;
        maxU = 5;
        minV = 20;
        maxV = 21;
        w = 2;
        for (int side = 0; side < 2; side++) {
            vertex(x, yOff, w, minU, minV);
            vertex(x + 1, yOff, w, minU, maxV);
            vertex(x + 1, yOff, -w, maxU, maxV);
            vertex(x, yOff, -w, maxU, minV);
            build(straps);
            x = -x - 1;
        }
    }

    /** {@code DrawnShape.draw} at {@code scale} blocks per model unit. */
    static void render(List<float[][]> faces, PoseStack pose, VertexConsumer buffer, float scale, int light) {
        Matrix4f matrix = pose.last().pose();
        Matrix3f normals = pose.last().normal();
        for (float[][] face : faces) {
            Vector3f a = new Vector3f(face[2][0] - face[1][0], face[2][1] - face[1][1], face[2][2] - face[1][2]);
            Vector3f b = new Vector3f(face[0][0] - face[1][0], face[0][1] - face[1][1], face[0][2] - face[1][2]);
            Vector3f normal = a.cross(b).normalize();
            if (!normal.isFinite()) {
                normal.set(0, 1, 0);
            }
            normals.transform(normal);
            for (float[] v : face) {
                buffer.vertex(matrix, v[0] * scale, v[1] * scale, v[2] * scale)
                        .color(255, 255, 255, 255)
                        .uv(v[3], v[4])
                        .overlayCoords(OverlayTexture.NO_OVERLAY)
                        .uv2(light)
                        .normal(normal.x(), normal.y(), normal.z())
                        .endVertex();
            }
        }
    }
}
