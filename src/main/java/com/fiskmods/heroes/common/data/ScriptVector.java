package com.fiskmods.heroes.common.data;

import net.minecraft.util.Mth;

/** Original {@code JSVector3} (and, with {@code z} unused, {@code JSVector2}). Also a block position for scripts. */
public final class ScriptVector {
    private final double x, y, z;

    public ScriptVector(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public double x() { return x; }
    public double y() { return y; }
    public double z() { return z; }
    public ScriptVector xy() { return new ScriptVector(x, y, 0); }
    public ScriptVector xz() { return new ScriptVector(x, z, 0); }
    public ScriptVector yx() { return new ScriptVector(y, x, 0); }
    public ScriptVector yz() { return new ScriptVector(y, z, 0); }
    public ScriptVector zx() { return new ScriptVector(z, x, 0); }
    public ScriptVector zy() { return new ScriptVector(z, y, 0); }

    public boolean equals(double x, double y, double z) { return this.x == x && this.y == y && this.z == z; }
    public boolean equals(ScriptVector v) { return v != null && equals(v.x, v.y, v.z); }

    public ScriptVector add(double x, double y, double z) { return new ScriptVector(this.x + x, this.y + y, this.z + z); }
    public ScriptVector add(ScriptVector v) { return add(v.x, v.y, v.z); }
    public ScriptVector subtract(double x, double y, double z) { return add(-x, -y, -z); }
    public ScriptVector subtract(ScriptVector v) { return add(-v.x, -v.y, -v.z); }
    public ScriptVector multiply(double x, double y, double z) { return new ScriptVector(this.x * x, this.y * y, this.z * z); }
    public ScriptVector multiply(double factor) { return multiply(factor, factor, factor); }
    public ScriptVector multiply(ScriptVector v) { return multiply(v.x, v.y, v.z); }
    public double dot(ScriptVector v) { return x * v.x + y * v.y + z * v.z; }
    public double length() { return Math.sqrt(x * x + y * y + z * z); }

    public ScriptVector normalized() {
        double length = length();
        return length < 1.0E-4 ? new ScriptVector(0, 0, 0) : multiply(1.0 / length);
    }

    public double squareDistanceTo(double x, double y, double z) {
        ScriptVector d = subtract(x, y, z);
        return d.dot(d);
    }
    public double squareDistanceTo(ScriptVector v) { return squareDistanceTo(v.x, v.y, v.z); }
    public double distanceTo(double x, double y, double z) { return Math.sqrt(squareDistanceTo(x, y, z)); }
    public double distanceTo(ScriptVector v) { return distanceTo(v.x, v.y, v.z); }

    public int blockX() { return Mth.floor(x); }
    public int blockY() { return Mth.floor(y); }
    public int blockZ() { return Mth.floor(z); }

    @Override
    public String toString() {
        return "[" + x + ", " + y + ", " + z + "]";
    }
}
