package com.fiskmods.heroes.client.particle;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The colours of one particle of a cloud (original {@code JsonCloud}, {@code ParticleColor} and {@code ParticleColors}):
 * each channel runs from a start to an end value, each a base plus its own random share.
 */
final class CloudColors {
    private static final String[] NAMES = {"red", "green", "blue"};
    private static final Pattern LINK = Pattern.compile("(red|green|blue) *([+\\-*/]) *(.+)");
    private final float[] start = new float[3];
    private final float[] end = new float[3];

    CloudColors(JsonObject cloud, RandomSource random) {
        float[] roll = {random.nextFloat(), random.nextFloat(), random.nextFloat()};
        JsonElement color = cloud.get("color");
        for (int channel = 0; channel < 3; channel++) {
            start[channel] = end[channel] = 1.0f;
        }
        if (color == null) {
            return;
        }
        if (!color.isJsonObject()) {
            float[] rgb = rgb(color);
            for (int channel = 0; channel < 3; channel++) {
                start[channel] = end[channel] = rgb[channel];
            }
            return;
        }
        JsonObject spec = color.getAsJsonObject();
        if (spec.has("start") && spec.has("end")) {
            float[] from = rgb(spec.get("start"));
            float[] to = rgb(spec.get("end"));
            System.arraycopy(from, 0, start, 0, 3);
            System.arraycopy(to, 0, end, 0, 3);
            return;
        }
        if (spec.has("base") && spec.has("rand")) {
            float[] base = rgb(spec.get("base"));
            float[] rand = rgb(spec.get("rand"));
            for (int channel = 0; channel < 3; channel++) {
                start[channel] = end[channel] = base[channel] + rand[channel] * roll[channel];
            }
            return;
        }
        for (var entry : spec.entrySet()) {
            // One entry may name several channels ("red,green"): they then share their random roll
            int shared = -1;
            for (String name : entry.getKey().split(",")) {
                int channel = java.util.Arrays.asList(NAMES).indexOf(name.trim());
                if (channel >= 0) {
                    shared = shared < 0 ? channel : shared;
                    channel(channel, entry.getValue(), roll[shared]);
                }
            }
        }
    }

    private void channel(int channel, JsonElement value, float roll) {
        if (value.isJsonObject()) {
            JsonObject spec = value.getAsJsonObject();
            if (spec.has("start") && spec.has("end")) {
                start[channel] = sample(spec.get("start"), roll);
                end[channel] = sample(spec.get("end"), roll);
            } else {
                start[channel] = end[channel] = sample(spec, roll);
            }
        } else if (value.getAsJsonPrimitive().isNumber()) {
            start[channel] = end[channel] = value.getAsFloat();
        } else {
            Matcher link = LINK.matcher(value.getAsString());
            if (link.matches()) {
                int other = java.util.Arrays.asList(NAMES).indexOf(link.group(1));
                float by = Float.parseFloat(link.group(3));
                start[channel] = apply(start[other], link.group(2), by);
                end[channel] = apply(end[other], link.group(2), by);
            }
        }
    }

    private static float apply(float value, String operation, float by) {
        return switch (operation) {
            case "+" -> value + by;
            case "-" -> value - by;
            case "*" -> value * by;
            default -> value / by;
        };
    }

    private static float sample(JsonElement value, float roll) {
        if (value.isJsonPrimitive()) {
            return value.getAsFloat();
        }
        JsonObject spec = value.getAsJsonObject();
        return (spec.has("base") ? spec.get("base").getAsFloat() : 0.0f)
                + (spec.has("rand") ? spec.get("rand").getAsFloat() : 0.0f) * roll;
    }

    /** A hex colour, a number or three fractions. */
    private static float[] rgb(JsonElement value) {
        if (value.isJsonArray() && value.getAsJsonArray().size() >= 3) {
            var array = value.getAsJsonArray();
            return new float[]{array.get(0).getAsFloat(), array.get(1).getAsFloat(), array.get(2).getAsFloat()};
        }
        int hex = 0xFFFFFF;
        if (value.isJsonPrimitive()) {
            hex = value.getAsJsonPrimitive().isNumber() ? value.getAsInt() : Integer.decode(value.getAsString());
        }
        return new float[]{(hex >> 16 & 255) / 255.0f, (hex >> 8 & 255) / 255.0f, (hex & 255) / 255.0f};
    }

    float get(int channel, float progress) {
        return Mth.clamp(Mth.lerp(progress, start[channel], end[channel]), 0.0f, 1.0f);
    }
}
