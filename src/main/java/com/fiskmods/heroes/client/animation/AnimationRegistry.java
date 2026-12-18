package com.fiskmods.heroes.client.animation;

import com.fiskmods.fsk.FskAnimation;
import com.fiskmods.fsk.FskParser;
import com.fiskmods.fsk.FskScript;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Loads and caches {@code .fsk} and {@code .anim.json} animations from classpath and optional external packs.
 */
public final class AnimationRegistry {
    private static final String INDEX_PATH = "assets/fiskheroes/data/renderpack_index.json";
    private static volatile Map<ResourceLocation, FskAnimation> ANIMATIONS = Collections.emptyMap();

    private AnimationRegistry() {}

    public static synchronized List<String> loadFromClasspath() {
        return loadFromClasspathAndDirectory(null);
    }

    public static synchronized List<String> loadFromClasspathAndDirectory(@Nullable Path externalPacksDir) {
        List<String> errors = new ArrayList<>();
        Map<ResourceLocation, FskScript> scripts = new LinkedHashMap<>();
        Map<ResourceLocation, FskAnimation> anims = new LinkedHashMap<>();

        String indexText = readClasspathText(INDEX_PATH);
        if (indexText == null) {
            errors.add("Missing classpath resource: " + INDEX_PATH);
            ANIMATIONS = Collections.emptyMap();
            return errors;
        }

        JsonObject index = JsonParser.parseString(indexText).getAsJsonObject();

        // 1. Load all raw .fsk scripts first
        JsonArray fskArr = index.getAsJsonArray("animations");
        if (fskArr != null) {
            for (JsonElement el : fskArr) {
                String path = el.getAsString();
                try {
                    String content = readClasspathText(path);
                    if (content == null) {
                        errors.add("Missing animation script: " + path);
                        continue;
                    }
                    ResourceLocation id = locationFromAnimationPath(path, ".fsk");
                    FskScript parsed = FskParser.parse(path, content);
                    scripts.put(id, parsed);
                    anims.put(id, new FskAnimation(id.toString(), List.of(parsed)));
                } catch (Exception e) {
                    errors.add("FSK parse error (" + path + "): " + e.getMessage());
                }
            }
        }

        // 2. Compose .anim.json animations
        JsonArray jsonArr = index.getAsJsonArray("animJson");
        if (jsonArr != null) {
            for (JsonElement el : jsonArr) {
                String path = el.getAsString();
                try {
                    String content = readClasspathText(path);
                    if (content == null) {
                        errors.add("Missing anim.json: " + path);
                        continue;
                    }
                    ResourceLocation id = locationFromAnimationPath(path, "");
                    ResourceLocation baseId = locationFromAnimationPath(path, ".anim.json");
                    FskAnimation composite = parseAnimJson(id, content, scripts, externalPacksDir);
                    anims.put(id, composite);
                    anims.put(baseId, composite);
                } catch (Exception e) {
                    errors.add("anim.json error (" + path + "): " + e.getMessage());
                }
            }
        }

        ANIMATIONS = Collections.unmodifiableMap(anims);
        return errors;
    }

    private static FskAnimation parseAnimJson(
            ResourceLocation id,
            String json,
            Map<ResourceLocation, FskScript> scripts,
            @Nullable Path externalPacksDir
    ) {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        List<FskScript> chain = new ArrayList<>();
        if (root.has("inputs") && root.get("inputs").isJsonArray()) {
            for (JsonElement el : root.getAsJsonArray("inputs")) {
                ResourceLocation ref = parseLocation(el.getAsString());
                FskScript script = scripts.get(ref);
                if (script == null) {
                    script = loadSingleScript(ref, externalPacksDir);
                }
                if (script == null) {
                    throw new IllegalStateException("Missing referenced .fsk input: " + ref + " in " + id);
                }
                chain.add(script);
            }
        }
        return new FskAnimation(id.toString(), chain);
    }

    @Nullable
    public static FskAnimation get(String rawId) {
        if (rawId == null || rawId.isBlank()) {
            return null;
        }
        return get(parseLocation(rawId));
    }

    @Nullable
    public static FskAnimation get(ResourceLocation id) {
        if (id == null) {
            return null;
        }
        FskAnimation cached = ANIMATIONS.get(id);
        if (cached != null) {
            return cached;
        }
        // On-demand fallback from classpath
        if (id.getPath().endsWith(".anim.json")) {
            String path = "assets/" + id.getNamespace() + "/models/animations/" + id.getPath();
            String json = readClasspathText(path);
            if (json != null) {
                return parseAnimJson(id, json, Collections.emptyMap(), null);
            }
        } else {
            FskScript script = loadSingleScript(id, null);
            if (script != null) {
                return new FskAnimation(id.toString(), List.of(script));
            }
        }
        return null;
    }

    public static Map<ResourceLocation, FskAnimation> getAll() {
        return ANIMATIONS;
    }

    public static int size() {
        return ANIMATIONS.size();
    }

    @Nullable
    private static FskScript loadSingleScript(ResourceLocation id, @Nullable Path externalPacksDir) {
        String rel = "assets/" + id.getNamespace() + "/models/animations/" + id.getPath();
        if (!rel.endsWith(".fsk")) {
            rel += ".fsk";
        }
        String content = null;
        if (externalPacksDir != null) {
            Path p = externalPacksDir.resolve(rel);
            if (Files.isRegularFile(p)) {
                try {
                    content = Files.readString(p, StandardCharsets.UTF_8);
                } catch (IOException ignored) {
                }
            }
        }
        if (content == null) {
            content = readClasspathText(rel);
        }
        return content == null ? null : FskParser.parse(rel, content);
    }

    private static ResourceLocation locationFromAnimationPath(String path, String stripSuffix) {
        String trimmed = path.startsWith("assets/") ? path.substring("assets/".length()) : path;
        int slash = trimmed.indexOf('/');
        String ns = slash > 0 ? trimmed.substring(0, slash) : "fiskheroes";
        String marker = "/models/animations/";
        int idx = path.indexOf(marker);
        String slug = idx >= 0 ? path.substring(idx + marker.length()) : trimmed;
        if (!stripSuffix.isEmpty() && slug.endsWith(stripSuffix)) {
            slug = slug.substring(0, slug.length() - stripSuffix.length());
        }
        return new ResourceLocation(ns, slug);
    }

    public static ResourceLocation parseLocation(String raw) {
        return raw.contains(":") ? new ResourceLocation(raw) : new ResourceLocation("fiskheroes", raw);
    }

    @Nullable
    private static String readClasspathText(String path) {
        String normalized = path.startsWith("/") ? path.substring(1) : path;
        try (InputStream in = AnimationRegistry.class.getClassLoader().getResourceAsStream(normalized)) {
            if (in == null) {
                return null;
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return null;
        }
    }
}
