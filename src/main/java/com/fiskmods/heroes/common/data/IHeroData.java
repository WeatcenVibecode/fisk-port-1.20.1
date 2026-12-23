package com.fiskmods.heroes.common.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.common.capabilities.AutoRegisterCapability;

import javax.annotation.Nullable;
import java.util.Map;

@AutoRegisterCapability
public interface IHeroData {

    @Nullable
    Object getRaw(String key);

    /** Non-zero starting values of the original {@code Vars} table; every other variable starts at zero/false. */
    Map<String, Number> DEFAULTS = Map.of(
            "fiskheroes:utility_belt_type", -1,
            "fiskheroes:prev_utility_belt_type", -1,
            "fiskheroes:scale", 1.0f,
            "fiskheroes:web_rope_id", -1,
            "fiskheroes:ticks_since_swinging", 32767,
            "fiskheroes:ticks_since_gunshot", 32767,
            "fiskheroes:grab_id", -1);

    default Object getForScript(String key) {
        // Original interpolated variables expose "prev_" values; the port keeps one value per tick
        if (key.startsWith("fiskheroes:prev_") && !DEFAULTS.containsKey(key)) {
            return getForScript("fiskheroes:" + key.substring("fiskheroes:prev_".length()));
        }
        Object val = getRaw(key);
        if (val == null && "fiskheroes:tentacles".equals(key)) {
            return null; // scripts tell deployed tentacles apart by the variable being set
        }
        if (val != null) {
            return val;
        }
        if ("fiskheroes:shape_shifting_to".equals(key)) {
            return null; // a name or nothing: scripts split it
        }
        Object declared = com.fiskmods.heroes.pack.PackData.defaultOf(key);
        return declared != null ? declared : DEFAULTS.getOrDefault(key, 0);
    }

    boolean getBoolean(String key);

    int getInt(String key);

    float getFloat(String key);

    double getDouble(String key);

    void set(String key, @Nullable Object value, boolean notify);

    default void incrementData(String key, int ticks, boolean condition) {
        incrementData(key, ticks, ticks, condition);
    }

    void incrementData(String key, int ticksUp, int ticksDown, boolean condition);

    default void incrementData(String key, float ticksUp, float ticksDown, boolean condUp, boolean condDown) {
        if (condUp) {
            incrementData(key, Math.max(1, Math.round(ticksUp)), Math.max(1, Math.round(ticksDown)), true);
        } else if (condDown) {
            incrementData(key, Math.max(1, Math.round(ticksUp)), Math.max(1, Math.round(ticksDown)), false);
        }
    }

    Map<String, Object> getAll();

    boolean isDirty();

    CompoundTag popDirtyTag();

    CompoundTag serializeNBT();

    void deserializeNBT(CompoundTag tag);

    void copyFrom(IHeroData other);
}
