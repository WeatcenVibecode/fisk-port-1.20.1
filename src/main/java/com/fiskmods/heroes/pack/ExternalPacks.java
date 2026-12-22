package com.fiskmods.heroes.pack;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.annotation.Nullable;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

/**
 * HeroPacks as the original reads them: zips (or folders) with {@code heropack.json} and {@code assets/} in the game
 * directory's {@code fiskheroes/} folder ({@code fiskheroes/heropacks/} is read as well). Their files are laid over the
 * built in ones, a later pack over an earlier one. Paths are matched in lower case, as resource locations demand.
 */
public final class ExternalPacks {
    private static final Logger LOGGER = LoggerFactory.getLogger("FiskHeroes/Packs");

    public record Pack(String fileName, JsonObject info, Map<String, Path> files) {
        public String name() {
            return info.has("name") ? info.get("name").getAsString() : fileName;
        }
    }

    private static Path gameDir;
    private static volatile List<Pack> packs;

    private ExternalPacks() {}

    /** Tells where to look and forgets what was found before. Zips already open stay so: textures may still be read. */
    public static synchronized void setGameDir(Path dir) {
        gameDir = dir;
        packs = null;
    }

    public static List<Pack> packs() {
        List<Pack> found = packs;
        return found != null ? found : scan();
    }

    private static synchronized List<Pack> scan() {
        if (packs != null) {
            return packs;
        }
        List<Pack> found = new ArrayList<>();
        if (gameDir != null) {
            Path root = gameDir.resolve("fiskheroes");
            scanFolder(root, found);
            scanFolder(root.resolve("heropacks"), found);
        }
        packs = Collections.unmodifiableList(found);
        return packs;
    }

    private static void scanFolder(Path folder, List<Pack> out) {
        if (!Files.isDirectory(folder)) {
            return;
        }
        List<Path> entries;
        try (Stream<Path> list = Files.list(folder)) {
            entries = list.sorted().toList();
        } catch (IOException e) {
            LOGGER.error("Could not list {}", folder, e);
            return;
        }
        for (Path entry : entries) {
            String name = entry.getFileName().toString();
            boolean zip = Files.isRegularFile(entry)
                    && (name.toLowerCase(Locale.ROOT).endsWith(".zip") || name.toLowerCase(Locale.ROOT).endsWith(".jar"));
            if (!zip && !Files.isDirectory(entry) || name.equals("heropacks") || name.startsWith(".")) {
                continue;
            }
            try {
                Path root = entry;
                if (zip) {
                    // Stays open for as long as the game runs
                    root = FileSystems.newFileSystem(entry, Map.of()).getPath("/");
                }
                root = packRoot(root);
                if (root == null) {
                    LOGGER.warn("Hero pack '{}' has neither heropack.json nor assets/", name);
                    continue;
                }
                out.add(read(name, root));
            } catch (Exception e) {
                LOGGER.error("Could not read hero pack '{}'", name, e);
            }
        }
    }

    /** The pack's top folder: itself, or the single folder a zip was wrapped in. */
    @Nullable
    private static Path packRoot(Path root) throws IOException {
        if (isPackRoot(root)) {
            return root;
        }
        try (Stream<Path> list = Files.list(root)) {
            List<Path> children = list.filter(Files::isDirectory).toList();
            return children.size() == 1 && isPackRoot(children.get(0)) ? children.get(0) : null;
        }
    }

    private static boolean isPackRoot(Path root) {
        return Files.exists(root.resolve("heropack.json")) || Files.isDirectory(root.resolve("assets"));
    }

    private static Pack read(String name, Path root) throws IOException {
        JsonObject info = new JsonObject();
        Path json = root.resolve("heropack.json");
        if (Files.isRegularFile(json)) {
            try {
                info = JsonParser.parseString(Files.readString(json, StandardCharsets.UTF_8)).getAsJsonObject();
            } catch (Exception e) {
                LOGGER.warn("Bad heropack.json in '{}': {}", name, e.toString());
            }
        }
        Map<String, Path> files = new TreeMap<>();
        try (Stream<Path> walk = Files.walk(root)) {
            walk.filter(Files::isRegularFile).forEach(file -> files.put(
                    root.relativize(file).toString().replace('\\', '/').toLowerCase(Locale.ROOT), file));
        }
        LOGGER.info("Found hero pack '{}' with {} files", name, files.size());
        return new Pack(name, info, files);
    }

