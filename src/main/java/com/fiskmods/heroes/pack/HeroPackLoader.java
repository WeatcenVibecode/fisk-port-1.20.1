package com.fiskmods.heroes.pack;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.hero.AugmentDefinition;
import com.fiskmods.heroes.common.hero.AugmentRegistry;
import com.fiskmods.heroes.common.hero.FabricatorNodeDefinition;
import com.fiskmods.heroes.common.hero.FabricatorRegistry;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroRegistry;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.Power;
import com.fiskmods.heroes.common.hero.PowerRegistry;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

public final class HeroPackLoader {
    private static final String INDEX_PATH = "assets/fiskheroes/data/heropack_index.json";
    private static final Gson GSON = new GsonBuilder().create();
    private static volatile java.util.Set<String> HERO_TEXTURES = java.util.Collections.emptySet();

    public record LoadReport(int heroes, int powers, int augments, int fabricatorNodes, List<String> errors) {
        public boolean hasErrors() {
            return !errors.isEmpty();
        }
    }

    private HeroPackLoader() {}

    public static LoadReport loadFromClasspath() {
        return loadFromClasspathAndDirectory(null);
    }

    public static LoadReport loadFromClasspathAndDirectory(@Nullable Path externalPacksDir) {
        List<String> errors = new ArrayList<>();
        Map<ResourceLocation, Power> powers = new LinkedHashMap<>();
        Map<ResourceLocation, AugmentDefinition> augments = new LinkedHashMap<>();
        Map<ResourceLocation, FabricatorNodeDefinition> nodes = new LinkedHashMap<>();
        Map<ResourceLocation, Hero> heroes = new LinkedHashMap<>();

        // 1. Load built-in HeroPack via heropack_index.json
        try {
            String indexJson = readClasspathResource(INDEX_PATH);
            if (indexJson == null) {
                errors.add("Missing classpath resource: " + INDEX_PATH);
            } else {
                JsonObject index = JsonParser.parseString(indexJson).getAsJsonObject();

                loadPowersFromIndex(index.getAsJsonArray("powers"), powers, errors);
                loadAugmentsFromIndex(index.getAsJsonArray("augments"), augments, errors);
                loadFabricatorFromIndex(index.getAsJsonArray("fabricatorNodes"), nodes, errors);
                loadHeroesFromIndex(index.getAsJsonArray("heroes"), heroes, errors);
                HERO_TEXTURES = loadTextureSet(index.getAsJsonArray("heroTextures"));
            }
        } catch (Exception e) {
            errors.add("Failed reading built-in heropack_index.json: " + e.getMessage());
        }

        // 2. Optionally overlay external unzipped heropacks in <gameDir>/fiskheroes/heropacks/
        if (externalPacksDir != null && Files.isDirectory(externalPacksDir)) {
            loadExternalPacks(externalPacksDir, powers, augments, nodes, heroes, errors);
        }

        PowerRegistry.replaceAll(powers);
        AugmentRegistry.replaceAll(augments);
        FabricatorRegistry.replaceAll(nodes);
        HeroRegistry.replaceAll(heroes);

        LoadReport report = new LoadReport(heroes.size(), powers.size(), augments.size(), nodes.size(), List.copyOf(errors));
        FiskHeroesMod.LOGGER.info("[FiskHeroes] Loaded {} heroes, {} powers, {} augments, {} fabricator nodes ({} errors)",
                report.heroes(), report.powers(), report.augments(), report.fabricatorNodes(), report.errors().size());
        for (String err : report.errors()) {
            FiskHeroesMod.LOGGER.error("[FiskHeroes] HeroPack load error: {}", err);
        }
        return report;
    }

    private static void loadPowersFromIndex(@Nullable JsonArray arr, Map<ResourceLocation, Power> out, List<String> errors) {
        if (arr == null) return;
        for (JsonElement el : arr) {
            String path = el.getAsString();
            try {
                String content = readClasspathResource(path);
                if (content == null) {
                    errors.add("Missing power file: " + path);
                    continue;
                }
                ResourceLocation id = locationFromAssetPath(path, "/data/powers/", ".json");
                out.put(id, parsePower(id, content));
            } catch (Exception e) {
                errors.add("Power parse error (" + path + "): " + e.getMessage());
            }
        }
    }

    private static void loadAugmentsFromIndex(@Nullable JsonArray arr, Map<ResourceLocation, AugmentDefinition> out, List<String> errors) {
        if (arr == null) return;
        for (JsonElement el : arr) {
            String path = el.getAsString();
            try {
                String content = readClasspathResource(path);
                if (content == null) {
                    errors.add("Missing augment file: " + path);
                    continue;
                }
                ResourceLocation id = locationFromAssetPath(path, "/data/augments/", ".json");
                out.put(id, parseAugment(id, content));
            } catch (Exception e) {
                errors.add("Augment parse error (" + path + "): " + e.getMessage());
            }
        }
    }

