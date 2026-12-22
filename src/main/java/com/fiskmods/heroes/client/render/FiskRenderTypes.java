package com.fiskmods.heroes.client.render;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;
import java.util.OptionalDouble;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Custom {@link RenderType}s for FiskHeroes beams, energy rings, and projectiles.
 * Crucially uses {@code COLOR_WRITE} (depth write OFF) so translucent emissive beams
 * never punch holes in water, glass, or the player's own armor rendered behind them.
 */
public final class FiskRenderTypes extends RenderType {
    private static final Map<ResourceLocation, RenderType> BEAM_CORE_CACHE = new ConcurrentHashMap<>();

    private FiskRenderTypes(String name, VertexFormat format, VertexFormat.Mode mode, int bufferSize,
                            boolean affectsCrumbling, boolean sortOnUpload, Runnable setup, Runnable clear) {
        super(name, format, mode, bufferSize, affectsCrumbling, sortOnUpload, setup, clear);
    }

    /**
     * Translucent emissive beam/ring/projectile core with depth testing ON and depth writing OFF.
     */
    public static RenderType beamCore(ResourceLocation texture) {
        return BEAM_CORE_CACHE.computeIfAbsent(texture, tex -> {
            CompositeState state = CompositeState.builder()
                    .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                    .setTextureState(new RenderStateShard.TextureStateShard(tex, false, false))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setCullState(NO_CULL)
                    .setLightmapState(LIGHTMAP)
                    .setOverlayState(OVERLAY)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false);
            return create("fiskheroes_beam_core", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 256, true, true, state);
        });
    }

    private static final Map<String, RenderType> LASER_CACHE = new ConcurrentHashMap<>();

    /**
     * The original beam blend: {@code glBlendFunc(SRC_ALPHA, ONE_MINUS_CONSTANT_ALPHA)} with a zero constant, i.e. additive.
     * Bloom layers only write colour; the opaque core also writes depth (original {@code glDepthMask(true)}) so water drawn
     * afterwards cannot cover it.
     */
    public static RenderType beamAdditive(ResourceLocation texture, boolean writeDepth) {
        return LASER_CACHE.computeIfAbsent(texture + "|" + writeDepth, key -> {
            CompositeState state = CompositeState.builder()
                    // The eyes shader does not discard faint fragments (position_color_tex drops alpha < 0.1, which
                    // removed every bloom layer of strength / 16 opacity)
                    .setShaderState(RENDERTYPE_EYES_SHADER)
                    .setTextureState(new RenderStateShard.TextureStateShard(texture, false, false))
                    .setTransparencyState(LIGHTNING_TRANSPARENCY)
                    .setCullState(CULL)
                    .setWriteMaskState(writeDepth ? COLOR_DEPTH_WRITE : COLOR_WRITE)
                    .createCompositeState(false);
            return create("fiskheroes_beam_additive", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536,
                    false, false, state);
        });
    }

    private static final Map<Float, RenderType> LINE_CACHE = new ConcurrentHashMap<>();

    /** Glowing GL lines of the original {@code LINE} beam, {@code width} in screen pixels. */
    public static RenderType beamLine(float width) {
        return LINE_CACHE.computeIfAbsent(width, w -> create("fiskheroes_beam_line", DefaultVertexFormat.POSITION_COLOR_NORMAL,
                VertexFormat.Mode.LINES, 1536, false, false, CompositeState.builder()
                        .setShaderState(RENDERTYPE_LINES_SHADER)
                        .setLineState(new RenderStateShard.LineStateShard(OptionalDouble.of(w)))
                        .setTransparencyState(LIGHTNING_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setWriteMaskState(COLOR_WRITE)
                        .createCompositeState(false)));
    }
}
