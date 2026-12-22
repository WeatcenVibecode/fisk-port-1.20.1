package com.fiskmods.heroes.client.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Parsed {@code models/shapes/*.json} geometric ring/polygon shape (used for Doctor Strange mandalas & Mysterio glyphs).
 */
public final class ShapeModelDefinition {

    /**
     * One entry of a shape file.
     *
     * @param sizeX line size handed to the beam renderer (original default 0.5)
     * @param spin  ring spin speed, or null for the original {@code sin(1 + index)}
     */
    public record ShapeEntry(int sides, float radius, float rotX, float rotY, float rotZ, float[] points,
                             float sizeX, float sizeY, @Nullable Float spin) {
    }

    private static final float DEFAULT_SIZE = 0.5f;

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
                JsonArray data = null;
                float[] rot = new float[3];
                float sizeX = DEFAULT_SIZE;
                float sizeY = DEFAULT_SIZE;
                Float spin = null;
                if (el.isJsonArray()) {
                    data = el.getAsJsonArray();
                } else if (el.isJsonObject()) {
                    JsonObject obj = el.getAsJsonObject();
                    data = obj.getAsJsonArray("data");
                    JsonArray r = obj.getAsJsonArray("rotation");
                    for (int i = 0; r != null && i < Math.min(r.size(), 3); i++) {
                        rot[i] = r.get(i).getAsFloat();
                    }
                    JsonArray size = obj.getAsJsonArray("size");
                    if (size != null && size.size() >= 2) {
                        sizeX = size.get(0).getAsFloat();
                        sizeY = size.get(1).getAsFloat();
                    }
                    if (obj.has("rotIndex")) {
                        spin = (float) Math.sin(1 + obj.get("rotIndex").getAsInt());
                    }
                    if (obj.has("spin")) {
                        spin = obj.get("spin").getAsFloat();
                    }
                }
                if (data == null) {
                    continue;
                }
                if (isLines) {
                    float[] pts = new float[data.size()];
                    for (int i = 0; i < data.size(); i++) {
                        pts[i] = data.get(i).getAsFloat();
                    }
                    entries.add(new ShapeEntry(0, 0f, rot[0], rot[1], rot[2], pts, sizeX, sizeY, spin));
                } else if (data.size() >= 2) {
                    entries.add(new ShapeEntry(data.get(0).getAsInt(), data.get(1).getAsFloat(), rot[0], rot[1], rot[2],
                            new float[0], sizeX, sizeY, spin));
                }
            }
        }
        return new ShapeModelDefinition(id, dataFormat, maxAngle, entries);
    }
}