    private static void loadFabricatorFromIndex(@Nullable JsonArray arr, Map<ResourceLocation, FabricatorNodeDefinition> out, List<String> errors) {
        if (arr == null) return;
        for (JsonElement el : arr) {
            String path = el.getAsString();
            try {
                String content = readClasspathResource(path);
                if (content == null) {
                    errors.add("Missing fabricator node file: " + path);
                    continue;
                }
                ResourceLocation id = locationFromAssetPath(path, "/data/fabricator/nodes/", ".json");
                out.put(id, parseFabricatorNode(id, content));
            } catch (Exception e) {
                errors.add("Fabricator node parse error (" + path + "): " + e.getMessage());
            }
        }
    }

    private static void loadHeroesFromIndex(@Nullable JsonArray arr, Map<ResourceLocation, Hero> out, List<String> errors) {
        if (arr == null) return;
        HeroScriptEngine engine = new HeroScriptEngine(HeroPackLoader::readClasspathResource);
        for (JsonElement el : arr) {
            String path = el.getAsString();
            try {
                String content = readClasspathResource(path);
                if (content == null) {
                    errors.add("Missing hero script: " + path);
                    continue;
                }
                ResourceLocation id = locationFromAssetPath(path, "/data/heroes/", ".js");
                out.put(id, engine.loadHero(id, content));
            } catch (Exception e) {
                errors.add("Hero script error (" + path + "): " + e.getMessage());
            }
        }
    }

    private static void loadExternalPacks(
            Path packsDir,
            Map<ResourceLocation, Power> powers,
            Map<ResourceLocation, AugmentDefinition> augments,
            Map<ResourceLocation, FabricatorNodeDefinition> nodes,
            Map<ResourceLocation, Hero> heroes,
            List<String> errors
    ) {
        try (Stream<Path> packStream = Files.list(packsDir)) {
            packStream.filter(Files::isDirectory).forEach(packRoot -> {
                Path assetsDir = packRoot.resolve("assets");
                if (!Files.isDirectory(assetsDir)) return;

                HeroScriptEngine engine = new HeroScriptEngine(relPath -> {
                    Path p = packRoot.resolve(relPath);
                    if (Files.isRegularFile(p)) {
                        return Files.readString(p, StandardCharsets.UTF_8);
                    }
                    return readClasspathResource(relPath);
                });

                try (Stream<Path> nsStream = Files.list(assetsDir)) {
                    nsStream.filter(Files::isDirectory).forEach(nsDir -> {
                        String ns = nsDir.getFileName().toString();
                        loadExternalJsonDir(nsDir.resolve("data/powers"), ns, ".json",
                                (id, txt) -> powers.put(id, parsePower(id, txt)), errors);
                        loadExternalJsonDir(nsDir.resolve("data/augments"), ns, ".json",
                                (id, txt) -> augments.put(id, parseAugment(id, txt)), errors);
                        loadExternalJsonDir(nsDir.resolve("data/fabricator/nodes"), ns, ".json",
                                (id, txt) -> nodes.put(id, parseFabricatorNode(id, txt)), errors);
                        loadExternalJsonDir(nsDir.resolve("data/heroes"), ns, ".js",
                                (id, txt) -> heroes.put(id, engine.loadHero(id, txt)), errors);
                    });
                } catch (IOException e) {
                    errors.add("Failed scanning external pack " + packRoot + ": " + e.getMessage());
                }
            });
        } catch (IOException e) {
            errors.add("Failed listing external packs dir " + packsDir + ": " + e.getMessage());
        }
    }

    @FunctionalInterface
    private interface FileLoader {
        void load(ResourceLocation id, String content) throws Exception;
    }

    private static void loadExternalJsonDir(Path dir, String namespace, String ext, FileLoader loader, List<String> errors) {
        if (!Files.isDirectory(dir)) return;
        try (Stream<Path> files = Files.list(dir)) {
            files.filter(p -> Files.isRegularFile(p) && p.getFileName().toString().endsWith(ext)).forEach(file -> {
                String fname = file.getFileName().toString();
                String slug = fname.substring(0, fname.length() - ext.length());
                ResourceLocation id = new ResourceLocation(namespace, slug);
                try {
                    loader.load(id, Files.readString(file, StandardCharsets.UTF_8));
                } catch (Exception e) {
                    errors.add("External file error (" + file + "): " + e.getMessage());
                }
            });
        } catch (IOException e) {
            errors.add("Failed reading directory " + dir + ": " + e.getMessage());
        }
    }

