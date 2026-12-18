package com.fiskmods.heroes.client.animation;

import com.fiskmods.fsk.FskEvalContext;

/**
 * JS-accessible animation parameter bag passed to {@code setData((entity, data) => ...)}.
 */
public final class AnimationData {
    private final FskEvalContext context;

    public AnimationData(FskEvalContext context) {
        this.context = context;
    }

    public void load(double value) {
        context.set("data", value);
        context.set("data_0", value);
    }

    public void load(int index, double value) {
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
