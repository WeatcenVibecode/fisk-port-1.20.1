package com.fiskmods.heroes.common.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.common.capabilities.AutoRegisterCapability;

import javax.annotation.Nullable;
import java.util.Map;

@AutoRegisterCapability
public interface IHeroData {

    @Nullable
    Object getRaw(String key);

    default Object getForScript(String key) {
        // Original interpolated variables expose "prev_" values; the port keeps one value per tick
        if (key.startsWith("fiskheroes:prev_")) {
            return getForScript("fiskheroes:" + key.substring("fiskheroes:prev_".length()));
        }
        Object val = getRaw(key);
        return val != null ? val : 0;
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
