package com.fiskmods.heroes.client.model;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Parsed {@code models/beams/*.json} beam rendering profile (core + bloom + pulse aspects).
 */
public final class BeamModelDefinition {

    public record Aspect(
            String type,
            float opacity,
            float scale,
            float spin,
            int coreColor,
            boolean additiveBlending,
            float bloomStrength,
            float bloomSpread,
            float bloomDropoff,
            float bloomQuality,
            boolean bloomScaleToSize,
            float pulseLength,
            float pulseSize,
            float pulseFrequency,
            boolean hasCore
    ) {
        public Aspect(
                String type,
                float opacity,
                float scale,
                float spin,
                int coreColor,
                boolean additiveBlending,
                float bloomStrength,
                float bloomSpread,
                float bloomDropoff,
                float bloomQuality,
                boolean bloomScaleToSize,
                float pulseLength,
                float pulseSize,
                float pulseFrequency
        ) {
            this(type, opacity, scale, spin, coreColor, additiveBlending, bloomStrength, bloomSpread,
                    bloomDropoff, bloomQuality, bloomScaleToSize, pulseLength, pulseSize, pulseFrequency, true);
        }
    }

    /** Parameters only the {@code LIGHTNING} renderer and the faithful beam port need (original {@code BeamRendererLightning}). */
    public record Extra(
            float opacityEnd,
            boolean hasBloom,
            int amount,
            int segmentsMin,
            double segmentSpacing,
            double intensity,
            double changeRate,
            float[] bounds
    ) {
        static final Extra DEFAULT = new Extra(1.0f, false, 1, 3, 0.0, 1.0, 0.5, null);
    }

    private final ResourceLocation id;
    private final List<Aspect> aspects;
    private List<Extra> extras = Collections.emptyList();
    private ResourceLocation parent;

    public Extra getExtra(int index) { return index < extras.size() ? extras.get(index) : Extra.DEFAULT; }
    /** Beam this one inherits aspects from ({@code "parent"}), resolved by the renderer. */
    public ResourceLocation getParent() { return parent; }

    public BeamModelDefinition(ResourceLocation id, List<Aspect> aspects) {
        this.id = id;
        this.aspects = Collections.unmodifiableList(aspects);
    }

    public ResourceLocation getId() { return id; }
    public List<Aspect> getAspects() { return aspects; }

    public static BeamModelDefinition parse(ResourceLocation id, String json) {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        List<Aspect> aspects = new ArrayList<>();
        List<Extra> extras = new ArrayList<>();
        if (root.has("aspects") && root.get("aspects").isJsonArray()) {
            for (JsonElement el : root.getAsJsonArray("aspects")) {
                if (!el.isJsonObject()) continue;
                JsonObject obj = el.getAsJsonObject();
                String type = obj.has("type") ? obj.get("type").getAsString() : "LASER";
                float opacity = 1.0f;
                float opacityEnd = 1.0f;
                JsonElement op = obj.get("opacity");
                if (op != null && op.isJsonPrimitive()) {
                    opacity = opacityEnd = op.getAsFloat();
                } else if (op != null && op.isJsonArray() && op.getAsJsonArray().size() >= 2) {
                    opacity = op.getAsJsonArray().get(0).getAsFloat();
                    opacityEnd = op.getAsJsonArray().get(1).getAsFloat();
                } else if (op != null && op.isJsonObject()) {
                    opacity = getFloat(op.getAsJsonObject(), "start", 1.0f);
                    opacityEnd = getFloat(op.getAsJsonObject(), "end", 1.0f);
                }
                float scale = getFloat(obj, "scale", 1.0f);
                float spin = getFloat(obj, "spin", 0.0f);

                int coreColor = 0xFFFFFF;
                boolean additive = true;
                boolean hasCore = obj.has("core") && obj.get("core").isJsonObject();
                if (hasCore) {
                    JsonObject core = obj.getAsJsonObject("core");
                    if (core.has("color")) {
                        coreColor = parseHexColor(core.get("color").getAsString(), 0xFFFFFF);
                    }
                    additive = !core.has("additiveBlending") || core.get("additiveBlending").getAsBoolean();
                }

                float bStrength = 0f, bSpread = 1f, bDropoff = 1f, bQuality = 1f;
                boolean bScaleToSize = false;
                if (obj.has("bloom") && obj.get("bloom").isJsonObject()) {
                    JsonObject bloom = obj.getAsJsonObject("bloom");
                    bStrength = getFloat(bloom, "strength", 0.75f);
                    bSpread = getFloat(bloom, "spread", 2.5f);
                    bDropoff = getFloat(bloom, "dropoff", 1.0f);
                    bQuality = getFloat(bloom, "quality", 1.0f);
                    bScaleToSize = bloom.has("scaleToSize") && bloom.get("scaleToSize").getAsBoolean();
                }

                float pLen = 0f, pSize = 0f, pFreq = 0f;
                if (obj.has("pulse") && obj.get("pulse").isJsonObject()) {
                    JsonObject pulse = obj.getAsJsonObject("pulse");
                    pLen = getFloat(pulse, "length", 1.0f);
                    pSize = getFloat(pulse, "size", 0.5f);
                    pFreq = getFloat(pulse, "frequency", 0.25f);
                }

                int segMin = 3;
                double spacing = 0.0; // 0 = fixed 3 segments (original default)
                JsonElement seg = obj.get("segments");
                if (seg != null && seg.isJsonObject()) {
                    segMin = (int) getFloat(seg.getAsJsonObject(), "min", 3f);
                    spacing = getFloat(seg.getAsJsonObject(), "spacing", 3f);
                }
                float[] bounds = null;
                if (obj.has("bounds") && obj.get("bounds").isJsonArray() && obj.getAsJsonArray("bounds").size() >= 2) {
                    bounds = new float[]{obj.getAsJsonArray("bounds").get(0).getAsFloat(), obj.getAsJsonArray("bounds").get(1).getAsFloat()};
                }
                extras.add(new Extra(opacityEnd, obj.has("bloom") && obj.get("bloom").isJsonObject(),
                        (int) getFloat(obj, "amount", 1f), segMin, spacing,
                        getFloat(obj, "intensity", 1.0f), getFloat(obj, "changeRate", 0.5f), bounds));

                aspects.add(new Aspect(
                        type, opacity, scale, spin, coreColor, additive,
                        bStrength, bSpread, bDropoff, bQuality, bScaleToSize,
                        pLen, pSize, pFreq, hasCore
                ));
            }
        }
        BeamModelDefinition def = new BeamModelDefinition(id, aspects);
        def.extras = extras;
        if (root.has("parent")) {
            String p2 = root.get("parent").getAsString();
            def.parent = new ResourceLocation(p2.contains(":") ? p2 : id.getNamespace() + ":" + p2);
        }
        return def;
    }

    public static int parseHexColor(String raw, int fallback) {
        if (raw == null || raw.isBlank()) return fallback;
        try {
            String s = raw.trim();
            if (s.startsWith("0x") || s.startsWith("0X")) {
                return (int) Long.parseLong(s.substring(2), 16);
            }
            if (s.startsWith("#")) {
                return (int) Long.parseLong(s.substring(1), 16);
            }
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static float getFloat(JsonObject obj, String key, float fallback) {
        return obj.has(key) && obj.get(key).isJsonPrimitive() ? obj.get(key).getAsFloat() : fallback;
    }
}
