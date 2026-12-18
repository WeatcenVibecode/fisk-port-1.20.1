package com.fiskmods.heroes.common.hero;

import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.Collections;
import java.util.Map;

public class AugmentDefinition {
    private final ResourceLocation id;
    private final Map<String, int[]> attributes;
    private final JsonObject rawJson;

    public AugmentDefinition(ResourceLocation id, Map<String, int[]> attributes, JsonObject rawJson) {
        this.id = id;
        this.attributes = Collections.unmodifiableMap(attributes);
        this.rawJson = rawJson;
    }

    public ResourceLocation getId() {
        return id;
    }

    public Map<String, int[]> getAttributes() {
        return attributes;
    }

    public JsonObject getRawJson() {
        return rawJson;
    }
}
