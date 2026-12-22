package com.fiskmods.heroes.pack;

import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroRegistry;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;

import javax.annotation.Nullable;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Item icons for the suits of hero packs, which have no drawn ones: the front of each piece cut out of the suit's own
 * textures. They follow the built in icons in the {@code hero_index} overrides of the four armour items.
 */
public final class PackIcons {
    private static final String[] PIECES = {"helmet", "chestplate", "leggings", "boots"};

    private PackIcons() {}

    /** Heroes without a built in icon, in the order their indices are given. */
    public static List<String> heroes(java.util.Set<String> builtIn) {
        return HeroRegistry.getAll().stream().map(Hero::getId).map(Object::toString)
                .filter(id -> !builtIn.contains(id)).sorted().toList();
    }

    /** Hands the models, textures and the extended item models to {@code out} as path and content. */
    static void generate(BiConsumer<String, byte[]> out) {
        JsonObject builtIn = json("assets/fiskheroes/data/hero_item_icons.json");
        if (builtIn == null) {
            return;
        }
        int index = builtIn.entrySet().stream().mapToInt(e -> e.getValue().getAsInt()).max().orElse(0);
        List<String> extra = heroes(builtIn.keySet());
        if (extra.isEmpty()) {
            return;
        }
        JsonObject[] items = new JsonObject[PIECES.length];
        for (int piece = 0; piece < PIECES.length; piece++) {
            items[piece] = json("assets/fiskheroes/models/item/superhero_" + PIECES[piece] + ".json");
            if (items[piece] == null) {
                return;
            }
        }
        for (String hero : extra) {
            index++;
            int colon = hero.indexOf(':');
            String renderer = "assets/" + hero.substring(0, colon) + "/renderers/heroes/" + hero.substring(colon + 1) + ".js";
            try (NativeImage layer1 = texture(renderer, "layer1", 0); NativeImage layer2 = texture(renderer, "layer2", 0)) {
                if (layer1 == null) {
                    continue;
                }
                for (int piece = 0; piece < PIECES.length; piece++) {
                    String name = "pack_" + index + "_" + piece;
                    try (NativeImage icon = icon(piece, piece == 2 && layer2 != null ? layer2 : layer1)) {
                        out.accept("assets/fiskheroes/textures/item/heroes/" + name + ".png", icon.asByteArray());
                    }
                    out.accept("assets/fiskheroes/models/item/heroes/" + name + ".json",
                            ("{\"parent\":\"minecraft:item/generated\",\"textures\":{\"layer0\":\"fiskheroes:item/heroes/"
                                    + name + "\"}}").getBytes(StandardCharsets.UTF_8));
                    JsonObject override = new JsonObject();
                    JsonObject predicate = new JsonObject();
                    predicate.addProperty("fiskheroes:hero_index", index);
                    override.add("predicate", predicate);
                    override.addProperty("model", "fiskheroes:item/heroes/" + name);
                    JsonArray overrides = items[piece].getAsJsonArray("overrides");
                    overrides.add(override);
                }
            } catch (Exception e) {
                com.fiskmods.heroes.FiskHeroesMod.LOGGER.warn("[FiskHeroes] No item icons for {}: {}", hero, e.toString());
            }
        }
        for (int piece = 0; piece < PIECES.length; piece++) {
            out.accept("assets/fiskheroes/models/item/superhero_" + PIECES[piece] + ".json",
                    items[piece].toString().getBytes(StandardCharsets.UTF_8));
        }
    }

    private static NativeImage icon(int piece, NativeImage skin) {
        NativeImage icon = new NativeImage(16, 16, true);
        switch (piece) {
            case 0 -> {
                copy(skin, icon, 8, 8, 8, 8, 0, 0, 2);
                copy(skin, icon, 40, 8, 8, 8, 0, 0, 2);
            }
            case 1 -> {
                copy(skin, icon, 20, 20, 8, 12, 4, 2, 1);
                copy(skin, icon, 44, 20, 4, 12, 0, 2, 1);
                copy(skin, icon, 44, 20, 4, 12, 12, 2, 1);
            }
            case 2 -> {
                copy(skin, icon, 4, 20, 4, 12, 4, 2, 1);
                copy(skin, icon, 4, 20, 4, 12, 8, 2, 1);
            }
            default -> {
                copy(skin, icon, 4, 26, 4, 6, 3, 8, 1);
                copy(skin, icon, 4, 26, 4, 6, 9, 8, 1);
            }
        }
        return icon;
    }

    /** Draws a part given in pixels of a 64 wide skin, keeping what is already there under its holes. */
    private static void copy(NativeImage from, NativeImage to, int u, int v, int width, int height, int x, int y, int scale) {
        int hd = Math.max(1, from.getWidth() / 64);
        for (int i = 0; i < width * scale; i++) {
            for (int j = 0; j < height * scale; j++) {
                int sx = (u + i / scale) * hd;
                int sy = (v + j / scale) * hd;
                if (sx >= from.getWidth() || sy >= from.getHeight()) {
                    continue;
                }
                int pixel = from.getPixelRGBA(sx, sy);
                if ((pixel >>> 24) > 16) {
                    to.setPixelRGBA(x + i, y + j, pixel);
                }
            }
        }
    }

    /** The texture a renderer script, or the one it extends, names for a layer. */
    @Nullable
    private static NativeImage texture(String renderer, String layer, int depth) throws java.io.IOException {
        String script = text(renderer);
        if (script == null || depth > 4) {
            return null;
        }
        Matcher named = Pattern.compile("\"" + layer + "\"\\s*:\\s*\"([a-z0-9_.-]+):([a-z0-9_./-]+)\"").matcher(script);
        if (named.find()) {
            try (InputStream in = ExternalPacks.open("assets/" + named.group(1) + "/textures/heroes/" + named.group(2) + ".png")) {
                return in == null ? null : NativeImage.read(in);
            }
        }
        Matcher parent = Pattern.compile("extend\\(\\s*\"([a-z0-9_.-]+):([a-z0-9_./-]+)\"").matcher(script);
        return parent.find()
                ? texture("assets/" + parent.group(1) + "/renderers/heroes/" + parent.group(2) + ".js", layer, depth + 1)
                : null;
    }

    @Nullable
    private static String text(String path) throws java.io.IOException {
        try (InputStream in = ExternalPacks.open(path)) {
            return in == null ? null : new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Nullable
    private static JsonObject json(String path) {
        try {
            String text = text(path);
            return text == null ? null : JsonParser.parseString(text).getAsJsonObject();
        } catch (Exception e) {
            com.fiskmods.heroes.FiskHeroesMod.LOGGER.warn("[FiskHeroes] Could not read {}: {}", path, e.toString());
            return null;
        }
    }
}
