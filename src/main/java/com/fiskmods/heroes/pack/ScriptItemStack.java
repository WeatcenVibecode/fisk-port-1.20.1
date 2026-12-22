package com.fiskmods.heroes.pack;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/** An item as hero scripts see it (the parts of the original {@code JSItem} the base pack's tests use). */
public final class ScriptItemStack {
    private final ItemStack stack;

    public ScriptItemStack(ItemStack stack) {
        this.stack = stack;
    }

    public boolean isEmpty() {
        return stack.isEmpty();
    }

    public Nbt nbt() {
        return new Nbt(stack.getTag());
    }

    public static final class Nbt {
        private final CompoundTag tag;

        private Nbt(CompoundTag tag) {
            this.tag = tag == null ? new CompoundTag() : tag;
        }

        public boolean getBoolean(String key) {
            return tag.getBoolean(key);
        }

        public int getInteger(String key) {
            return tag.getInt(key);
        }

        public String getString(String key) {
            return tag.getString(key);
        }
    }
}
