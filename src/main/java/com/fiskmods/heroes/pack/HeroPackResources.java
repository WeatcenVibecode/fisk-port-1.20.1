package com.fiskmods.heroes.pack;

import com.google.gson.JsonObject;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.AbstractPackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraftforge.event.AddPackFindersEvent;

import javax.annotation.Nullable;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * The textures, sounds and names of the hero packs, offered to the game as one resource pack. The 1.7.10
 * {@code .lang} files are turned into the {@code .json} the game now reads.
 */
public final class HeroPackResources extends AbstractPackResources {
    private static final String ID = "fiskheroes_heropacks";

    private final Map<String, IoSupplier<InputStream>> files = new LinkedHashMap<>();

    private HeroPackResources() {
        super(ID, true);
        for (ExternalPacks.Pack pack : ExternalPacks.packs()) {
            pack.files().forEach((path, file) -> {
                if (!path.startsWith("assets/") || !valid(path)) {
                    return;
                }
                if (path.endsWith(".lang")) {
                    lang(path, file);
                } else {
                    files.put(path, () -> Files.newInputStream(file));
                }
            });
        }
        PackIcons.generate((path, bytes) -> files.put(path, () -> new ByteArrayInputStream(bytes)));
    }

    /** Client resources of the hero packs, if there are any. */
    public static void register(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.CLIENT_RESOURCES || ExternalPacks.packs().isEmpty()) {
            return;
        }
        event.addRepositorySource(consumer -> {
            Pack pack = Pack.readMetaAndCreate(ID, Component.literal("Fisk's Superheroes HeroPacks"), true,
                    id -> new HeroPackResources(), PackType.CLIENT_RESOURCES, Pack.Position.TOP, PackSource.BUILT_IN);
            if (pack != null) {
                consumer.accept(pack);
            }
        });
    }

    private static boolean valid(String path) {
        for (int i = 0; i < path.length(); i++) {
            char c = path.charAt(i);
            if (!(c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '/' || c == '.' || c == '_' || c == '-')) {
                return false;
            }
        }
        return true;
    }

    private void lang(String path, Path file) {
        String target = path.substring(0, path.length() - ".lang".length()) + ".json";
        try {
            JsonObject json = new JsonObject();
            // A later pack adds to the names of an earlier one
            IoSupplier<InputStream> earlier = files.get(target);
            if (earlier != null) {
                try (InputStream in = earlier.get()) {
                    json = com.google.gson.JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8))
                            .getAsJsonObject();
                }
            }
            for (String line : Files.readString(file, StandardCharsets.UTF_8).split("\r?\n")) {
                int eq = line.indexOf('=');
                if (eq > 0 && !line.startsWith("#")) {
                    json.addProperty(line.substring(0, eq).replace("\uFEFF", ""), line.substring(eq + 1));
                }
            }
            byte[] bytes = json.toString().getBytes(StandardCharsets.UTF_8);
            files.put(target, () -> new ByteArrayInputStream(bytes));
        } catch (Exception e) {
            com.fiskmods.heroes.FiskHeroesMod.LOGGER.warn("[FiskHeroes] Bad language file {}: {}", file, e.toString());
        }
    }

    @Nullable
    @Override
    public IoSupplier<InputStream> getRootResource(String... elements) {
        if (elements.length == 1 && "pack.mcmeta".equals(elements[0])) {
            byte[] meta = "{\"pack\":{\"pack_format\":15,\"description\":\"HeroPacks\"}}".getBytes(StandardCharsets.UTF_8);
            return () -> new ByteArrayInputStream(meta);
        }
        return null;
    }

    @Nullable
    @Override
    public IoSupplier<InputStream> getResource(PackType type, ResourceLocation location) {
        return type == PackType.CLIENT_RESOURCES
                ? files.get("assets/" + location.getNamespace() + "/" + location.getPath()) : null;
    }

    @Override
    public void listResources(PackType type, String namespace, String path, ResourceOutput output) {
        if (type != PackType.CLIENT_RESOURCES) {
            return;
        }
        String root = "assets/" + namespace + "/";
        String prefix = root + path + "/";
        files.forEach((file, supplier) -> {
            if (file.startsWith(prefix)) {
                ResourceLocation id = ResourceLocation.tryBuild(namespace, file.substring(root.length()));
                if (id != null) {
                    output.accept(id, supplier);
                }
            }
        });
    }

    @Override
    public Set<String> getNamespaces(PackType type) {
        Set<String> namespaces = new HashSet<>();
        if (type == PackType.CLIENT_RESOURCES) {
            for (String file : files.keySet()) {
                int slash = file.indexOf('/', "assets/".length());
                if (slash > 0) {
                    namespaces.add(file.substring("assets/".length(), slash));
                }
            }
        }
        return namespaces;
    }

    @Override
    public void close() {}
}
