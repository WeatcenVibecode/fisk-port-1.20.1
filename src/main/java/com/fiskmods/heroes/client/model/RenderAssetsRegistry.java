package com.fiskmods.heroes.client.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Central registry for all non-animation client rendering assets:
 * Tabula {@code .tbl} models, beams, trails, shapes, particle emitters, particle clouds, and cape meshes.
 */
public final class RenderAssetsRegistry {
    private static final String INDEX_PATH = "assets/fiskheroes/data/renderpack_index.json";

    private static volatile Map<ResourceLocation, TabulaModel> TABULA_MODELS = Collections.emptyMap();
    private static volatile Map<ResourceLocation, BeamModelDefinition> BEAMS = Collections.emptyMap();
    private static volatile Map<ResourceLocation, TrailModelDefinition> TRAILS = Collections.emptyMap();
    private static volatile Map<ResourceLocation, ShapeModelDefinition> SHAPES = Collections.emptyMap();
    private static volatile Map<ResourceLocation, ParticleDefinitions.EmitterDefinition> EMITTERS = Collections.emptyMap();
    private static volatile Map<ResourceLocation, ParticleDefinitions.CloudDefinition> CLOUDS = Collections.emptyMap();
    private static volatile Map<ResourceLocation, MeshDefinition> MESHES = Collections.emptyMap();

    private RenderAssetsRegistry() {}

    public static synchronized List<String> loadFromClasspath() {
        List<String> errors = new ArrayList<>();
        Map<ResourceLocation, TabulaModel> tabulaMap = new LinkedHashMap<>();
        Map<ResourceLocation, BeamModelDefinition> beamMap = new LinkedHashMap<>();
        Map<ResourceLocation, TrailModelDefinition> trailMap = new LinkedHashMap<>();
        Map<ResourceLocation, ShapeModelDefinition> shapeMap = new LinkedHashMap<>();
        Map<ResourceLocation, ParticleDefinitions.EmitterDefinition> emitterMap = new LinkedHashMap<>();
        Map<ResourceLocation, ParticleDefinitions.CloudDefinition> cloudMap = new LinkedHashMap<>();
        Map<ResourceLocation, MeshDefinition> meshMap = new LinkedHashMap<>();

        String indexText = readClasspathText(INDEX_PATH);
        if (indexText == null) {
            errors.add("Missing classpath resource: " + INDEX_PATH);
            return errors;
        }
        JsonObject index = com.fiskmods.heroes.pack.ExternalPacks.extendIndex(
                JsonParser.parseString(indexText).getAsJsonObject());

        // Tabula .tbl
        loadArray(index.getAsJsonArray("tabula"), path -> {
            try (InputStream in = openClasspath(path)) {
                if (in == null) {
                    errors.add("Missing .tbl: " + path);
                    return;
                }
                ResourceLocation id = loc(path, "/models/tabula/", ".tbl");
                tabulaMap.put(id, TabulaModelLoader.load(in));
            } catch (Exception e) {
                errors.add("Tabula error (" + path + "): " + e.getMessage());
            }
        });

        // Beams
        loadArray(index.getAsJsonArray("beams"), path -> {
            try {
                String txt = readClasspathText(path);
                if (txt == null) { errors.add("Missing beam: " + path); return; }
                ResourceLocation id = loc(path, "/models/beams/", ".json");
                beamMap.put(id, BeamModelDefinition.parse(id, txt));
            } catch (Exception e) {
                errors.add("Beam error (" + path + "): " + e.getMessage());
            }
        });

        // Trails (two-pass for parent resolution)
        Map<ResourceLocation, String> rawTrails = new LinkedHashMap<>();
        loadArray(index.getAsJsonArray("trails"), path -> {
            String txt = readClasspathText(path);
            if (txt == null) { errors.add("Missing trail: " + path); return; }
            rawTrails.put(loc(path, "/models/trails/", ".json"), txt);
        });
        for (Map.Entry<ResourceLocation, String> entry : rawTrails.entrySet()) {
            try {
                trailMap.put(entry.getKey(), TrailModelDefinition.parse(entry.getKey(), entry.getValue(), rawTrails));
            } catch (Exception e) {
                errors.add("Trail error (" + entry.getKey() + "): " + e.getMessage());
            }
        }

        // Shapes
        loadArray(index.getAsJsonArray("shapes"), path -> {
            try {
                String txt = readClasspathText(path);
                if (txt == null) { errors.add("Missing shape: " + path); return; }
                ResourceLocation id = loc(path, "/models/shapes/", ".json");
                shapeMap.put(id, ShapeModelDefinition.parse(id, txt));
            } catch (Exception e) {
                errors.add("Shape error (" + path + "): " + e.getMessage());
            }
        });

        // Particles
        loadArray(index.getAsJsonArray("particles"), path -> {
            try {
                String txt = readClasspathText(path);
                if (txt == null) { errors.add("Missing particle emitter: " + path); return; }
                ResourceLocation id = loc(path, "/models/particles/emitters/", ".json");
                emitterMap.put(id, ParticleDefinitions.parseEmitter(id, txt));
            } catch (Exception e) {
                errors.add("Particle error (" + path + "): " + e.getMessage());
            }
        });

        // Clouds
        loadArray(index.getAsJsonArray("clouds"), path -> {
            try {
                String txt = readClasspathText(path);
                if (txt == null) { errors.add("Missing cloud: " + path); return; }
                ResourceLocation id = loc(path, "/models/clouds/", ".json");
                cloudMap.put(id, ParticleDefinitions.parseCloud(id, txt));
            } catch (Exception e) {
                errors.add("Cloud error (" + path + "): " + e.getMessage());
            }
        });

        // Mesh (.js scripts + .mesh.json)
        Map<ResourceLocation, String> meshScripts = new LinkedHashMap<>();
        List<String> meshJsons = new ArrayList<>();
        loadArray(index.getAsJsonArray("mesh"), path -> {
            if (path.endsWith(".js")) {
                String txt = readClasspathText(path);
                if (txt != null) {
                    meshScripts.put(loc(path, "/models/mesh/", ".js"), txt);
                }
            } else if (path.endsWith(".mesh.json")) {
                meshJsons.add(path);
            }
        });
        for (String path : meshJsons) {
            try {
                String txt = readClasspathText(path);
                if (txt == null) { errors.add("Missing mesh: " + path); continue; }
                ResourceLocation id = loc(path, "/models/mesh/", "");
                ResourceLocation baseId = loc(path, "/models/mesh/", ".mesh.json");
                MeshDefinition def = MeshDefinition.parse(id, txt, meshScripts);
                meshMap.put(id, def);
                meshMap.put(baseId, def);
            } catch (Exception e) {
                errors.add("Mesh error (" + path + "): " + e.getMessage());
            }
        }

        TABULA_MODELS = Collections.unmodifiableMap(tabulaMap);
        BEAMS = Collections.unmodifiableMap(beamMap);
        TRAILS = Collections.unmodifiableMap(trailMap);
        SHAPES = Collections.unmodifiableMap(shapeMap);
        EMITTERS = Collections.unmodifiableMap(emitterMap);
        CLOUDS = Collections.unmodifiableMap(cloudMap);
        MESHES = Collections.unmodifiableMap(meshMap);
        return errors;
    }

