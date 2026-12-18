package com.fiskmods.heroes.common.hero;

import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class AugmentRegistry {
    private static volatile Map<ResourceLocation, AugmentDefinition> AUGMENTS = Collections.emptyMap();

    private AugmentRegistry() {}

    public static synchronized void replaceAll(Map<ResourceLocation, AugmentDefinition> newAugments) {
        AUGMENTS = Collections.unmodifiableMap(new LinkedHashMap<>(newAugments));
    }

    @Nullable
    public static AugmentDefinition get(ResourceLocation id) {
        return id == null ? null : AUGMENTS.get(id);
    }

    public static Collection<AugmentDefinition> getAll() {
        return AUGMENTS.values();
    }

    public static int size() {
        return AUGMENTS.size();
    }
}
