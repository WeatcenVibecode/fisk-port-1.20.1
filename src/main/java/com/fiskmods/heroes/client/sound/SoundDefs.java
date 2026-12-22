package com.fiskmods.heroes.client.sound;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.client.pack.RenderScriptEngine;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.Function;
import org.mozilla.javascript.Scriptable;
import org.mozilla.javascript.ScriptableObject;

import javax.annotation.Nullable;
import java.io.BufferedReader;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** Loads the sound event definitions of the resource packs, with {@code parent} inheritance. */
public final class SoundDefs {
    private static final Map<ResourceLocation, Optional<SoundEventDef>> CACHE = new HashMap<>();

    private SoundDefs() {
    }

    public static void clear() {
        CACHE.clear();
    }

    /** The definition of an event id; a plain {@code sounds.json} entry without one plays once as it is. */
    @Nullable
    public static SoundEventDef get(String eventId) {
        ResourceLocation id = ResourceLocation.tryParse(eventId.indexOf(':') < 0 ? FiskHeroesMod.MOD_ID + ":" + eventId : eventId);
        return id == null ? null : CACHE.computeIfAbsent(id, SoundDefs::load).orElse(null);
    }

    private static Optional<SoundEventDef> load(ResourceLocation id) {
        try {
            JsonObject json = read(id, 0);
            if (json == null) {
                return Optional.of(new SoundEventDef(id, id, null, null, null, null, false, true, false, 0, 0, 0, null));
            }
            ResourceLocation sound = json.has("sound") ? ResourceLocation.tryParse(json.get("sound").getAsString()) : null;
            if (sound == null) {
                FiskHeroesMod.LOGGER.warn("[FiskHeroes] Sound event {} has no sound", id);
                return Optional.empty();
            }
            SoundExpression start;
            SoundExpression cont;
            if (json.get("condition") instanceof JsonObject condition) {
                start = SoundExpression.read(condition.get("start"));
                cont = SoundExpression.read(condition.get("continue"));
            } else {
                start = cont = SoundExpression.read(json.get("condition"));
            }
            return Optional.of(new SoundEventDef(id, sound, start, cont,
                    SoundExpression.read(json.get("volume")), SoundExpression.read(json.get("pitch")),
                    flag(json, "loop", false), flag(json, "scale", true), flag(json, "isStatic", false),
                    number(json, "delay"), number(json, "fadeIn"), number(json, "fadeOut"),
                    json.has("override") ? override(json.get("override").getAsString()) : null));
        } catch (Exception e) {
            FiskHeroesMod.LOGGER.warn("[FiskHeroes] Could not read sound event {}: {}", id, e.toString());
            return Optional.empty();
        }
    }

    private static boolean flag(JsonObject json, String key, boolean fallback) {
        return json.has(key) ? json.get(key).getAsBoolean() : fallback;
    }

    private static int number(JsonObject json, String key) {
        return json.has(key) ? (int) json.get(key).getAsDouble() : 0;
    }

    /** The file's own fields, then whatever it lacks from its parents; {@code sound} is never inherited. */
    @Nullable
    private static JsonObject read(ResourceLocation id, int depth) throws Exception {
        var resource = Minecraft.getInstance().getResourceManager()
                .getResource(new ResourceLocation(id.getNamespace(), "events/sounds/" + id.getPath() + ".json"));
        if (resource.isEmpty()) {
            return null;
        }
        JsonObject json;
        try (BufferedReader reader = resource.get().openAsReader()) {
            json = JsonParser.parseReader(reader).getAsJsonObject();
        }
        json.entrySet().removeIf(entry -> entry.getValue().isJsonNull());
        if (json.has("parent") && depth < 8) {
            ResourceLocation parentId = ResourceLocation.tryParse(json.get("parent").getAsString());
            JsonObject parent = parentId == null ? null : read(parentId, depth + 1);
            if (parent != null) {
                for (Map.Entry<String, JsonElement> entry : parent.entrySet()) {
                    if (!entry.getKey().equals("sound") && !entry.getKey().equals("parent") && !json.has(entry.getKey())) {
                        json.add(entry.getKey(), entry.getValue());
                    }
                }
            }
        }
        return json;
    }

    @Nullable
    private static SoundEventDef.Override override(String path) throws Exception {
        ResourceLocation id = new ResourceLocation(path);
        var resource = Minecraft.getInstance().getResourceManager()
                .getResource(new ResourceLocation(id.getNamespace(), "events/sounds/" + id.getPath() + ".js"));
        if (resource.isEmpty()) {
            FiskHeroesMod.LOGGER.warn("[FiskHeroes] Missing sound script {}", path);
            return null;
        }
        String source;
        try (BufferedReader reader = resource.get().openAsReader()) {
            source = reader.lines().collect(Collectors.joining("\n"));
        }
        Context cx = RenderScriptEngine.enterContext();
        try {
            ScriptableObject globals = SoundExpression.Scripts.globals(cx);
            Scriptable scope = cx.newObject(globals);
            scope.setPrototype(globals);
            scope.setParentScope(null);
            cx.evaluateString(scope, source, path, 1, null);
            return ScriptableObject.getProperty(scope, "continuePlaying") instanceof Function function
                    ? new SoundEventDef.Override(scope, function) : null;
        } finally {
            Context.exit();
        }
    }
}
