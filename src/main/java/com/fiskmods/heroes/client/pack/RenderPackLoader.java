package com.fiskmods.heroes.client.pack;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.client.animation.AnimationRegistry;
import com.fiskmods.heroes.client.model.RenderAssetsRegistry;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Loads all client render assets (animations, Tabula models, beams, trails, shapes, particles,
 * cape meshes, and all Rhino hero renderer JS scripts) from classpath and optional external packs.
 */
public final class RenderPackLoader {
    private static final String INDEX_PATH = "assets/fiskheroes/data/renderpack_index.json";

    public record LoadReport(
            int renderers,
            int externalModules,
            int animations,
            int tabulaModels,
            int beams,
            int trails,
            int shapes,
            int meshes,
            List<String> errors
    ) {
        public boolean hasErrors() {
            return !errors.isEmpty();
        }
    }

    private RenderPackLoader() {}

    public static LoadReport loadFromClasspath() {
        return loadFromClasspathAndDirectory(null);
    }

    public static synchronized LoadReport loadFromClasspathAndDirectory(@Nullable Path externalPacksDir) {
        List<String> errors = new ArrayList<>();
        errors.addAll(AnimationRegistry.loadFromClasspathAndDirectory(externalPacksDir));
        errors.addAll(RenderAssetsRegistry.loadFromClasspath());

        Map<ResourceLocation, HeroRenderer> renderers = new LinkedHashMap<>();
        int externalCount = 0;

        String indexText = readClasspathText(INDEX_PATH);
        if (indexText == null) {
            errors.add("Missing classpath resource: " + INDEX_PATH);
        } else {
            JsonObject index = JsonParser.parseString(indexText).getAsJsonObject();
            RenderScriptEngine engine = new RenderScriptEngine(RenderPackLoader::readClasspathText);

            JsonArray extArr = index.getAsJsonArray("externalRenderers");
            if (extArr != null) {
                for (JsonElement el : extArr) {
                    String path = el.getAsString();
                    try {
                        String src = readClasspathText(path);
                        if (src == null) {
                            errors.add("Missing external renderer module: " + path);
                            continue;
                        }
                        ResourceLocation id = locFromPath(path, "/renderers/heroes/", ".js");
                        engine.loadExternalModule(id, src);
                        externalCount++;
                    } catch (Exception e) {
                        errors.add("External renderer error (" + path + "): " + e.getMessage());
                    }
                }
            }

            JsonArray renArr = index.getAsJsonArray("renderers");
            if (renArr != null) {
                for (JsonElement el : renArr) {
                    String path = el.getAsString();
                    try {
                        String src = readClasspathText(path);
                        if (src == null) {
                            errors.add("Missing renderer script: " + path);
                            continue;
                        }
                        ResourceLocation id = locFromPath(path, "/renderers/heroes/", ".js");
                        renderers.put(id, engine.loadRenderer(id, src));
                    } catch (Exception e) {
                        errors.add("Renderer script error (" + path + "): " + e.getMessage());
                    }
                }
            }
        }

        if (externalPacksDir != null && Files.isDirectory(externalPacksDir)) {
            loadExternalRenderers(externalPacksDir, renderers, errors);
        }

        HeroRendererRegistry.replaceAll(renderers);
        LoadReport report = new LoadReport(
                renderers.size(),
                externalCount,
                AnimationRegistry.size(),
                RenderAssetsRegistry.getAllTabula().size(),
                RenderAssetsRegistry.getAllBeams().size(),
                RenderAssetsRegistry.getAllTrails().size(),
                RenderAssetsRegistry.getAllShapes().size(),
                RenderAssetsRegistry.getAllMeshes().size(),
                List.copyOf(errors)
        );
        FiskHeroesMod.LOGGER.info(
                "[FiskHeroes] RenderPack loaded: {} hero renderers, {} external modules, {} animations, {} .tbl models ({} errors)",
                report.renderers(), report.externalModules(), report.animations(), report.tabulaModels(), report.errors().size()
        );
        return report;
    }

    private static void loadExternalRenderers(Path packsDir, Map<ResourceLocation, HeroRenderer> out, List<String> errors) {
        try (Stream<Path> packStream = Files.list(packsDir)) {
            packStream.filter(Files::isDirectory).forEach(packRoot -> {
                Path assets = packRoot.resolve("assets");
                if (!Files.isDirectory(assets)) return;

                RenderScriptEngine engine = new RenderScriptEngine(relPath -> {
                    Path p = packRoot.resolve(relPath);
                    if (Files.isRegularFile(p)) {
                        return Files.readString(p, StandardCharsets.UTF_8);
                    }
                    return readClasspathText(relPath);
                });

                try (Stream<Path> nsStream = Files.list(assets)) {
                    nsStream.filter(Files::isDirectory).forEach(nsDir -> {
                        String ns = nsDir.getFileName().toString();
                        Path heroRenderers = nsDir.resolve("renderers/heroes");
                        if (!Files.isDirectory(heroRenderers)) return;
                        try (Stream<Path> files = Files.list(heroRenderers)) {
                            files.filter(p -> Files.isRegularFile(p) && p.getFileName().toString().endsWith(".js")).forEach(file -> {
                                String fn = file.getFileName().toString();
                                String slug = fn.substring(0, fn.length() - ".js".length());
                                ResourceLocation id = new ResourceLocation(ns, slug);
                                try {
                                    out.put(id, engine.loadRenderer(id, Files.readString(file, StandardCharsets.UTF_8)));
                                } catch (Exception e) {
                                    errors.add("External renderer error (" + file + "): " + e.getMessage());
                                }
                            });
                        } catch (IOException e) {
                            errors.add("Failed listing external renderers " + heroRenderers + ": " + e.getMessage());
                        }
                    });
                } catch (IOException e) {
                    errors.add("Failed scanning external pack " + packRoot + ": " + e.getMessage());
                }
            });
        } catch (IOException e) {
            errors.add("Failed listing external packs dir " + packsDir + ": " + e.getMessage());
        }
    }

    private static ResourceLocation locFromPath(String path, String marker, String suffix) {
        String trimmed = path.startsWith("assets/") ? path.substring("assets/".length()) : path;
        int slash = trimmed.indexOf('/');
        String ns = slash > 0 ? trimmed.substring(0, slash) : "fiskheroes";
        int idx = path.indexOf(marker);
        String slug = idx >= 0 ? path.substring(idx + marker.length()) : trimmed;
        if (slug.endsWith(suffix)) {
            slug = slug.substring(0, slug.length() - suffix.length());
        }
        return new ResourceLocation(ns, slug);
    }

    @Nullable
    private static String readClasspathText(String path) {
        String normalized = path.startsWith("/") ? path.substring(1) : path;
        try (InputStream in = RenderPackLoader.class.getClassLoader().getResourceAsStream(normalized)) {
            return in == null ? null : new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return null;
        }
    }
}
