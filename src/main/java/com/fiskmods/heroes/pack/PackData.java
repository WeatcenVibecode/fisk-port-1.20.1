package com.fiskmods.heroes.pack;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The data variables hero packs declare in {@code heropack.json} ({@code dataVars}), known to scripts as
 * {@code <domain>:dyn/<name>}: what an unset one reads as, and which are cleared with the suit.
 */
public final class PackData {
    private static volatile Map<String, Object> defaults;
    private static volatile List<String> withSuit;

    private PackData() {}

    public static void forget() {
        defaults = null;
        withSuit = null;
    }

    @Nullable
    public static Object defaultOf(String key) {
        return read().get(key);
    }

    /** Variables marked {@code resetWithoutSuit}. */
    public static List<String> resetWithoutSuit() {
        read();
        return withSuit;
    }

    private static synchronized Map<String, Object> read() {
        if (defaults != null) {
            return defaults;
        }
        Map<String, Object> found = new HashMap<>();
        List<String> reset = new ArrayList<>();
        for (ExternalPacks.Pack pack : ExternalPacks.packs()) {
            JsonObject info = pack.info();
            if (!info.has("domain") || !info.has("dataVars") || !info.get("dataVars").isJsonObject()) {
                continue;
            }
            String domain = info.get("domain").getAsString();
            for (Map.Entry<String, JsonElement> var : info.getAsJsonObject("dataVars").entrySet()) {
                String key = domain + ":dyn/" + var.getKey();
                JsonElement spec = var.getValue();
                if (spec.isJsonObject()) {
                    JsonObject def = spec.getAsJsonObject();
                    if (def.has("resetWithoutSuit") && def.get("resetWithoutSuit").getAsBoolean()) {
                        reset.add(key);
                    }
                    spec = def.get("type");
                }
                String type = spec != null && spec.isJsonPrimitive() ? spec.getAsString() : "";
                found.put(key, "BOOLEAN".equals(type) ? (Object) false : "STRING".equals(type) ? "" : (Object) 0);
            }
        }
        withSuit = reset;
        defaults = found;
        return found;
    }
}
