package com.fiskmods.heroes.client.model;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Parsed {@code models/trails/*.json} speedster trail profile supporting {@code parent} and {@code constants}.
 */
public final class TrailModelDefinition {
    private final ResourceLocation id;
    @Nullable
    private final ResourceLocation parentId;
    private final int fade;
    private final int lightningColor;
    private final int lightningDensity;
    private final float lightningDiffer;
    private final float lightningOpacity;
    private final int blurColor;
    private final float blurOpacity;
    private final JsonObject rawJson;

    public TrailModelDefinition(
            ResourceLocation id,
            @Nullable ResourceLocation parentId,
            int fade,
            int lightningColor,
            int lightningDensity,
            float lightningDiffer,
            float lightningOpacity,
            int blurColor,
            float blurOpacity,
            JsonObject rawJson
    ) {
        this.id = id;
        this.parentId = parentId;
        this.fade = fade;
        this.lightningColor = lightningColor;
        this.lightningDensity = lightningDensity;
        this.lightningDiffer = lightningDiffer;
        this.lightningOpacity = lightningOpacity;
        this.blurColor = blurColor;
        this.blurOpacity = blurOpacity;
        this.rawJson = rawJson;
    }

    public ResourceLocation getId() { return id; }
    @Nullable public ResourceLocation getParentId() { return parentId; }
    public int getFade() { return fade; }
    public int getLightningColor() { return lightningColor; }
    public int getLightningDensity() { return lightningDensity; }
    public float getLightningDiffer() { return lightningDiffer; }
    public float getLightningOpacity() { return lightningOpacity; }
    public int getBlurColor() { return blurColor; }
    public float getBlurOpacity() { return blurOpacity; }
    public JsonObject getRawJson() { return rawJson; }

    public static TrailModelDefinition parse(ResourceLocation id, String json, Map<ResourceLocation, String> rawTexts) {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        Map<String, String> constants = new LinkedHashMap<>();
        collectConstants(root, constants, rawTexts);

        JsonObject merged = new JsonObject();
        mergeHierarchy(root, merged, rawTexts, 0);

        ResourceLocation parentId = root.has("parent")
                ? parseLocation(root.get("parent").getAsString())
                : null;
        int fade = merged.has("fade") ? merged.get("fade").getAsInt() : 10;

        int lColor = 0xFFFFFF;
        int lDensity = 4;
        float lDiffer = 0.4f;
        float lOpacity = 1.0f;
        if (merged.has("lightning") && merged.get("lightning").isJsonObject()) {
            JsonObject l = merged.getAsJsonObject("lightning");
            if (l.has("color")) {
                lColor = resolveColor(l.get("color").getAsString(), constants, 0xFFFFFF);
            }
            if (l.has("density")) lDensity = l.get("density").getAsInt();
            if (l.has("differ")) lDiffer = l.get("differ").getAsFloat();
            if (l.has("opacity")) lOpacity = l.get("opacity").getAsFloat();
        }

        int bColor = lColor;
        float bOpacity = 0.0f;
        if (merged.has("blur") && merged.get("blur").isJsonObject()) {
            JsonObject b = merged.getAsJsonObject("blur");
            if (b.has("color")) {
                bColor = resolveColor(b.get("color").getAsString(), constants, lColor);
            }
            if (b.has("opacity")) bOpacity = b.get("opacity").getAsFloat();
        }

        return new TrailModelDefinition(id, parentId, fade, lColor, lDensity, lDiffer, lOpacity, bColor, bOpacity, merged);
    }

    private static void collectConstants(JsonObject obj, Map<String, String> constants, Map<ResourceLocation, String> rawTexts) {
        if (obj.has("parent")) {
            ResourceLocation pId = parseLocation(obj.get("parent").getAsString());
            String parentText = rawTexts.get(pId);
            if (parentText != null) {
                collectConstants(JsonParser.parseString(parentText).getAsJsonObject(), constants, rawTexts);
            }
        }
        if (obj.has("constants") && obj.get("constants").isJsonObject()) {
            for (Map.Entry<String, JsonElement> e : obj.getAsJsonObject("constants").entrySet()) {
                constants.put(e.getKey(), e.getValue().getAsString());
            }
        }
    }

    private static void mergeHierarchy(JsonObject obj, JsonObject target, Map<ResourceLocation, String> rawTexts, int depth) {
        if (depth > 8) return;
        if (obj.has("parent")) {
            ResourceLocation pId = parseLocation(obj.get("parent").getAsString());
            String parentText = rawTexts.get(pId);
            if (parentText != null) {
                mergeHierarchy(JsonParser.parseString(parentText).getAsJsonObject(), target, rawTexts, depth + 1);
            }
        }
        for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
            if ("parent".equals(entry.getKey()) || "constants".equals(entry.getKey())) continue;
            target.add(entry.getKey(), entry.getValue().deepCopy());
        }
    }

    private static int resolveColor(String raw, Map<String, String> constants, int fallback) {
        String resolved = raw.startsWith("@") ? constants.getOrDefault(raw.substring(1), raw) : raw;
        return BeamModelDefinition.parseHexColor(resolved, fallback);
    }

    private static ResourceLocation parseLocation(String raw) {
        return raw.contains(":") ? new ResourceLocation(raw) : new ResourceLocation("fiskheroes", raw);
    }
}
