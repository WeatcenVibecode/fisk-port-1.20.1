package com.fiskmods.heroes.client.render;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;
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
}
