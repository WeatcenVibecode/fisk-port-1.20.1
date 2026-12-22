package com.fiskmods.heroes.client.render;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.client.pack.HeroRenderer;
import com.fiskmods.heroes.client.pack.RenderEntityProxy;
import com.fiskmods.heroes.client.pack.RenderScriptEngine;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.Script;
import org.mozilla.javascript.Scriptable;
import org.mozilla.javascript.ScriptableObject;

import javax.annotation.Nullable;
import java.awt.Color;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Evaluates FiskHeroes {@code *.tx.json} dynamic texture recipes (both string-template selectors
 * and {@code XOR} / {@code OR} / {@code STITCH} / {@code HUE} texture transforms) on the client
 * and caches generated {@link DynamicTexture}s for animated suit/nanite transformations and mask toggles.
 */
public final class DynamicTxTextureManager {
    private static final Map<ResourceLocation, Optional<TxSpec>> SPEC_CACHE = new ConcurrentHashMap<>();
    private static final Map<ResourceLocation, ResourceLocation> GENERATED_CACHE = new ConcurrentHashMap<>();
    private static final Map<ResourceLocation, Optional<StitcherSpec>> STITCHER_CACHE = new ConcurrentHashMap<>();
    private static final Set<ResourceLocation> GENERATED_IDS = ConcurrentHashMap.newKeySet();

    private static volatile Scriptable sharedScope;

    private DynamicTxTextureManager() {}

    public static void clearCache() {
        SPEC_CACHE.clear();
        GENERATED_CACHE.clear();
        STITCHER_CACHE.clear();
        GENERATED_IDS.clear();
    }

    public static boolean isGenerated(@Nullable ResourceLocation id) {
        return id != null && GENERATED_IDS.contains(id);
    }

    public static ResourceLocation resolve(ResourceLocation baseTexture, RenderEntityProxy proxy) {
        if (baseTexture == null || proxy == null) {
            return baseTexture;
        }
        // Only a "x.tx.json" reference, or a name with no png of its own, is generated from its description
        String path = baseTexture.getPath();
        if (path.endsWith(".tx.json")) {
            baseTexture = sibling(baseTexture, ".tx.json", ".png");
        } else if (Minecraft.getInstance().getResourceManager().getResource(baseTexture).isPresent()) {
            return baseTexture;
        }
        Optional<TxSpec> specOpt = getSpec(baseTexture);
        if (specOpt.isEmpty()) {
            return baseTexture;
        }

        TxSpec spec = specOpt.get();
        Map<String, String> vars = evaluateGetters(spec, proxy);

        if (spec.directTemplate != null) {
            String resolved = substitute(spec.directTemplate, vars);
            return HeroRenderer.normalizeHeroTextureLocation(resolved);
        }

        String resolvedOut = substitute(spec.outTemplate, vars);
        ResourceLocation outId = toGeneratedTextureId(resolvedOut);
        if (GENERATED_CACHE.containsKey(outId)) {
            return outId;
        }

        ResourceManager resourceManager = Minecraft.getInstance().getResourceManager();
        NativeImage baseImg = loadNativeImage(resourceManager, HeroRenderer.normalizeHeroTextureLocation(substitute(spec.inTemplate, vars)));
        if (baseImg == null) {
            return baseTexture;
        }

        try {
            for (TxTransform transform : spec.transforms) {
                String supplyVal = substitute(transform.supplyTemplate, vars);
                if ("HUE".equalsIgnoreCase(transform.operation)) {
                    float degrees = parseFloatSafe(supplyVal, 0.0f);
                    if (Math.abs(degrees) > 1e-3f) {
                        applyHueShift(baseImg, degrees);
                    }
                    continue;
                }

                if ("STITCH".equalsIgnoreCase(transform.operation)) {
                    Optional<StitcherSpec> stitchOpt = getStitcher(supplyVal);
                    if (stitchOpt.isPresent()) {
                        NativeImage stitched = applyStitch(baseImg, stitchOpt.get());
                        baseImg.close();
                        baseImg = stitched;
                        continue;
                    }
                }

                ResourceLocation supplyLoc = HeroRenderer.normalizeHeroTextureLocation(supplyVal);
                try (NativeImage supplyImg = loadNativeImage(resourceManager, supplyLoc)) {
                    if (supplyImg == null) {
                        continue;
                    }
                    if ("XOR".equalsIgnoreCase(transform.operation)) {
                        applyXor(baseImg, supplyImg);
                    } else if ("OR".equalsIgnoreCase(transform.operation) || "STITCH".equalsIgnoreCase(transform.operation)) {
                        applyOr(baseImg, supplyImg);
                    }
                }
            }

            DynamicTexture dynTex = new DynamicTexture(baseImg);
            Minecraft.getInstance().getTextureManager().register(outId, dynTex);
            GENERATED_IDS.add(outId);
            GENERATED_CACHE.put(outId, outId);
            return outId;
        } catch (Exception e) {
            baseImg.close();
            FiskHeroesMod.LOGGER.warn("[FiskHeroes] Failed generating dynamic texture {}: {}", outId, e.getMessage());
            return baseTexture;
        }
    }

