package com.fiskmods.heroes.client.model;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;

import java.util.Collections;
import java.util.List;

/**
 * Parsed {@code models/particles/emitters/*.json} and {@code models/clouds/*.json} definitions.
 */
public final class ParticleDefinitions {

    public record EmitterDefinition(ResourceLocation id, List<JsonObject> particles, JsonObject raw) {}

    public record CloudDefinition(ResourceLocation id, JsonObject raw) {}

    private ParticleDefinitions() {}

    public static EmitterDefinition parseEmitter(ResourceLocation id, String json) {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        List<JsonObject> list = new java.util.ArrayList<>();
        if (root.has("particles") && root.get("particles").isJsonArray()) {
            for (JsonElement el : root.getAsJsonArray("particles")) {
                if (el.isJsonObject()) {
                    list.add(el.getAsJsonObject());
                }
            }
        }
        return new EmitterDefinition(id, Collections.unmodifiableList(list), root);
    }

    public static CloudDefinition parseCloud(ResourceLocation id, String json) {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        return new CloudDefinition(id, root);
    }
}
