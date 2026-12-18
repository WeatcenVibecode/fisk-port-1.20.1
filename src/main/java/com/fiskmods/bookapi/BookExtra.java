package com.fiskmods.bookapi;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Extra visual element attached to a book page (image, item icon, recipe preview, etc.).
 */
public record BookExtra(
        String type,
        String value,
        @Nullable String align,
        List<Float> pos,
        float scale,
        @Nullable List<String> ingredients
) {
    public BookExtra {
        type = type == null ? "" : type;
        value = value == null ? "" : value;
        pos = pos == null ? List.of(0.0f, 0.0f) : List.copyOf(pos);
        scale = scale <= 0.0f ? 1.0f : scale;
        ingredients = ingredients == null ? List.of() : List.copyOf(ingredients);
    }

    public float offsetX() {
        return pos.size() >= 1 ? pos.get(0) : 0.0f;
    }

    public float offsetY() {
        return pos.size() >= 2 ? pos.get(1) : 0.0f;
    }
}
