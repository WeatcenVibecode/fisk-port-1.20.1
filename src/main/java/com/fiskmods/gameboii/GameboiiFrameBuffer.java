package com.fiskmods.gameboii;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Headless 2D virtual framebuffer (240x160) supporting both pixel buffers and textured sprite/text draw commands.
 */
public final class GameboiiFrameBuffer {
    public static final int WIDTH = 240;
    public static final int HEIGHT = 160;

    public record SpriteDraw(
            String texturePath,
            int dx, int dy, int dw, int dh,
            int u, int v, int uw, int vh,
            int texWidth, int texHeight
    ) {}

    public record TextDraw(String text, int x, int y, int argb, boolean centered) {}

    public record RectDraw(int x, int y, int w, int h, int argb) {}

    private final int[] pixels = new int[WIDTH * HEIGHT];
    private final List<RectDraw> rects = new ArrayList<>();
    private final List<SpriteDraw> sprites = new ArrayList<>();
    private final List<TextDraw> texts = new ArrayList<>();

    public void clear(int argb) {
        Arrays.fill(pixels, argb);
        rects.clear();
        sprites.clear();
        texts.clear();
    }

    public void fillRect(int x, int y, int w, int h, int argb) {
        rects.add(new RectDraw(x, y, w, h, argb));
        int x0 = Math.max(0, x);
        int y0 = Math.max(0, y);
        int x1 = Math.min(WIDTH, x + w);
        int y1 = Math.min(HEIGHT, y + h);
        for (int py = y0; py < y1; py++) {
            int row = py * WIDTH;
            for (int px = x0; px < x1; px++) {
                pixels[row + px] = argb;
            }
        }
    }

    public void drawSprite(
            String texturePath,
            int dx, int dy, int dw, int dh,
            int u, int v, int uw, int vh,
            int texWidth, int texHeight
    ) {
        sprites.add(new SpriteDraw(texturePath, dx, dy, dw, dh, u, v, uw, vh, texWidth, texHeight));
    }

    public void drawText(String text, int x, int y, int argb, boolean centered) {
        texts.add(new TextDraw(text, x, y, argb, centered));
    }

    public int getPixel(int x, int y) {
        if (x < 0 || x >= WIDTH || y < 0 || y >= HEIGHT) {
            return 0;
        }
        return pixels[y * WIDTH + x];
    }

    public int[] getPixels() {
        return pixels;
    }

    public List<RectDraw> getRects() {
        return Collections.unmodifiableList(rects);
    }

    public List<SpriteDraw> getSprites() {
        return Collections.unmodifiableList(sprites);
    }

    public List<TextDraw> getTexts() {
        return Collections.unmodifiableList(texts);
    }
}
