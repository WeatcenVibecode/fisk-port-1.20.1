package com.fiskmods.heroes.common.item.weapons;

import net.minecraft.nbt.CompoundTag;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Pure NBT state helper for primary weapons (Registry/Bootstrap-independent for unit testing and shared item logic).
 */
public final class WeaponStateHelper {
    private WeaponStateHelper() {}

    public static boolean getBoolean(@Nullable CompoundTag tag, String key) {
        return tag != null && tag.getBoolean(key);
    }

    public static void setBoolean(CompoundTag tag, String key, boolean value) {
        tag.putBoolean(key, value);
    }

    public static int getClampedInt(@Nullable CompoundTag tag, String key, int defaultValue, int min, int max) {
        if (tag == null || !tag.contains(key)) {
            return defaultValue;
        }
        return Math.max(min, Math.min(max, tag.getInt(key)));
    }

    public static void setClampedInt(CompoundTag tag, String key, int value, int min, int max) {
        tag.putInt(key, Math.max(min, Math.min(max, value)));
    }

    public static String getMode(@Nullable CompoundTag tag, List<String> modes) {
        if (tag != null && tag.contains(AbstractEnergyGunItem.TAG_MODE)) {
            String current = tag.getString(AbstractEnergyGunItem.TAG_MODE);
            if (modes.contains(current)) {
                return current;
            }
        }
        return modes.get(0);
    }

    public static String cycleMode(CompoundTag tag, List<String> modes) {
        String current = getMode(tag, modes);
        int nextIdx = (modes.indexOf(current) + 1) % modes.size();
        String next = modes.get(nextIdx);
        tag.putString(AbstractEnergyGunItem.TAG_MODE, next);
        return next;
    }
}
