package com.fiskmods.heroes.client.model;

import java.util.Collections;
import java.util.List;

/**
 * Single cube node inside a Tabula ({@code .tbl}) model hierarchy.
 */
public final class TabulaCube {
    private final String name;
    private final int[] dimensions;
    private final float[] position;
    private final float[] offset;
    private final float[] rotation;
    private final float[] scale;
    private final int[] txOffset;
    private final boolean txMirror;
    private final float mcScale;
    private final float opacity;
    private final boolean hidden;
    private final List<TabulaCube> children;

    public TabulaCube(
            String name,
            int[] dimensions,
            float[] position,
            float[] offset,
            float[] rotation,
            float[] scale,
            int[] txOffset,
            boolean txMirror,
            float mcScale,
            float opacity,
            boolean hidden,
            List<TabulaCube> children
    ) {
        this.name = name;
        this.dimensions = dimensions;
        this.position = position;
        this.offset = offset;
        this.rotation = rotation;
        this.scale = scale;
        this.txOffset = txOffset;
        this.txMirror = txMirror;
        this.mcScale = mcScale;
        this.opacity = opacity;
        this.hidden = hidden;
        this.children = Collections.unmodifiableList(children);
    }

    public String getName() { return name; }
    public int[] getDimensions() { return dimensions; }
    public float[] getPosition() { return position; }
    public float[] getOffset() { return offset; }
    public float[] getRotation() { return rotation; }
    public float[] getScale() { return scale; }
    public int[] getTxOffset() { return txOffset; }
    public boolean isTxMirror() { return txMirror; }
    public float getMcScale() { return mcScale; }
    public float getOpacity() { return opacity; }
    public boolean isHidden() { return hidden; }
    public List<TabulaCube> getChildren() { return children; }
}