    private static ResourceLocation sibling(ResourceLocation texture, String suffix, String replacement) {
        String path = texture.getPath();
        return new ResourceLocation(texture.getNamespace(), path.substring(0, path.length() - suffix.length()) + replacement);
    }

    private static Optional<TxSpec> getSpec(ResourceLocation baseTexture) {
        return SPEC_CACHE.computeIfAbsent(baseTexture, loc -> {
            String path = loc.getPath();
            if (!path.endsWith(".png")) {
                return Optional.empty();
            }
            String txPath = path.substring(0, path.length() - ".png".length()) + ".tx.json";
            ResourceLocation txLoc = new ResourceLocation(loc.getNamespace(), txPath);
            ResourceManager rm = Minecraft.getInstance().getResourceManager();
            Optional<Resource> res = rm.getResource(txLoc);
            if (res.isEmpty()) {
                return Optional.empty();
            }
            try (InputStream in = res.get().open();
                 InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                return Optional.ofNullable(parseSpec(txLoc, root));
            } catch (Exception e) {
                FiskHeroesMod.LOGGER.warn("[FiskHeroes] Failed parsing {}: {}", txLoc, e.getMessage());
                return Optional.empty();
            }
        });
    }

    private static Optional<StitcherSpec> getStitcher(String rawId) {
        ResourceLocation rl = rawId.contains(":") ? new ResourceLocation(rawId) : new ResourceLocation(FiskHeroesMod.MOD_ID, rawId);
        String path = rl.getPath();
        if (!path.startsWith("textures/")) {
            path = "textures/stitchers/" + path;
        }
        if (!path.endsWith(".json")) {
            path = path + ".json";
        }
        ResourceLocation stitchLoc = new ResourceLocation(rl.getNamespace(), path);
        return STITCHER_CACHE.computeIfAbsent(stitchLoc, loc -> {
            ResourceManager rm = Minecraft.getInstance().getResourceManager();
            Optional<Resource> res = rm.getResource(loc);
            if (res.isEmpty()) {
                return Optional.empty();
            }
            try (InputStream in = res.get().open();
                 InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                int width = 64;
                int height = 32;
                if (root.has("dimensions") && root.get("dimensions").isJsonArray()) {
                    JsonArray dims = root.getAsJsonArray("dimensions");
                    if (dims.size() >= 2) {
                        width = Math.max(1, dims.get(0).getAsInt());
                        height = Math.max(1, dims.get(1).getAsInt());
                    }
                }
                List<StitchEntry> entries = new ArrayList<>();
                if (root.has("stitch") && root.get("stitch").isJsonArray()) {
                    for (JsonElement el : root.getAsJsonArray("stitch")) {
                        if (!el.isJsonObject()) continue;
                        JsonObject o = el.getAsJsonObject();
                        if (!o.has("size") || !o.has("from") || !o.has("to")) continue;
                        JsonArray sz = o.getAsJsonArray("size");
                        JsonArray fr = o.getAsJsonArray("from");
                        JsonArray to = o.getAsJsonArray("to");
                        List<String> transforms = new ArrayList<>();
                        if (o.has("transforms") && o.get("transforms").isJsonArray()) {
                            for (JsonElement t : o.getAsJsonArray("transforms")) {
                                transforms.add(t.getAsString());
                            }
                        }
                        entries.add(new StitchEntry(
                                sz.get(0).getAsInt(), sz.get(1).getAsInt(),
                                fr.get(0).getAsInt(), fr.get(1).getAsInt(),
                                to.get(0).getAsInt(), to.get(1).getAsInt(),
                                Collections.unmodifiableList(transforms)
                        ));
                    }
                }
                return Optional.of(new StitcherSpec(width, height, Collections.unmodifiableList(entries)));
            } catch (Exception e) {
                FiskHeroesMod.LOGGER.warn("[FiskHeroes] Failed parsing stitcher {}: {}", loc, e.getMessage());
                return Optional.empty();
            }
        });
    }

