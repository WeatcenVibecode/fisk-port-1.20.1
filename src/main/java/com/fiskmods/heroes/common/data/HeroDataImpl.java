package com.fiskmods.heroes.common.data;

import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public class HeroDataImpl implements IHeroData {
    private final Map<String, Object> values = new HashMap<>();
    private final Set<String> dirtyKeys = new HashSet<>();

    @Override
    @Nullable
    public Object getRaw(String key) {
        return values.get(key);
    }

    private Object value(String key) {
        Object v = values.get(key);
        return v != null ? v : DEFAULTS.get(key);
    }

    @Override
    public boolean getBoolean(String key) {
        Object v = value(key);
        if (v instanceof Boolean b) return b;
        if (v instanceof Number n) return n.doubleValue() != 0.0;
        return false;
    }

    @Override
    public int getInt(String key) {
        Object v = value(key);
        if (v instanceof Number n) return n.intValue();
        if (v instanceof Boolean b) return b ? 1 : 0;
        return 0;
    }

    @Override
    public float getFloat(String key) {
        Object v = value(key);
        if (v instanceof Number n) return n.floatValue();
        if (v instanceof Boolean b) return b ? 1.0f : 0.0f;
        return 0.0f;
    }

    @Override
    public double getDouble(String key) {
        Object v = value(key);
        if (v instanceof Number n) return n.doubleValue();
        if (v instanceof Boolean b) return b ? 1.0 : 0.0;
        return 0.0;
    }

    @Override
    public void set(String key, @Nullable Object value, boolean notify) {
        if (key == null) return;
        Object normalized = normalize(value);
        Object prev = values.get(key);
        if (!Objects.equals(prev, normalized)) {
            if (normalized == null) {
                values.remove(key);
            } else {
                values.put(key, normalized);
            }
            dirtyKeys.add(key);
        } else if (notify) {
            dirtyKeys.add(key);
        }
    }

    @Override
    public void incrementData(String key, int ticksUp, int ticksDown, boolean condition) {
        incrementData(key, (float) ticksUp, (float) ticksDown, condition, !condition);
    }

    @Override
    public void incrementData(String key, float ticksUp, float ticksDown, boolean condUp, boolean condDown) {
        float current = getFloat(key);
        float next = current;
        if (condUp) {
            float step = ticksUp <= 0.0f ? 1.0f : (1.0f / ticksUp);
            next = Math.min(1.0f, current + step);
        } else if (condDown) {
            float step = ticksDown <= 0.0f ? 1.0f : (1.0f / ticksDown);
            next = Math.max(0.0f, current - step);
        }
        if (Math.abs(next - current) > 1e-6f || !values.containsKey(key)) {
            set(key, next, false);
        }
    }

    @Override
    public Map<String, Object> getAll() {
        return Collections.unmodifiableMap(values);
    }

    @Override
    public boolean isDirty() {
        return !dirtyKeys.isEmpty();
    }

    @Override
    public CompoundTag popDirtyTag() {
        CompoundTag tag = new CompoundTag();
        for (String key : dirtyKeys) {
            writeEntry(tag, key, values.get(key));
        }
        dirtyKeys.clear();
        return tag;
    }

    @Override
    public CompoundTag serializeNBT() {
        CompoundTag tag = new CompoundTag();
        for (Map.Entry<String, Object> entry : values.entrySet()) {
            writeEntry(tag, entry.getKey(), entry.getValue());
        }
        return tag;
    }

    @Override
    public void deserializeNBT(CompoundTag tag) {
        if (tag == null) return;
        for (String key : tag.getAllKeys()) {
            Tag raw = tag.get(key);
            if (raw == null) continue;
            if (raw instanceof ByteTag bt) {
                // Store 0/1 byte tags as Boolean (NBT booleans serialize as ByteTag)
                values.put(key, bt.getAsByte() != 0);
            } else if (raw instanceof IntTag it) {
                values.put(key, it.getAsInt());
            } else if (raw instanceof FloatTag ft) {
                values.put(key, ft.getAsFloat());
            } else if (raw instanceof DoubleTag dt) {
                values.put(key, dt.getAsDouble());
            } else if (raw instanceof NumericTag nt) {
                values.put(key, nt.getAsDouble());
            } else if (raw instanceof StringTag st) {
                String s = st.getAsString();
                if ("__NULL__".equals(s)) {
                    values.remove(key);
                } else {
                    values.put(key, s);
                }
            }
        }
    }

    @Override
    public void copyFrom(IHeroData other) {
        values.clear();
        values.putAll(other.getAll());
        dirtyKeys.addAll(values.keySet());
    }

    @Nullable
    private static Object normalize(@Nullable Object value) {
        if (value == null) return null;
        if (value instanceof Boolean || value instanceof Integer || value instanceof Float || value instanceof String) {
            return value;
        }
        if (value instanceof Double d) {
            // Keep integer-valued JS numbers exact if small, otherwise float/double
            if (d == Math.rint(d) && d >= Integer.MIN_VALUE && d <= Integer.MAX_VALUE) {
                return d.intValue();
            }
            return d.floatValue();
        }
        if (value instanceof Number n) {
            return n.floatValue();
        }
        return String.valueOf(value);
    }

    private static void writeEntry(CompoundTag tag, String key, @Nullable Object value) {
        if (value == null) {
            tag.putString(key, "__NULL__");
        } else if (value instanceof Boolean b) {
            tag.putBoolean(key, b);
        } else if (value instanceof Integer i) {
            tag.putInt(key, i);
        } else if (value instanceof Float f) {
            tag.putFloat(key, f);
        } else if (value instanceof Double d) {
            tag.putDouble(key, d);
        } else {
            tag.putString(key, String.valueOf(value));
        }
    }
}
