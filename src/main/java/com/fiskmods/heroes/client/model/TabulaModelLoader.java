package com.fiskmods.heroes.client.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import javax.annotation.Nullable;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Parses Tabula ({@code .tbl}) ZIP archives containing {@code model.json} and optional {@code texture.png}.
 */
public final class TabulaModelLoader {
    private TabulaModelLoader() {}

    public static TabulaModel load(InputStream stream) throws IOException {
        String modelJson = null;
        byte[] texturePng = null;

        try (ZipInputStream zis = new ZipInputStream(stream)) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if (entry.isDirectory()) {
                    continue;
                }
                String name = entry.getName();
                if ("model.json".equalsIgnoreCase(name)) {
                    modelJson = new String(readEntryBytes(zis), StandardCharsets.UTF_8);
                } else if ("texture.png".equalsIgnoreCase(name)) {
                    texturePng = readEntryBytes(zis);
                }
                zis.closeEntry();
            }
        }

        if (modelJson == null) {
            throw new IOException("Invalid .tbl archive: missing model.json");
        }
        return parseModelJson(modelJson, texturePng);
    }

    public static TabulaModel parseModelJson(String json, @Nullable byte[] embeddedTexturePng) {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        String modelName = getString(root, "modelName", getString(root, "name", "unnamed"));
        String authorName = getString(root, "authorName", getString(root, "author", ""));
        int projVersion = getInt(root, "projVersion", 2);
        int txW = root.has("texWidth") ? getInt(root, "texWidth", 64) : getInt(root, "textureWidth", 64);
        int txH = root.has("texHeight") ? getInt(root, "texHeight", 32) : getInt(root, "textureHeight", 32);
        float[] scale = root.has("scale") && root.get("scale").isJsonArray()
                ? readFloatArray(root.getAsJsonArray("scale"), 3, 1.0f)
                : new float[]{
                        getFloat(root, "scaleX", 1.0f),
                        getFloat(root, "scaleY", 1.0f),
                        getFloat(root, "scaleZ", 1.0f)
                };

        List<TabulaCube> cubes = new ArrayList<>();
        if (root.has("cubes") && root.get("cubes").isJsonArray()) {
            for (JsonElement el : root.getAsJsonArray("cubes")) {
                if (el.isJsonObject()) {
                    cubes.add(parseCube(el.getAsJsonObject()));
                }
            }
        }
        if (root.has("cubeGroups") && root.get("cubeGroups").isJsonArray()) {
            parseCubeGroups(root.getAsJsonArray("cubeGroups"), cubes);
        }
        if (root.has("parts") && root.get("parts").isJsonArray()) {
            for (JsonElement el : root.getAsJsonArray("parts")) {
                if (el.isJsonObject()) {
                    cubes.add(parseV5Part(el.getAsJsonObject()));
                }
            }
        }

        return new TabulaModel(modelName, authorName, projVersion, txW, txH, scale, cubes, embeddedTexturePng);
    }

    private static TabulaCube parseV5Part(JsonObject part) {
        String name = getString(part, "name", "part");
        float[] position = new float[]{
                getFloat(part, "rotPX", 0.0f),
                getFloat(part, "rotPY", 0.0f),
                getFloat(part, "rotPZ", 0.0f)
        };
        float[] rotation = new float[]{
                getFloat(part, "rotAX", 0.0f),
                getFloat(part, "rotAY", 0.0f),
                getFloat(part, "rotAZ", 0.0f)
        };
        boolean mirror = part.has("mirror") && part.get("mirror").getAsBoolean();
        boolean hidden = part.has("showModel") && !part.get("showModel").getAsBoolean();

        int[] dimensions = new int[]{0, 0, 0};
        float[] offset = new float[]{0f, 0f, 0f};
        int[] txOffset = new int[]{
                getInt(part, "texOffX", 0),
                getInt(part, "texOffY", 0)
        };
        float mcScale = 0.0f;

        List<TabulaCube> children = new ArrayList<>();
        if (part.has("boxes") && part.get("boxes").isJsonArray()) {
            JsonArray boxes = part.getAsJsonArray("boxes");
            for (int i = 0; i < boxes.size(); i++) {
                if (!boxes.get(i).isJsonObject()) continue;
                JsonObject box = boxes.get(i).getAsJsonObject();
                int[] bDim = new int[]{
                        Math.round(getFloat(box, "dimX", 0f)),
                        Math.round(getFloat(box, "dimY", 0f)),
                        Math.round(getFloat(box, "dimZ", 0f))
                };
                float[] bOff = new float[]{
                        getFloat(box, "posX", 0f),
                        getFloat(box, "posY", 0f),
                        getFloat(box, "posZ", 0f)
                };
                int[] bTx = new int[]{
                        getInt(box, "texOffX", txOffset[0]),
                        getInt(box, "texOffY", txOffset[1])
                };
                float bExpand = getFloat(box, "expandX", 0f);
                if (i == 0) {
                    dimensions = bDim;
                    offset = bOff;
                    txOffset = bTx;
                    mcScale = bExpand;
                } else {
                    String bName = getString(box, "name", name + "_box" + i);
                    children.add(new TabulaCube(
                            bName, bDim, new float[]{0f, 0f, 0f}, bOff,
                            new float[]{0f, 0f, 0f}, new float[]{1f, 1f, 1f},
                            bTx, mirror, bExpand, 100.0f, hidden, List.of()
                    ));
                }
            }
        }
        if (part.has("children") && part.get("children").isJsonArray()) {
            for (JsonElement el : part.getAsJsonArray("children")) {
                if (el.isJsonObject()) {
                    children.add(parseV5Part(el.getAsJsonObject()));
                }
            }
        }
        return new TabulaCube(
                name, dimensions, position, offset, rotation,
                new float[]{1f, 1f, 1f}, txOffset, mirror, mcScale, 100.0f, hidden, children
        );
    }

    private static float getFloat(JsonObject obj, String key, float fallback) {
        return obj.has(key) && obj.get(key).isJsonPrimitive() ? obj.get(key).getAsFloat() : fallback;
    }

    private static void parseCubeGroups(JsonArray groups, List<TabulaCube> out) {
        for (JsonElement el : groups) {
            if (!el.isJsonObject()) continue;
            JsonObject grp = el.getAsJsonObject();
            if (grp.has("cubes") && grp.get("cubes").isJsonArray()) {
                for (JsonElement c : grp.getAsJsonArray("cubes")) {
                    if (c.isJsonObject()) {
                        out.add(parseCube(c.getAsJsonObject()));
                    }
                }
            }
            if (grp.has("cubeGroups") && grp.get("cubeGroups").isJsonArray()) {
                parseCubeGroups(grp.getAsJsonArray("cubeGroups"), out);
            }
        }
    }

    private static TabulaCube parseCube(JsonObject obj) {
        String name = getString(obj, "name", "cube");
        int[] dimensions = readIntArray(obj.getAsJsonArray("dimensions"), 3, 0);
        float[] position = readFloatArray(obj.getAsJsonArray("position"), 3, 0.0f);
        float[] offset = readFloatArray(obj.getAsJsonArray("offset"), 3, 0.0f);
        float[] rotation = readFloatArray(obj.getAsJsonArray("rotation"), 3, 0.0f);
        float[] scale = readFloatArray(obj.getAsJsonArray("scale"), 3, 1.0f);
        int[] txOffset = readIntArray(obj.getAsJsonArray("txOffset"), 2, 0);
        boolean txMirror = obj.has("txMirror") && obj.get("txMirror").getAsBoolean();
        float mcScale = obj.has("mcScale") ? obj.get("mcScale").getAsFloat() : 0.0f;
        float opacity = obj.has("opacity") ? obj.get("opacity").getAsFloat() : 100.0f;
        boolean hidden = obj.has("hidden") && obj.get("hidden").getAsBoolean();

        List<TabulaCube> children = new ArrayList<>();
        if (obj.has("children") && obj.get("children").isJsonArray()) {
            for (JsonElement el : obj.getAsJsonArray("children")) {
                if (el.isJsonObject()) {
                    children.add(parseCube(el.getAsJsonObject()));
                }
            }
        }

        return new TabulaCube(name, dimensions, position, offset, rotation, scale, txOffset, txMirror, mcScale, opacity, hidden, children);
    }

    private static byte[] readEntryBytes(ZipInputStream zis) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = zis.read(buf)) > 0) {
            baos.write(buf, 0, n);
        }
        return baos.toByteArray();
    }

    private static String getString(JsonObject obj, String key, String fallback) {
        return obj.has(key) && !obj.get(key).isJsonNull() ? obj.get(key).getAsString() : fallback;
    }

    private static int getInt(JsonObject obj, String key, int fallback) {
        return obj.has(key) && obj.get(key).isJsonPrimitive() ? obj.get(key).getAsInt() : fallback;
    }

    private static int[] readIntArray(@Nullable JsonArray arr, int len, int def) {
        int[] res = new int[len];
        for (int i = 0; i < len; i++) {
            res[i] = (arr != null && i < arr.size()) ? arr.get(i).getAsInt() : def;
        }
        return res;
    }

    private static float[] readFloatArray(@Nullable JsonArray arr, int len, float def) {
        float[] res = new float[len];
        for (int i = 0; i < len; i++) {
            res[i] = (arr != null && i < arr.size()) ? arr.get(i).getAsFloat() : def;
        }
        return res;
    }
}