    @Nullable
    private static TxSpec parseSpec(ResourceLocation txLoc, JsonObject root) {
        if (!root.has("texture")) {
            return null;
        }
        String directTemplate = null;
        String inTemplate = null;
        String outTemplate = null;
        List<TxTransform> transforms = new ArrayList<>();

        JsonElement texEl = root.get("texture");
        if (texEl.isJsonPrimitive()) {
            directTemplate = texEl.getAsString();
        } else if (texEl.isJsonObject()) {
            JsonObject texObj = texEl.getAsJsonObject();
            if (!texObj.has("in") || !texObj.has("out")) {
                return null;
            }
            inTemplate = texObj.get("in").getAsString();
            outTemplate = texObj.get("out").getAsString();

            if (texObj.has("transform") && texObj.get("transform").isJsonArray()) {
                for (JsonElement el : texObj.getAsJsonArray("transform")) {
                    if (!el.isJsonObject()) continue;
                    JsonObject tObj = el.getAsJsonObject();
                    String op = tObj.has("operation") ? tObj.get("operation").getAsString() : "";
                    String supply = tObj.has("supply") ? tObj.get("supply").getAsString() : "";
                    if (!op.isEmpty()) {
                        transforms.add(new TxTransform(op, supply));
                    }
                }
            }
        } else {
            return null;
        }

        Map<String, TxGetter> getters = new LinkedHashMap<>();
        if (root.has("getters") && root.get("getters").isJsonObject()) {
            JsonObject gObj = root.getAsJsonObject("getters");
            for (Map.Entry<String, JsonElement> entry : gObj.entrySet()) {
                if (!entry.getValue().isJsonObject()) continue;
                JsonObject def = entry.getValue().getAsJsonObject();
                String keyExpr = def.has("key") ? def.get("key").getAsString() : "";
                if (keyExpr.isEmpty()) continue;

                int min = Integer.MIN_VALUE;
                int max = Integer.MAX_VALUE;
                int step = 1;
                List<Integer> discreteInts = null;
                List<String> discreteStrings = null;

                if (def.has("values")) {
                    JsonElement vals = def.get("values");
                    if (vals.isJsonObject()) {
                        JsonObject vObj = vals.getAsJsonObject();
                        if (vObj.has("min")) min = vObj.get("min").getAsInt();
                        if (vObj.has("max")) max = vObj.get("max").getAsInt();
                        if (vObj.has("step")) step = Math.max(1, vObj.get("step").getAsInt());
                    } else if (vals.isJsonArray()) {
                        JsonArray arr = vals.getAsJsonArray();
                        boolean allNums = true;
                        for (JsonElement item : arr) {
                            if (!item.isJsonPrimitive() || !item.getAsJsonPrimitive().isNumber()) {
                                allNums = false;
                                break;
                            }
                        }
                        if (allNums) {
                            discreteInts = new ArrayList<>(arr.size());
                            for (JsonElement item : arr) {
                                discreteInts.add(item.getAsInt());
                            }
                        } else {
                            discreteStrings = new ArrayList<>(arr.size());
                            for (JsonElement item : arr) {
                                if (item.isJsonPrimitive()) {
                                    discreteStrings.add(item.getAsString());
                                }
                            }
                        }
                    }
                }

                Script compiled = compileGetterScript(txLoc + "#" + entry.getKey(), keyExpr);
                getters.put(entry.getKey(), new TxGetter(keyExpr, compiled, min, max, step, discreteInts, discreteStrings));
            }
        }

        return new TxSpec(directTemplate, inTemplate, outTemplate, Collections.unmodifiableList(transforms), Collections.unmodifiableMap(getters));
    }