    public static Power parsePower(ResourceLocation id, String jsonText) {
        JsonObject root = JsonParser.parseString(jsonText).getAsJsonObject();
        String name = root.has("name") ? root.get("name").getAsString() : "power." + id.getNamespace() + "." + id.getPath() + ".name";

        List<ModifierEntry> modifiers = new ArrayList<>();
        if (root.has("modifiers") && root.get("modifiers").isJsonObject()) {
            JsonObject mods = root.getAsJsonObject("modifiers");
            for (Map.Entry<String, JsonElement> entry : mods.entrySet()) {
                JsonObject cfg = entry.getValue().isJsonObject() ? entry.getValue().getAsJsonObject() : new JsonObject();
                modifiers.add(new ModifierEntry(entry.getKey(), cfg));
            }
        }

        List<JsonObject> hud = new ArrayList<>();
        if (root.has("hud") && root.get("hud").isJsonArray()) {
            for (JsonElement el : root.getAsJsonArray("hud")) {
                if (el.isJsonObject()) {
                    hud.add(el.getAsJsonObject());
                }
            }
        }
        return new Power(id, name, modifiers, hud);
    }

    public static AugmentDefinition parseAugment(ResourceLocation id, String jsonText) {
        JsonObject root = JsonParser.parseString(jsonText).getAsJsonObject();
        Map<String, int[]> attrs = new LinkedHashMap<>();
        if (root.has("attributes") && root.get("attributes").isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("attributes").entrySet()) {
                if (entry.getValue().isJsonArray()) {
                    JsonArray arr = entry.getValue().getAsJsonArray();
                    int[] vals = new int[arr.size()];
                    for (int i = 0; i < arr.size(); i++) {
                        vals[i] = arr.get(i).getAsInt();
                    }
                    attrs.put(entry.getKey(), vals);
                }
            }
        }
        return new AugmentDefinition(id, attrs, root);
    }

    public static FabricatorNodeDefinition parseFabricatorNode(ResourceLocation id, String jsonText) {
        JsonObject root = JsonParser.parseString(jsonText).getAsJsonObject();
        ResourceLocation suit = root.has("suit") && !root.get("suit").isJsonNull()
                ? parseLocation(root.get("suit").getAsString())
                : null;
        List<String> reqs = new ArrayList<>();
        if (root.has("requirements") && root.get("requirements").isJsonArray()) {
            for (JsonElement el : root.getAsJsonArray("requirements")) {
                reqs.add(el.getAsString());
            }
        }
        return new FabricatorNodeDefinition(id, suit, reqs, root);
    }

    private static ResourceLocation locationFromAssetPath(String assetPath, String marker, String suffix) {
        // e.g. assets/fiskheroes/data/heroes/captain_america.js
        String trimmed = assetPath.startsWith("assets/") ? assetPath.substring("assets/".length()) : assetPath;
        int slash = trimmed.indexOf('/');
        String namespace = slash > 0 ? trimmed.substring(0, slash) : "fiskheroes";
        int markerIdx = assetPath.indexOf(marker);
        String slug = markerIdx >= 0
                ? assetPath.substring(markerIdx + marker.length())
                : trimmed;
        if (slug.endsWith(suffix)) {
            slug = slug.substring(0, slug.length() - suffix.length());
        }
        return new ResourceLocation(namespace, slug);
    }

    private static ResourceLocation parseLocation(String raw) {
        return raw.contains(":") ? new ResourceLocation(raw) : new ResourceLocation("fiskheroes", raw);
    }

    public static boolean hasHeroTexture(String assetRelativePath) {
        return HERO_TEXTURES.contains(assetRelativePath);
    }

    private static java.util.Set<String> loadTextureSet(@Nullable JsonArray arr) {
        if (arr == null) return java.util.Collections.emptySet();
        java.util.Set<String> set = new java.util.HashSet<>();
        for (JsonElement el : arr) {
            set.add(el.getAsString());
        }
        return java.util.Collections.unmodifiableSet(set);
    }

    @Nullable
    public static String readClasspathResource(String resourcePath) throws IOException {
        String normalized = resourcePath.startsWith("/") ? resourcePath.substring(1) : resourcePath;
        ClassLoader cl = HeroPackLoader.class.getClassLoader();
        try (InputStream is = cl.getResourceAsStream(normalized)) {
            if (is == null) return null;
            try (InputStreamReader reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
                StringBuilder sb = new StringBuilder();
                char[] buf = new char[4096];
                int n;
                while ((n = reader.read(buf)) >= 0) {
                    sb.append(buf, 0, n);
                }
                return sb.toString();
            }
        }
    }
}
