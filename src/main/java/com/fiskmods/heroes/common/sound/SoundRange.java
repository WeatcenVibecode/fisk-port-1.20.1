package com.fiskmods.heroes.common.sound;

import com.fiskmods.heroes.FiskHeroesMod;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/** Who hears a sound event and how far it carries: {@code sounds.range} of {@code heropack.json}. */
public record SoundRange(float distance, boolean self, boolean others, boolean ignoreRange) {
    public static final SoundRange DEFAULT = new SoundRange(16.0f, true, true, false);

    private static Map<String, SoundRange> ranges;

    public static synchronized SoundRange get(ResourceLocation event) {
        if (ranges == null) {
            ranges = load();
        }
        return ranges.getOrDefault(event.toString(), DEFAULT);
    }

    private static Map<String, SoundRange> load() {
        Map<String, SoundRange> out = new HashMap<>();
        try (InputStream in = SoundRange.class.getResourceAsStream("/heropack.json")) {
            if (in == null) {
                return out;
            }
            JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            String domain = root.has("domain") ? root.get("domain").getAsString() : FiskHeroesMod.MOD_ID;
            JsonObject sounds = root.has("sounds") ? root.getAsJsonObject("sounds") : new JsonObject();
            if (sounds.has("range")) {
                for (var entry : sounds.getAsJsonObject("range").entrySet()) {
                    out.put(domain + ":" + entry.getKey(), read(entry.getValue()));
                }
            }
        } catch (Exception e) {
            FiskHeroesMod.LOGGER.warn("[FiskHeroes] Could not read sound ranges: {}", e.toString());
        }
        return out;
    }

    private static SoundRange read(JsonElement element) {
        if (element.isJsonPrimitive()) {
            return of(element.getAsFloat(), "ALL_IN_RANGE");
        }
        if (element.isJsonNull()) {
            return of(-1.0f, "ALL");
        }
        JsonObject object = element.getAsJsonObject();
        float distance = 16.0f;
        if (object.has("distance")) {
            distance = object.get("distance").isJsonNull() ? -1.0f : object.get("distance").getAsFloat();
        }
        return of(distance, object.has("target") ? object.get("target").getAsString() : "ALL_IN_RANGE");
    }

    private static SoundRange of(float distance, String target) {
        float range = distance < 0.0f ? Float.POSITIVE_INFINITY : distance;
        return switch (target) {
            case "ONLY_SELF" -> new SoundRange(range, true, false, false);
            case "OTHERS_IN_RANGE" -> new SoundRange(range, false, true, false);
            case "ALL_OTHERS" -> new SoundRange(range, false, true, true);
            case "ALL" -> new SoundRange(range, true, true, true);
            default -> new SoundRange(range, true, true, false);
        };
    }

    public boolean everywhere() {
        return ignoreRange || Float.isInfinite(distance);
    }
}
