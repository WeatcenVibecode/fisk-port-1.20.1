package com.fiskmods.heroes.client.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Parsed {@code models/shapes/*.json} geometric ring/polygon shape (used for Doctor Strange mandalas & Mysterio glyphs).
 */
public final class ShapeModelDefinition {

    public record ShapeEntry(int sides, float radius, float rotX, float rotY, float rotZ, float[] points) {
        public ShapeEntry(int sides, float radius, float rotX, float rotY, float rotZ) {
            this(sides, radius, rotX, rotY, rotZ, new float[0]);
        }
    }

    private final ResourceLocation id;
    private final String dataFormat;
    private final float maxAngle;
    private final List<ShapeEntry> shapes;

    public ShapeModelDefinition(ResourceLocation id, String dataFormat, float maxAngle, List<ShapeEntry> shapes) {
        this.id = id;
        this.dataFormat = dataFormat;
        this.maxAngle = maxAngle;
        this.shapes = Collections.unmodifiableList(shapes);
    }

    public ResourceLocation getId() { return id; }
    public String getDataFormat() { return dataFormat; }
    public float getMaxAngle() { return maxAngle; }
    public List<ShapeEntry> getShapes() { return shapes; }

    public static ShapeModelDefinition parse(ResourceLocation id, String json) {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        String dataFormat = root.has("dataFormat") ? root.get("dataFormat").getAsString() : "CIRCLES";
        float maxAngle = root.has("maxAngle") ? root.get("maxAngle").getAsFloat() : 360f;
        List<ShapeEntry> entries = new ArrayList<>();
        boolean isLines = "LINES".equalsIgnoreCase(dataFormat);
        if (root.has("shapes") && root.get("shapes").isJsonArray()) {
            for (JsonElement el : root.getAsJsonArray("shapes")) {
                if (el.isJsonArray()) {
                    JsonArray arr = el.getAsJsonArray();
                    if (isLines) {
                        float[] pts = new float[arr.size()];
                        for (int i = 0; i < arr.size(); i++) {
                            pts[i] = arr.get(i).getAsFloat();
                        }
                        entries.add(new ShapeEntry(0, 0f, 0f, 0f, 0f, pts));
                    } else if (arr.size() >= 2) {
                        entries.add(new ShapeEntry(arr.get(0).getAsInt(), arr.get(1).getAsFloat(), 0f, 0f, 0f));
                    }
                } else if (el.isJsonObject()) {
                    JsonObject obj = el.getAsJsonObject();
                    JsonArray data = obj.getAsJsonArray("data");
                    JsonArray rot = obj.getAsJsonArray("rotation");
                    float rx = rot != null && rot.size() > 0 ? rot.get(0).getAsFloat() : 0f;
                    float ry = rot != null && rot.size() > 1 ? rot.get(1).getAsFloat() : 0f;
                    float rz = rot != null && rot.size() > 2 ? rot.get(2).getAsFloat() : 0f;
                    if (isLines && data != null) {
                        float[] pts = new float[data.size()];
                        for (int i = 0; i < data.size(); i++) {
                            pts[i] = data.get(i).getAsFloat();
                        }
                        entries.add(new ShapeEntry(0, 0f, rx, ry, rz, pts));
                    } else {
                        int sides = data != null && data.size() > 0 ? data.get(0).getAsInt() : 4;
                        float radius = data != null && data.size() > 1 ? data.get(1).getAsFloat() : 1.0f;
                        entries.add(new ShapeEntry(sides, radius, rx, ry, rz));
                    }
                }
            }
        }
        return new ShapeModelDefinition(id, dataFormat, maxAngle, entries);
    }
}