    @Nullable public static TabulaModel getTabula(String id) { return TABULA_MODELS.get(parse(id)); }
    @Nullable public static BeamModelDefinition getBeam(String id) { return BEAMS.get(parse(id)); }
    @Nullable public static TrailModelDefinition getTrail(String id) { return TRAILS.get(parse(id)); }
    @Nullable public static ShapeModelDefinition getShape(String id) { return SHAPES.get(parse(id)); }
    @Nullable public static ParticleDefinitions.EmitterDefinition getEmitter(String id) { return EMITTERS.get(parse(id)); }
    @Nullable public static ParticleDefinitions.CloudDefinition getCloud(String id) { return CLOUDS.get(parse(id)); }
    @Nullable public static MeshDefinition getMesh(String id) { return MESHES.get(parse(id)); }

    public static Map<ResourceLocation, TabulaModel> getAllTabula() { return TABULA_MODELS; }
    public static Map<ResourceLocation, BeamModelDefinition> getAllBeams() { return BEAMS; }
    public static Map<ResourceLocation, TrailModelDefinition> getAllTrails() { return TRAILS; }
    public static Map<ResourceLocation, ShapeModelDefinition> getAllShapes() { return SHAPES; }
    public static Map<ResourceLocation, ParticleDefinitions.EmitterDefinition> getAllEmitters() { return EMITTERS; }
    public static Map<ResourceLocation, ParticleDefinitions.CloudDefinition> getAllClouds() { return CLOUDS; }
    public static Map<ResourceLocation, MeshDefinition> getAllMeshes() { return MESHES; }

    private static ResourceLocation parse(String raw) {
        return raw.contains(":") ? new ResourceLocation(raw) : new ResourceLocation("fiskheroes", raw);
    }

    private static ResourceLocation loc(String assetPath, String marker, String stripSuffix) {
        String trimmed = assetPath.startsWith("assets/") ? assetPath.substring("assets/".length()) : assetPath;
        int slash = trimmed.indexOf('/');
        String ns = slash > 0 ? trimmed.substring(0, slash) : "fiskheroes";
        int idx = assetPath.indexOf(marker);
        String slug = idx >= 0 ? assetPath.substring(idx + marker.length()) : trimmed;
        if (!stripSuffix.isEmpty() && slug.endsWith(stripSuffix)) {
            slug = slug.substring(0, slug.length() - stripSuffix.length());
        }
        return new ResourceLocation(ns, slug);
    }

    private static void loadArray(@Nullable JsonArray arr, java.util.function.Consumer<String> consumer) {
        if (arr == null) return;
        for (JsonElement el : arr) {
            consumer.accept(el.getAsString());
        }
    }

    @Nullable
    private static InputStream openClasspath(String path) {
        String normalized = path.startsWith("/") ? path.substring(1) : path;
        return com.fiskmods.heroes.pack.ExternalPacks.open(normalized);
    }

    @Nullable
    private static String readClasspathText(String path) {
        try (InputStream in = openClasspath(path)) {
            return in == null ? null : new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return null;
        }
    }
}