    /** {@code heropack.json} of the mod itself, then of every hero pack, for what each adds (sounds, profiles). */
    public static List<JsonObject> heropacks() {
        List<JsonObject> all = new ArrayList<>();
        try (InputStream in = ExternalPacks.class.getResourceAsStream("/heropack.json")) {
            if (in != null) {
                all.add(JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject());
            }
        } catch (Exception e) {
            LOGGER.warn("Could not read heropack.json", e);
        }
        for (Pack pack : packs()) {
            all.add(pack.info());
        }
        return all;
    }

    @Nullable
    public static Path find(String path) {
        String key = (path.startsWith("/") ? path.substring(1) : path).toLowerCase(Locale.ROOT);
        List<Pack> all = packs();
        for (int i = all.size() - 1; i >= 0; i--) {
            Path file = all.get(i).files().get(key);
            if (file != null) {
                return file;
            }
        }
        return null;
    }

    /** A resource of a hero pack, else the mod's own. */
    @Nullable
    public static InputStream open(String path) {
        String normalized = path.startsWith("/") ? path.substring(1) : path;
        Path file = find(normalized);
        if (file != null) {
            try {
                return Files.newInputStream(file);
            } catch (IOException e) {
                LOGGER.warn("Could not read {} from a hero pack", normalized, e);
            }
        }
        return ExternalPacks.class.getClassLoader().getResourceAsStream(normalized);
    }

    /** An index of the mod's own files with the matching files of the hero packs added to it. */
    public static JsonObject extendIndex(JsonObject index) {
        Map<String, Map<String, Boolean>> added = new LinkedHashMap<>();
        for (Pack pack : packs()) {
            for (String path : pack.files().keySet()) {
                String key = indexKey(path);
                if (key != null) {
                    added.computeIfAbsent(key, k -> new LinkedHashMap<>()).put(path, true);
                }
            }
        }
        added.forEach((key, paths) -> {
            JsonArray merged = new JsonArray();
            java.util.Set<String> seen = new java.util.LinkedHashSet<>();
            if (index.has(key)) {
                for (JsonElement el : index.getAsJsonArray(key)) {
                    seen.add(el.getAsString());
                }
            }
            seen.addAll(paths.keySet());
            seen.forEach(merged::add);
            index.add(key, merged);
        });
        return index;
    }

    /** Which list of the hero or render pack index a file belongs to. */
    @Nullable
    static String indexKey(String path) {
        int slash = path.indexOf('/', "assets/".length());
        if (!path.startsWith("assets/") || slash < 0) {
            return null;
        }
        String local = path.substring(slash + 1);
        if (local.startsWith("textures/")) {
            return local.endsWith(".png") ? "heroTextures" : null;
        }
        boolean json = local.endsWith(".json");
        boolean js = local.endsWith(".js");
        if (local.startsWith("data/heroes/external/")) {
            return js ? "externalHeroes" : null;
        }
        if (local.startsWith("data/heroes/")) {
            return js ? "heroes" : null;
        }
        if (local.startsWith("data/powers/")) {
            return json ? "powers" : null;
        }
        if (local.startsWith("data/augments/")) {
            return json ? "augments" : null;
        }
        if (local.startsWith("data/fabricator/nodes/")) {
            return json ? "fabricatorNodes" : null;
        }
        if (local.startsWith("renderers/heroes/external/")) {
            return js ? "externalRenderers" : null;
        }
        if (local.startsWith("renderers/heroes/")) {
            return js ? "renderers" : null;
        }
        if (local.startsWith("models/animations/")) {
            return local.endsWith(".fsk") ? "animations" : local.endsWith(".anim.json") ? "animJson" : null;
        }
        if (local.startsWith("models/tabula/")) {
            return local.endsWith(".tbl") ? "tabula" : null;
        }
        if (local.startsWith("models/mesh/")) {
            return js || local.endsWith(".mesh.json") ? "mesh" : null;
        }
        if (local.startsWith("models/particles/emitters/")) {
            return json ? "particles" : null;
        }
        for (String kind : new String[]{"beams", "trails", "clouds", "shapes"}) {
            if (local.startsWith("models/" + kind + "/")) {
                return json ? kind : null;
            }
        }
        if (local.startsWith("models/heroes/")) {
            return json ? "heroModels" : null;
        }
        return null;
    }
}