    @Nullable
    private static Script compileGetterScript(String sourceName, String keyExpr) {
        if (keyExpr.contains(":") && !keyExpr.contains("entity.") && !keyExpr.contains("(")) {
            return null;
        }
        Context cx = RenderScriptEngine.enterContext();
        try {
            if (sharedScope == null) {
                sharedScope = cx.initStandardObjects();
            }
            return cx.compileString(keyExpr, sourceName, 1, null);
        } catch (Exception e) {
            FiskHeroesMod.LOGGER.warn("[FiskHeroes] Failed compiling .tx.json getter '{}': {}", keyExpr, e.getMessage());
            return null;
        } finally {
            Context.exit();
        }
    }

    private static Map<String, String> evaluateGetters(TxSpec spec, RenderEntityProxy proxy) {
        if (spec.getters.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, String> result = new LinkedHashMap<>();
        boolean needsRhino = spec.getters.values().stream().anyMatch(g -> g.compiled != null);

        Context cx = needsRhino ? RenderScriptEngine.enterContext() : null;
        try {
            Scriptable evalScope = null;
            if (cx != null) {
                if (sharedScope == null) {
                    sharedScope = cx.initStandardObjects();
                }
                evalScope = cx.newObject(sharedScope);
                evalScope.setPrototype(sharedScope);
                evalScope.setParentScope(null);
                ScriptableObject.putProperty(evalScope, "entity", Context.javaToJS(proxy, evalScope));
            }

            for (Map.Entry<String, TxGetter> entry : spec.getters.entrySet()) {
                TxGetter getter = entry.getValue();
                if (getter.discreteStrings != null && !getter.discreteStrings.isEmpty()) {
                    String strVal = evaluateStringGetter(getter, cx, evalScope, proxy);
                    result.put(entry.getKey(), strVal);
                    continue;
                }

                int rawVal = 0;
                if (getter.compiled != null && cx != null && evalScope != null) {
                    try {
                        Object jsOut = getter.compiled.exec(cx, evalScope);
                        if (jsOut instanceof Number n) {
                            rawVal = (int) Math.round(n.doubleValue());
                        } else if (jsOut instanceof Boolean b) {
                            rawVal = b ? 1 : 0;
                        }
                    } catch (Exception ignored) {
                        rawVal = 0;
                    }
                } else {
                    float f = (float) proxy.getInterpolatedData(getter.keyExpr);
                    // Whole-number variables (suit_open_timer) are used as they are; 0..1 timers pick from the list
                    boolean fraction = !(proxy.getData(getter.keyExpr) instanceof Integer);
                    if (fraction && getter.discreteInts != null && !getter.discreteInts.isEmpty() && f > 0.0f && f <= 1.0f) {
                        int idx = Math.min(getter.discreteInts.size() - 1,
                                Math.max(0, (int) Math.ceil(f * getter.discreteInts.size()) - 1));
                        rawVal = getter.discreteInts.get(idx);
                    } else {
                        rawVal = Math.round(f);
                    }
                }

                int finalVal = clampGetterValue(getter, rawVal);
                result.put(entry.getKey(), Integer.toString(finalVal));
            }
        } finally {
            if (cx != null) {
                Context.exit();
            }
        }
        return result;
    }

    private static String evaluateStringGetter(
            TxGetter getter,
            @Nullable Context cx,
            @Nullable Scriptable evalScope,
            RenderEntityProxy proxy
    ) {
        String candidate = getter.discreteStrings.get(0);
        if (getter.compiled != null && cx != null && evalScope != null) {
            try {
                Object jsOut = getter.compiled.exec(cx, evalScope);
                if (jsOut instanceof Boolean b) {
                    candidate = Boolean.toString(b);
                } else if (jsOut != null) {
                    candidate = Context.toString(jsOut);
                }
            } catch (Exception ignored) {
            }
        } else {
            Object raw = proxy.getData(getter.keyExpr);
            if (raw != null) {
                candidate = String.valueOf(raw);
            }
        }
        if (getter.discreteStrings.contains(candidate)) {
            return candidate;
        }
        return getter.discreteStrings.get(0);
    }

    private static int clampGetterValue(TxGetter getter, int val) {
        if (getter.discreteInts != null && !getter.discreteInts.isEmpty()) {
            int best = getter.discreteInts.get(0);
            int bestDist = Math.abs(val - best);
            for (int candidate : getter.discreteInts) {
                int dist = Math.abs(val - candidate);
                if (dist < bestDist) {
                    best = candidate;
                    bestDist = dist;
                }
            }
            return best;
        }
        int clamped = val;
        if (getter.min != Integer.MIN_VALUE) {
            clamped = Math.max(getter.min, clamped);
        }
        if (getter.max != Integer.MAX_VALUE) {
            clamped = Math.min(getter.max, clamped);
        }
        if (getter.step > 1 && getter.min != Integer.MIN_VALUE) {
            clamped = getter.min + ((clamped - getter.min) / getter.step) * getter.step;
        }
        return clamped;
    }

    private static String substitute(String template, Map<String, String> vars) {
        String out = template;
        for (Map.Entry<String, String> entry : vars.entrySet()) {
            out = out.replace("<" + entry.getKey() + ">", entry.getValue());
        }
        return out;
    }

    private static ResourceLocation toGeneratedTextureId(String raw) {
        ResourceLocation rl = raw.contains(":") ? new ResourceLocation(raw) : new ResourceLocation(FiskHeroesMod.MOD_ID, raw);
        String path = rl.getPath().toLowerCase(Locale.ROOT);
        if (!path.startsWith("textures/")) {
            path = "textures/" + path;
        }
        if (!path.endsWith(".png")) {
            path = path + ".png";
        }
        return new ResourceLocation(rl.getNamespace(), path);
    }

    @Nullable
    private static NativeImage loadNativeImage(ResourceManager rm, ResourceLocation loc) {
        Optional<Resource> res = rm.getResource(loc);
        if (res.isEmpty()) {
            return null;
        }
        try (InputStream in = res.get().open()) {
            return NativeImage.read(in);
        } catch (IOException e) {
            return null;
        }
    }

    private static NativeImage applyStitch(NativeImage src, StitcherSpec spec) {
        NativeImage out = new NativeImage(NativeImage.Format.RGBA, spec.width, spec.height, true);
        int srcW = src.getWidth();
        int srcH = src.getHeight();
        int[] coord = new int[2];
        int[] bounds = new int[2];

        for (StitchEntry entry : spec.entries) {
            bounds[0] = entry.w;
            bounds[1] = entry.h;
            for (int dy = 0; dy < entry.h; dy++) {
                for (int dx = 0; dx < entry.w; dx++) {
                    int sx = entry.fromX + dx;
                    int sy = entry.fromY + dy;
                    if (sx < 0 || sy < 0 || sx >= srcW || sy >= srcH) continue;

                    coord[0] = dx;
                    coord[1] = dy;
                    bounds[0] = entry.w;
                    bounds[1] = entry.h;
                    for (String t : entry.transforms) {
                        applyCoordTransform(t, coord, bounds);
                    }
                    int tx = entry.toX + coord[0];
                    int ty = entry.toY + coord[1];
                    if (tx >= 0 && ty >= 0 && tx < spec.width && ty < spec.height) {
                        int abgr = src.getPixelRGBA(sx, sy);
                        if (((abgr >>> 24) & 0xFF) > 0) {
                            out.setPixelRGBA(tx, ty, abgr);
                        }
                    }
                }
            }
        }
        return out;
    }

    private static void applyCoordTransform(String name, int[] coord, int[] bounds) {
        switch (name.toUpperCase(Locale.ROOT)) {
            case "MIRROR_X" -> coord[0] = bounds[0] - coord[0] - 1;
            case "MIRROR_Y" -> coord[1] = bounds[1] - coord[1] - 1;
            case "ROTATE_180" -> {
                coord[0] = bounds[0] - coord[0] - 1;
                coord[1] = bounds[1] - coord[1] - 1;
            }
            case "ROTATE_RIGHT" -> {
                int x = coord[0];
                coord[0] = bounds[1] - coord[1] - 1;
                coord[1] = x;
                int bw = bounds[0];
                bounds[0] = bounds[1];
                bounds[1] = bw;
            }
            case "ROTATE_LEFT" -> {
                int x = coord[0];
                coord[0] = coord[1];
                coord[1] = bounds[0] - x - 1;
                int bw = bounds[0];
                bounds[0] = bounds[1];
                bounds[1] = bw;
            }
            default -> {}
        }
    }

    private static void applyXor(NativeImage base, NativeImage mask) {
        int w = Math.min(base.getWidth(), mask.getWidth());
        int h = Math.min(base.getHeight(), mask.getHeight());
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int alpha = (mask.getPixelRGBA(x, y) >>> 24) & 0xFF;
                if (alpha > 0) {
                    base.setPixelRGBA(x, y, 0);
                }
            }
        }
    }

    private static void applyOr(NativeImage base, NativeImage overlay) {
        int w = Math.min(base.getWidth(), overlay.getWidth());
        int h = Math.min(base.getHeight(), overlay.getHeight());
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int abgr = overlay.getPixelRGBA(x, y);
                int alpha = (abgr >>> 24) & 0xFF;
                if (alpha > 0) {
                    base.setPixelRGBA(x, y, abgr);
                }
            }
        }
    }

    private static void applyHueShift(NativeImage img, float degrees) {
        float shift = degrees / 360.0f;
        float[] hsb = new float[3];
        int w = img.getWidth();
        int h = img.getHeight();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int abgr = img.getPixelRGBA(x, y);
                int a = (abgr >>> 24) & 0xFF;
                if (a == 0) continue;
                int b = (abgr >>> 16) & 0xFF;
                int g = (abgr >>> 8) & 0xFF;
                int r = abgr & 0xFF;
                Color.RGBtoHSB(r, g, b, hsb);
                int rgb = Color.HSBtoRGB(hsb[0] + shift, hsb[1], hsb[2]);
                int nr = (rgb >>> 16) & 0xFF;
                int ng = (rgb >>> 8) & 0xFF;
                int nb = rgb & 0xFF;
                int outAbgr = (a << 24) | (nb << 16) | (ng << 8) | nr;
                img.setPixelRGBA(x, y, outAbgr);
            }
        }
    }

    private static float parseFloatSafe(String raw, float fallback) {
        try {
            return Float.parseFloat(raw);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private record TxSpec(
            @Nullable String directTemplate,
            @Nullable String inTemplate,
            @Nullable String outTemplate,
            List<TxTransform> transforms,
            Map<String, TxGetter> getters
    ) {}

    private record TxTransform(String operation, String supplyTemplate) {}

    private record TxGetter(
            String keyExpr,
            @Nullable Script compiled,
            int min,
            int max,
            int step,
            @Nullable List<Integer> discreteInts,
            @Nullable List<String> discreteStrings
    ) {}

    private record StitcherSpec(int width, int height, List<StitchEntry> entries) {}

    private record StitchEntry(int w, int h, int fromX, int fromY, int toX, int toY, List<String> transforms) {}
}
