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

    Map<String, Object> getAll();

    boolean isDirty();

    CompoundTag popDirtyTag();

    CompoundTag serializeNBT();

    void deserializeNBT(CompoundTag tag);

    void copyFrom(IHeroData other);
}
