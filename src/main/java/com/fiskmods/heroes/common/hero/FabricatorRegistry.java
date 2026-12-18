package com.fiskmods.heroes.common.hero;

import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class FabricatorRegistry {
    private static volatile Map<ResourceLocation, FabricatorNodeDefinition> NODES = Collections.emptyMap();

    private FabricatorRegistry() {}

    public static synchronized void replaceAll(Map<ResourceLocation, FabricatorNodeDefinition> newNodes) {
        NODES = Collections.unmodifiableMap(new LinkedHashMap<>(newNodes));
    }

    @Nullable
    public static FabricatorNodeDefinition get(ResourceLocation id) {
        return id == null ? null : NODES.get(id);
    }

    public static Collection<FabricatorNodeDefinition> getAll() {
        return NODES.values();
    }

    public static int size() {
        return NODES.size();
    }
}
