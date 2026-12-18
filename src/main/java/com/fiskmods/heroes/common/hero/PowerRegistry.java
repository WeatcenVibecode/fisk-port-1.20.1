package com.fiskmods.heroes.common.hero;

import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class PowerRegistry {
    private static volatile Map<ResourceLocation, Power> POWERS = Collections.emptyMap();

    private PowerRegistry() {}

    public static synchronized void replaceAll(Map<ResourceLocation, Power> newPowers) {
        POWERS = Collections.unmodifiableMap(new LinkedHashMap<>(newPowers));
    }

    @Nullable
    public static Power get(ResourceLocation id) {
        return id == null ? null : POWERS.get(id);
    }

    public static Collection<Power> getAll() {
        return POWERS.values();
    }

    public static int size() {
        return POWERS.size();
    }
}
