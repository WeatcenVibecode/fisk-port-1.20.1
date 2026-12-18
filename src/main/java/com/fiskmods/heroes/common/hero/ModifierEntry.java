package com.fiskmods.heroes.common.hero;

import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;

public class ModifierEntry {
    private final ResourceLocation baseId;
    @Nullable
    private final String variant;
    private final String fullKey;
    private final JsonObject config;

    public ModifierEntry(String fullKey, JsonObject config) {
        this.fullKey = fullKey;
        this.config = config != null ? config : new JsonObject();
        int pipe = fullKey.indexOf('|');
        if (pipe >= 0) {
            this.baseId = new ResourceLocation(fullKey.substring(0, pipe));
            this.variant = fullKey.substring(pipe + 1);
        } else {
            this.baseId = new ResourceLocation(fullKey);
            this.variant = null;
        }
    }

    public ResourceLocation getBaseId() {
        return baseId;
    }

    @Nullable
    public String getVariant() {
        return variant;
    }

    public String getFullKey() {
        return fullKey;
    }

    public JsonObject getConfig() {
        return config;
    }

    /**
     * Exposed to HeroPack JavaScript: returns base modifier id (e.g. "fiskheroes:size_manipulation").
     */
    public String name() {
        return baseId.toString();
    }

    /**
     * Exposed to HeroPack JavaScript: returns modifier variant (e.g. "giant", "wet", "springboard") or "".
     */
    public String id() {
        return variant != null ? variant : "";
    }
}
