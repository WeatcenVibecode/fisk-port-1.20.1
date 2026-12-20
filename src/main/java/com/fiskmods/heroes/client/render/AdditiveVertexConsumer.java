package com.fiskmods.heroes.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/**
 * {@link RenderType#eyes} blends additively as {@code (ONE, ONE)} and therefore ignores vertex alpha, so the
 * {@code opacity}/fade of every glowing ("lights") layer had no effect (invisible or fading suits kept fully bright
 * lights). This wrapper bakes the alpha into the colour instead: {@code rgb *= a; a = 1}.
 */
public final class AdditiveVertexConsumer implements VertexConsumer {
    private final VertexConsumer delegate;

    private AdditiveVertexConsumer(VertexConsumer delegate) {
        this.delegate = delegate;
    }

    /** Additive glow buffer for {@code texture} whose vertex alpha acts as intensity. */
    public static VertexConsumer of(MultiBufferSource buffers, ResourceLocation texture) {
        return new AdditiveVertexConsumer(buffers.getBuffer(RenderType.eyes(texture)));
    }

    /** Colour channels (0-255) scaled by alpha (0-255); the resulting vertex alpha is always opaque. */
    public static int premultiply(int channel, int alpha) {
        return Math.round(channel * (Math.max(0, Math.min(255, alpha)) / 255.0f));
    }

    @Override
    public VertexConsumer vertex(double x, double y, double z) {
        delegate.vertex(x, y, z);
        return this;
    }

    @Override
    public VertexConsumer color(int r, int g, int b, int a) {
        delegate.color(premultiply(r, a), premultiply(g, a), premultiply(b, a), 255);
        return this;
    }

    @Override
    public VertexConsumer uv(float u, float v) {
        delegate.uv(u, v);
        return this;
    }

    @Override
    public VertexConsumer overlayCoords(int u, int v) {
        delegate.overlayCoords(u, v);
        return this;
    }

    @Override
    public VertexConsumer uv2(int u, int v) {
        delegate.uv2(u, v);
        return this;
    }

    @Override
    public VertexConsumer normal(float x, float y, float z) {
        delegate.normal(x, y, z);
        return this;
    }

    @Override
    public void endVertex() {
        delegate.endVertex();
    }

    @Override
    public void defaultColor(int r, int g, int b, int a) {
        delegate.defaultColor(premultiply(r, a), premultiply(g, a), premultiply(b, a), 255);
    }

    @Override
    public void unsetDefaultColor() {
        delegate.unsetDefaultColor();
    }
}
