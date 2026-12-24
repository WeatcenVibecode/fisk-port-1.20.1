package com.fiskmods.heroes.client.suitdata.tree;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/** The coloured shapes of the original database screen, which were drawn with raw GL. */
public final class Shapes {
    private static final float HALF_W = 12, HALF_H = 13.856406f, QUARTER = 6.928203f;
    private static final float[][] CORNERS = {{0, -HALF_H}, {HALF_W, -QUARTER}, {HALF_W, QUARTER}, {0, HALF_H},
            {-HALF_W, QUARTER}, {-HALF_W, -QUARTER}};

    private Shapes() {}

    public static int blend(int from, int to, float t) {
        t = Mth.clamp(t, 0, 1);
        int red = (int) Mth.lerp(t, from >> 16 & 255, to >> 16 & 255);
        int green = (int) Mth.lerp(t, from >> 8 & 255, to >> 8 & 255);
        int blue = (int) Mth.lerp(t, from & 255, to & 255);
        return red << 16 | green << 8 | blue;
    }

    /** The original {@code FiskMath.curve}: eases in and out over 0..1. */
    public static float curve(float t) {
        t = Mth.clamp(t, 0, 1);
        return (float) (Math.sin(Math.PI * (t - 0.5)) + 1) / 2;
    }

    private static BufferBuilder begin(GuiGraphics graphics) {
        graphics.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        return buffer;
    }

    private static void end() {
        Tesselator.getInstance().end();
        RenderSystem.enableCull();
    }

    private static void vertex(BufferBuilder buffer, Matrix4f matrix, float x, float y, int colour, int alpha) {
        buffer.vertex(matrix, x, y, 0).color(colour >> 16 & 255, colour >> 8 & 255, colour & 255,
                Mth.clamp(alpha, 0, 255)).endVertex();
    }

    /** A hexagon standing on a point, shading from its rim to its middle. */
    public static void hexagon(GuiGraphics graphics, float scale, int rim, int middle, int rimAlpha, int middleAlpha) {
        BufferBuilder buffer = begin(graphics);
        Matrix4f matrix = graphics.pose().last().pose();
        for (int i = 0; i < 6; i++) {
            float[] a = CORNERS[i], b = CORNERS[(i + 1) % 6];
            vertex(buffer, matrix, a[0] * scale, a[1] * scale, rim, rimAlpha);
            vertex(buffer, matrix, 0, 0, middle, middleAlpha);
            vertex(buffer, matrix, b[0] * scale, b[1] * scale, rim, rimAlpha);
        }
        end();
    }

    public static void triangle(GuiGraphics graphics, int colour, int a0, int a1, float x0, float y0, float x1, float y1,
                                float x2, float y2) {
        BufferBuilder buffer = begin(graphics);
        Matrix4f matrix = graphics.pose().last().pose();
        vertex(buffer, matrix, x0, y0, colour, a0);
        vertex(buffer, matrix, x1, y1, colour, a1);
        vertex(buffer, matrix, x2, y2, colour, a1);
        end();
    }

    /** Four corners in turn, each with its own colour and opacity. */
    public static void quad(GuiGraphics graphics, float[] x, float[] y, int[] colour, int[] alpha) {
        BufferBuilder buffer = begin(graphics);
        Matrix4f matrix = graphics.pose().last().pose();
        for (int i : new int[]{0, 1, 2, 0, 2, 3}) {
            vertex(buffer, matrix, x[i], y[i], colour[i], alpha[i]);
        }
        end();
    }

    public static void line(GuiGraphics graphics, float x1, float y1, float x2, float y2, float width, int colour) {
        float dx = x2 - x1, dy = y2 - y1;
        float length = Mth.sqrt(dx * dx + dy * dy);
        if (length < 1.0e-3f) {
            return;
        }
        float nx = -dy / length * width / 2, ny = dx / length * width / 2;
        quad(graphics, new float[]{x1 + nx, x2 + nx, x2 - nx, x1 - nx}, new float[]{y1 + ny, y2 + ny, y2 - ny, y1 - ny},
                new int[]{colour, colour, colour, colour}, new int[]{255, 255, 255, 255});
    }
}
