package com.fiskmods.heroes.client.model;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.Function;
import org.mozilla.javascript.Scriptable;
import org.mozilla.javascript.ScriptableObject;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Dynamic Rhino-evaluated cape/cloth mesh definition loaded from {@code models/mesh/*.mesh.json}
 * and {@code models/mesh/*.js}.
 */
public final class MeshDefinition {

    public static final class MeshVertex {
        public double vertX;
        public double vertY;
        public double vertZ;

        public MeshVertex(double x, double y, double z) {
            this.vertX = x;
            this.vertY = y;
            this.vertZ = z;
        }
    }

    public static final class ResolutionRequest {
        public int width = 1;
        public int length = 1;

        public void requestResolution(double w, double l) {
            this.width = Math.max(1, (int) Math.round(w));
            this.length = Math.max(1, (int) Math.round(l));
        }
    }

    public record EvaluatedGrid(int cols, int rows, MeshVertex[][] vertices) {}

    private final ResourceLocation id;
    private final List<ResourceLocation> layerScriptIds;
    private final List<CompiledLayer> compiledLayers = new ArrayList<>();

    private record CompiledLayer(Scriptable scope, @Nullable Function loadData, @Nullable Function evaluate) {}

    public MeshDefinition(ResourceLocation id, List<ResourceLocation> layerScriptIds) {
        this.id = id;
        this.layerScriptIds = Collections.unmodifiableList(layerScriptIds);
    }

    public ResourceLocation getId() { return id; }
    public List<ResourceLocation> getLayerScriptIds() { return layerScriptIds; }

    public static MeshDefinition parse(ResourceLocation id, String json, Map<ResourceLocation, String> meshScripts) {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        List<ResourceLocation> layers = new ArrayList<>();
        if (root.has("layers") && root.get("layers").isJsonArray()) {
            for (JsonElement el : root.getAsJsonArray("layers")) {
                String raw = el.getAsString();
                layers.add(raw.contains(":") ? new ResourceLocation(raw) : new ResourceLocation("fiskheroes", raw));
            }
        }
        MeshDefinition def = new MeshDefinition(id, layers);
        def.compileLayers(meshScripts);
        return def;
    }

    private void compileLayers(Map<ResourceLocation, String> meshScripts) {
        Context cx = Context.enter();
        cx.setLanguageVersion(Context.VERSION_ES6);
        cx.setOptimizationLevel(-1);
        cx.getWrapFactory().setJavaPrimitiveWrap(false);
        try {
            for (ResourceLocation scriptId : layerScriptIds) {
                String src = meshScripts.get(scriptId);
                if (src == null) {
                    throw new IllegalStateException("Missing mesh JS layer " + scriptId + " referenced by " + id);
                }
                ScriptableObject scope = cx.initSafeStandardObjects();
                cx.evaluateString(scope, src, scriptId + ".js", 1, null);
                Object ld = scope.get("loadData", scope);
                Object ev = scope.get("evaluate", scope);
                compiledLayers.add(new CompiledLayer(
                        scope,
                        ld instanceof Function f1 ? f1 : null,
                        ev instanceof Function f2 ? f2 : null
                ));
            }
        } finally {
            Context.exit();
        }
    }

    public EvaluatedGrid evaluate(Object entityProxy, Map<String, Object> dataMap, int baseWidth, int baseLength) {
        Context cx = Context.enter();
        cx.setLanguageVersion(Context.VERSION_ES6);
        cx.setOptimizationLevel(-1);
        cx.getWrapFactory().setJavaPrimitiveWrap(false);
        try {
            ResolutionRequest res = new ResolutionRequest();
            res.requestResolution(baseWidth, baseLength);

            for (CompiledLayer layer : compiledLayers) {
                if (layer.loadData() != null) {
                    Scriptable jsData = cx.newObject(layer.scope());
                    for (Map.Entry<String, Object> e : dataMap.entrySet()) {
                        jsData.put(e.getKey(), jsData, Context.javaToJS(e.getValue(), layer.scope()));
                    }
                    layer.loadData().call(cx, layer.scope(), layer.scope(), new Object[]{
                            Context.javaToJS(entityProxy, layer.scope()),
                            jsData,
                            baseWidth,
                            baseLength,
                            Context.javaToJS(res, layer.scope())
                    });
                }
            }

            int cols = Math.min(32, Math.max(1, res.width));
            int rows = Math.min(32, Math.max(1, res.length));
            double halfWidthMeters = baseWidth / 32.0;
            double lengthMeters = baseLength / 16.0;
            MeshVertex[][] grid = new MeshVertex[rows + 1][cols + 1];

            for (int r = 0; r <= rows; r++) {
                double y = (double) r / rows;
                for (int c = 0; c <= cols; c++) {
                    double x = ((double) c / cols) * 2.0 - 1.0; // [-1, 1] across cape width
                    MeshVertex v = new MeshVertex(x * halfWidthMeters, y * lengthMeters, 0.0);
                    Object jsVert = null;
                    for (CompiledLayer layer : compiledLayers) {
                        if (layer.evaluate() != null) {
                            if (jsVert == null) {
                                jsVert = Context.javaToJS(v, layer.scope());
                            }
                            layer.evaluate().call(cx, layer.scope(), layer.scope(), new Object[]{
                                    jsVert, x, y, halfWidthMeters, lengthMeters
                            });
                        }
                    }
                    grid[r][c] = v;
                }
            }
            return new EvaluatedGrid(cols, rows, grid);
        } finally {
            Context.exit();
        }
    }
}
