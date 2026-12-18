package com.fiskmods.heroes.client.pack;

import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Registry of compiled {@link HeroRenderer} instances keyed by hero {@link ResourceLocation}.
 */
public final class HeroRendererRegistry {
    private static volatile Map<ResourceLocation, HeroRenderer> RENDERERS = Collections.emptyMap();

    private HeroRendererRegistry() {}

    public static synchronized void replaceAll(Map<ResourceLocation, HeroRenderer> newRenderers) {
        RENDERERS = Collections.unmodifiableMap(new LinkedHashMap<>(newRenderers));
    }

    @Nullable
    public static HeroRenderer get(@Nullable ResourceLocation id) {
        return id == null ? null : RENDERERS.get(id);
    }

    public static Collection<HeroRenderer> getAll() {
        return RENDERERS.values();
    }

    public static int size() {
        return RENDERERS.size();
    }
}
