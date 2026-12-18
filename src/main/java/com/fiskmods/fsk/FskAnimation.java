package com.fiskmods.fsk;

import java.util.Collections;
import java.util.List;

/**
 * Compiled animation asset composed of one {@code .fsk} script or an ordered sequence from {@code .anim.json}.
 */
public final class FskAnimation {
    private final String id;
    private final List<FskScript> scripts;

    public FskAnimation(String id, List<FskScript> scripts) {
        this.id = id;
        this.scripts = Collections.unmodifiableList(scripts);
    }

    public String getId() {
        return id;
    }

    public List<FskScript> getScripts() {
        return scripts;
    }

    public void evaluate(FskEvalContext ctx) {
        for (FskScript script : scripts) {
            script.evaluate(ctx);
        }
    }
}
