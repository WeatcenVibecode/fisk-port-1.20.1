package com.fiskmods.bookapi;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.stream.JsonReader;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;

/**
 * Lenient JSON parser for FiskHeroes book and chapter definitions (handles // comments).
 */
public final class BookParser {
    private BookParser() {}

    public static JsonObject parseLenientObject(String json) {
        JsonReader reader = new JsonReader(new StringReader(json));
        reader.setLenient(true);
        JsonElement el = JsonParser.parseReader(reader);
        if (!el.isJsonObject()) {
            throw new IllegalArgumentException("Expected JSON object at root of book file");
        }
        return el.getAsJsonObject();
    }

    public static BookChapter parseChapter(String chapterId, String assetPath, String json) {
        JsonObject root = parseLenientObject(json);
        String name = root.has("name") ? root.get("name").getAsString() : chapterId;
        List<BookPage> pages = parsePages(root.getAsJsonArray("pages"));
        return new BookChapter(chapterId, name, assetPath, pages);
    }

    public static RootBookData parseRootBook(String json) {
        JsonObject root = parseLenientObject(json);
        List<BookPage> pages = parsePages(root.getAsJsonArray("pages"));
        List<String> chapters = new ArrayList<>();
        if (root.has("chapters") && root.get("chapters").isJsonArray()) {
            for (JsonElement el : root.getAsJsonArray("chapters")) {
                if (el.isJsonPrimitive()) {
                    chapters.add(el.getAsString());
                }
            }
        }
        ResourceLocation background = null;
        if (root.has("background") && root.get("background").isJsonPrimitive()) {
            background = ResourceLocation.tryParse(root.get("background").getAsString());
        }
        return new RootBookData(pages, chapters, background);
    }

    public static List<BookPage> parsePages(@Nullable JsonArray arr) {
        if (arr == null) {
            return List.of();
        }
        List<BookPage> pages = new ArrayList<>(arr.size());
        for (JsonElement el : arr) {
            if (!el.isJsonObject()) continue;
            JsonObject obj = el.getAsJsonObject();
            String id = getStringOrNull(obj, "id");
            String header = getStringOrNull(obj, "header");
            String text = obj.has("text") && obj.get("text").isJsonPrimitive() ? obj.get("text").getAsString() : "";
            List<BookExtra> extras = parseExtras(obj.getAsJsonArray("extra"));
            pages.add(new BookPage(id, header, text, extras));
        }
        return pages;
    }

    private static List<BookExtra> parseExtras(@Nullable JsonArray arr) {
        if (arr == null) {
            return List.of();
        }
        List<BookExtra> extras = new ArrayList<>(arr.size());
        for (JsonElement el : arr) {
            if (!el.isJsonObject()) continue;
            JsonObject obj = el.getAsJsonObject();
            String type = getStringOrNull(obj, "type");
            String value = getStringOrNull(obj, "value");
            String align = getStringOrNull(obj, "align");
            float scale = obj.has("scale") && obj.get("scale").isJsonPrimitive() ? obj.get("scale").getAsFloat() : 1.0f;

            List<Float> pos = new ArrayList<>(2);
            if (obj.has("pos") && obj.get("pos").isJsonArray()) {
                for (JsonElement p : obj.getAsJsonArray("pos")) {
                    if (p.isJsonPrimitive()) {
                        pos.add(p.getAsFloat());
                    }
                }
            }
            List<String> ingredients = new ArrayList<>();
            if (obj.has("ingredients") && obj.get("ingredients").isJsonArray()) {
                for (JsonElement ing : obj.getAsJsonArray("ingredients")) {
                    if (ing.isJsonPrimitive()) {
                        ingredients.add(ing.getAsString());
                    }
                }
            }
            extras.add(new BookExtra(type, value, align, pos, scale, ingredients));
        }
        return extras;
    }

    @Nullable
    private static String getStringOrNull(JsonObject obj, String key) {
        if (obj.has(key) && obj.get(key).isJsonPrimitive()) {
            return obj.get(key).getAsString();
        }
        return null;
    }

    public record RootBookData(
            List<BookPage> introPages,
            List<String> chapterPaths,
            @Nullable ResourceLocation background
    ) {}

    private static final class JsonObjectHelper {
        private JsonObjectHelper() {}
    }
}
