package com.fiskmods.heroes.common.world;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Validates 1.20.1 worldgen configured_feature, placed_feature, and Forge
 * biome_modifier JSON definitions from the classpath.
 */
public final class WorldGenValidator {
    public record ValidationReport(List<String> errors, Set<String> discoveredBlockIds, int configuredCount, int placedCount, int biomeModifierCount) {
        public boolean isValid() {
            return errors.isEmpty();
        }
    }

    private WorldGenValidator() {}

    public static ValidationReport validateClasspathWorldGen() {
        List<String> errors = new ArrayList<>();
        Set<String> discoveredBlockIds = new LinkedHashSet<>();
        int configuredCount = 0;
        int placedCount = 0;
        int biomeModifierCount = 0;

        ClassLoader cl = WorldGenValidator.class.getClassLoader();

        for (String name : WorldGenConstants.FEATURE_NAMES) {
            String configuredPath = "data/fiskheroes/worldgen/configured_feature/" + name + ".json";
            JsonObject configured = loadJson(cl, configuredPath, errors);
            if (configured != null) {
                configuredCount++;
                validateConfiguredFeature(configuredPath, configured, discoveredBlockIds, errors);
            }

            String placedPath = "data/fiskheroes/worldgen/placed_feature/" + name + ".json";
            JsonObject placed = loadJson(cl, placedPath, errors);
            if (placed != null) {
                placedCount++;
                validatePlacedFeature(placedPath, "fiskheroes:" + name, placed, errors);
            }

            String modifierPath = "data/fiskheroes/forge/biome_modifier/add_" + name + ".json";
            JsonObject modifier = loadJson(cl, modifierPath, errors);
            if (modifier != null) {
                biomeModifierCount++;
                validateBiomeModifier(modifierPath, "fiskheroes:" + name, modifier, errors);
            }
        }

        for (String canonicalId : WorldGenConstants.CANONICAL_BLOCK_IDS) {
            if (!discoveredBlockIds.contains(canonicalId)) {
                errors.add("Missing canonical worldgen block ID: " + canonicalId);
            }
        }

        return new ValidationReport(errors, discoveredBlockIds, configuredCount, placedCount, biomeModifierCount);
    }

    private static JsonObject loadJson(ClassLoader cl, String resourcePath, List<String> errors) {
        try (InputStream in = cl.getResourceAsStream(resourcePath)) {
            if (in == null) {
                errors.add("Missing worldgen JSON resource: " + resourcePath);
                return null;
            }
            JsonElement parsed = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            if (!parsed.isJsonObject()) {
                errors.add("Expected JSON object in " + resourcePath);
                return null;
            }
            return parsed.getAsJsonObject();
        } catch (IOException | RuntimeException e) {
            errors.add("Invalid JSON in " + resourcePath + ": " + e.getMessage());
            return null;
        }
    }

    private static void validateConfiguredFeature(
            String path,
            JsonObject json,
            Set<String> discoveredBlockIds,
            List<String> errors
    ) {
        if (!json.has("type") || !java.util.Set.of("minecraft:ore", "fiskheroes:tutridium_ore")
                .contains(json.get("type").getAsString())) {
            errors.add(path + ": expected type 'minecraft:ore'");
        }
        if (!json.has("config") || !json.get("config").isJsonObject()) {
            errors.add(path + ": missing 'config' object");
            return;
        }
        JsonObject config = json.getAsJsonObject("config");
        if (!config.has("size") || config.get("size").getAsInt() <= 0) {
            errors.add(path + ": 'config.size' must be > 0");
        }
        if (!config.has("targets") || !config.get("targets").isJsonArray()) {
            errors.add(path + ": missing 'config.targets' array");
            return;
        }
        JsonArray targets = config.getAsJsonArray("targets");
        if (targets.isEmpty()) {
            errors.add(path + ": 'config.targets' must not be empty");
        }
        for (JsonElement el : targets) {
            if (!el.isJsonObject()) {
                errors.add(path + ": target entry must be JSON object");
                continue;
            }
            JsonObject targetObj = el.getAsJsonObject();
            if (!targetObj.has("target") || !targetObj.get("target").isJsonObject()) {
                errors.add(path + ": target missing 'target' predicate");
            }
            if (!targetObj.has("state") || !targetObj.getAsJsonObject("state").has("Name")) {
                errors.add(path + ": target missing 'state.Name'");
                continue;
            }
            String blockId = targetObj.getAsJsonObject("state").get("Name").getAsString();
            discoveredBlockIds.add(blockId);
            if (!WorldGenConstants.CANONICAL_BLOCK_IDS.contains(blockId)) {
                errors.add(path + ": non-canonical block ID '" + blockId + "'");
            }
        }
    }

    private static void validatePlacedFeature(String path, String expectedFeatureId, JsonObject json, List<String> errors) {
        if (!json.has("feature") || !expectedFeatureId.equals(json.get("feature").getAsString())) {
            errors.add(path + ": expected 'feature' == '" + expectedFeatureId + "'");
        }
        if (!json.has("placement") || !json.get("placement").isJsonArray() || json.getAsJsonArray("placement").isEmpty()) {
            errors.add(path + ": missing non-empty 'placement' array");
        }
    }

    private static void validateBiomeModifier(String path, String expectedFeatureId, JsonObject json, List<String> errors) {
        if (!json.has("type") || !"forge:add_features".equals(json.get("type").getAsString())) {
            errors.add(path + ": expected 'type' == 'forge:add_features'");
        }
        if (!json.has("biomes") || json.get("biomes").getAsString().isBlank()) {
            errors.add(path + ": missing 'biomes' tag/list");
        }
        if (!json.has("features") || !expectedFeatureId.equals(json.get("features").getAsString())) {
            errors.add(path + ": expected 'features' == '" + expectedFeatureId + "'");
        }
        if (!json.has("step") || !"underground_ores".equals(json.get("step").getAsString())) {
            errors.add(path + ": expected 'step' == 'underground_ores'");
        }
    }
}
