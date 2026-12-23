package com.fiskmods.heroes.client.animation;

import com.fiskmods.fsk.FskEvalContext;

/**
 * JS-accessible animation parameter bag passed to {@code setData((entity, data) => ...)}.
 */
public final class AnimationData {
    private final FskEvalContext context;
    private boolean active;

    public AnimationData(FskEvalContext context) {
        this.context = context;
    }

    /** Whether any loaded value was non-zero; the original skips a custom animation otherwise. */
    boolean isActive() {
        return active;
    }

    /** Nashorn, the original's engine, took true for 1. */
    public void load(boolean value) {
        load(value ? 1.0 : 0.0);
    }

    public void load(int index, boolean value) {
        load(index, value ? 1.0 : 0.0);
    }

    public void load(double value) {
        active |= (float) value != 0.0F;
        context.set("data", value);
        context.set("data_0", value);
    }

    public void load(int index, double value) {
        active |= (float) value != 0.0F;
        context.set("data_" + index, value);
        if (index == 0) {
            context.set("data", value);
        }
    }

    public double get(int index) {
        return context.get("data_" + index);
    }

    public double get() {
        return context.get("data");
    }
}
