package com.fiskmods.heroes.common.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import javax.annotation.Nullable;

/** Original {@code JSNBT}: the getters scripts use on an item's tag. A missing tag reads as empty. */
public class ScriptNbt {
    @Nullable private final CompoundTag tag;

    public ScriptNbt(@Nullable CompoundTag tag) {
        this.tag = tag;
    }

    protected CompoundTag tag() {
        return tag != null ? tag : new CompoundTag();
    }

    /** The tag itself, created if need be, for {@code manager} to write into. */
    CompoundTag writable() {
        return tag();
    }

    public boolean isEmpty() { return tag().isEmpty(); }
    public ScriptList getStringList(String key) { return getTagList(key); }
    public boolean hasKey(String key) { return tag().contains(key); }
    public byte getByte(String key) { return tag().getByte(key); }
    public short getShort(String key) { return tag().getShort(key); }
    public int getInteger(String key) { return tag().getInt(key); }
    public int getInt(String key) { return getInteger(key); }
    public long getLong(String key) { return tag().getLong(key); }
    public float getFloat(String key) { return tag().getFloat(key); }
    public double getDouble(String key) { return tag().getDouble(key); }
    public boolean getBoolean(String key) { return tag().getBoolean(key); }
    public String getString(String key) { return tag().getString(key); }
    public byte[] getByteArray(String key) { return tag().getByteArray(key); }
    public int[] getIntArray(String key) { return tag().getIntArray(key); }
    public ScriptNbt getCompoundTag(String key) { return new ScriptNbt(tag().getCompound(key)); }

    public ScriptList getTagList(String key) {
        Tag value = tag().get(key);
        return new ScriptList(value instanceof ListTag list ? list : new ListTag());
    }

    public static final class ScriptList {
        private final ListTag list;

        ScriptList(ListTag list) {
            this.list = list;
        }

        ListTag raw() { return list; }

        public int tagCount() { return list.size(); }
        public ScriptNbt getCompoundTag(int index) { return new ScriptNbt(list.getCompound(index)); }
        public String getString(int index) { return list.getString(index); }
        public double getDouble(int index) { return list.getDouble(index); }
        public float getFloat(int index) { return list.getFloat(index); }
        public int[] getIntArray(int index) { return list.getIntArray(index); }
    }
}
