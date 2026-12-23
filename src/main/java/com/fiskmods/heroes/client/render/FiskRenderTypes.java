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

    private static final Map<String, RenderType> ARMOR_CACHE = new ConcurrentHashMap<>();

    /**
     * Suit geometry the way {@code ModelBipedMultiLayer} drew it: alpha blended, both sides, and in draw order. Coplanar
     * pieces (boots over leggings) rely on that order, so the quads must not be sorted. Without {@code writeDepth} for suits
     * faded below 0.75, as the original.
     */
    public static RenderType armor(ResourceLocation texture, boolean writeDepth) {
        return armor(texture, writeDepth, false);
    }

    /**
     * Capes and wings: two sheets in the same plane, each visible from its own side only. The original enabled face
     * culling for them; drawing both sides of both makes the lining flicker through.
     */
    public static RenderType cape(ResourceLocation texture, boolean writeDepth) {
        return armor(texture, writeDepth, true);
    }

    private static RenderType armor(ResourceLocation texture, boolean writeDepth, boolean cull) {
        return ARMOR_CACHE.computeIfAbsent("base|" + writeDepth + "|" + cull + "|" + texture, key -> create("fiskheroes_armor",
                DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, true, false, CompositeState.builder()
                        .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(texture, false, false))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setCullState(cull ? CULL : NO_CULL)
                        .setLightmapState(LIGHTMAP)
                        .setOverlayState(OVERLAY)
                        .setLayeringState(VIEW_OFFSET_Z_LAYERING)
                        .setWriteMaskState(writeDepth ? COLOR_DEPTH_WRITE : COLOR_WRITE)
                        .createCompositeState(true)));
    }

    /** The "lights" pass: unlit and fullbright, but blended normally ({@code SHRenderHelper.setupRenderHero(true)}). */
    public static RenderType armorLights(ResourceLocation texture) {
        return armorLights(texture, false);
    }

    /**
     * Depth of a lights texture's visible pixels, drawn after its colour. The original's lights wrote depth; the eyes
     * shader keeps transparent pixels, so it cannot do that itself. Without this, what is drawn later (clouds, water,
     * glass) shows through parts only the lights draw, such as Mysterio's bowl.
     */
    public static RenderType armorLightsDepth(ResourceLocation texture) {
        return ARMOR_CACHE.computeIfAbsent("lightsdepth|" + texture, key -> create("fiskheroes_armor_lights_depth",
                DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, false, false, CompositeState.builder()
                        .setShaderState(RENDERTYPE_ENTITY_CUTOUT_NO_CULL_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(texture, false, false))
                        .setCullState(NO_CULL)
                        .setLightmapState(LIGHTMAP)
                        .setOverlayState(OVERLAY)
                        .setLayeringState(VIEW_OFFSET_Z_LAYERING)
                        .setWriteMaskState(new RenderStateShard.WriteMaskStateShard(false, true))
                        .createCompositeState(false)));
    }

    /** The "lights" pass of a cape or wings, culled like {@link #cape}. */
    public static RenderType capeLights(ResourceLocation texture) {
        return armorLights(texture, true);
    }

    private static RenderType armorLights(ResourceLocation texture, boolean cull) {
        return ARMOR_CACHE.computeIfAbsent("lights|" + cull + "|" + texture, key -> create("fiskheroes_armor_lights",
                DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, false, false, CompositeState.builder()
                        .setShaderState(RENDERTYPE_EYES_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(texture, false, false))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setCullState(cull ? CULL : NO_CULL)
                        .setLayeringState(VIEW_OFFSET_Z_LAYERING)
                        .setWriteMaskState(COLOR_WRITE)
                        .createCompositeState(false)));
    }

    /** {@code RenderShadowDome}: its colour squared added onto the view, both sides. */
    public static RenderType shadowDome(ResourceLocation texture) {
        return ARMOR_CACHE.computeIfAbsent("dome|" + texture, key -> create("fiskheroes_shadow_dome",
                DefaultVertexFormat.POSITION_TEX, VertexFormat.Mode.QUADS, 4096, false, false, CompositeState.builder()
                        .setShaderState(POSITION_TEX_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(texture, false, false))
                        .setTransparencyState(new RenderStateShard.TransparencyStateShard("fiskheroes_shadow", () -> {
                            com.mojang.blaze3d.systems.RenderSystem.enableBlend();
                            com.mojang.blaze3d.systems.RenderSystem.blendFunc(768, 1);
                        }, () -> {
                            com.mojang.blaze3d.systems.RenderSystem.disableBlend();
                            com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
                        }))
                        .setCullState(NO_CULL)
                        .setWriteMaskState(COLOR_WRITE)
                        .createCompositeState(false)));
    }

    /** {@code HeroEffectMetalHeat}: added onto what the suit has already drawn, nowhere else. */
    public static RenderType armorHeat(ResourceLocation texture) {
        return ARMOR_CACHE.computeIfAbsent("heat|" + texture, key -> create("fiskheroes_armor_heat",
                DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, false, false, CompositeState.builder()
                        .setShaderState(RENDERTYPE_EYES_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(texture, false, false))
                        .setTransparencyState(LIGHTNING_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setDepthTestState(EQUAL_DEPTH_TEST)
                        .setLayeringState(VIEW_OFFSET_Z_LAYERING)
                        .setWriteMaskState(COLOR_WRITE)
                        .createCompositeState(false)));
    }
}
