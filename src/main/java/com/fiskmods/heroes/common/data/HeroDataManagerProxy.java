package com.fiskmods.heroes.common.data;

import javax.annotation.Nullable;

public class HeroDataManagerProxy {

    // Writing into an item's tag (original JSDataManager)
    public void setString(ScriptNbt nbt, String key, String value) { if (nbt != null) nbt.writable().putString(key, value); }
    public void setBoolean(ScriptNbt nbt, String key, boolean value) { if (nbt != null) nbt.writable().putBoolean(key, value); }
    public void setByte(ScriptNbt nbt, String key, double value) { if (nbt != null) nbt.writable().putByte(key, (byte) value); }
    public void setShort(ScriptNbt nbt, String key, double value) { if (nbt != null) nbt.writable().putShort(key, (short) value); }
    public void setInteger(ScriptNbt nbt, String key, double value) { if (nbt != null) nbt.writable().putInt(key, (int) value); }
    public void setLong(ScriptNbt nbt, String key, double value) { if (nbt != null) nbt.writable().putLong(key, (long) value); }
    public void setFloat(ScriptNbt nbt, String key, double value) { if (nbt != null) nbt.writable().putFloat(key, (float) value); }
    public void setDouble(ScriptNbt nbt, String key, double value) { if (nbt != null) nbt.writable().putDouble(key, value); }
    public void removeTag(ScriptNbt nbt, String key) { if (nbt != null) nbt.writable().remove(key); }

    public ScriptNbt newCompoundTag() {
        return new ScriptNbt(new net.minecraft.nbt.CompoundTag());
    }

    public ScriptNbt.ScriptList newTagList() {
        return new ScriptNbt.ScriptList(new net.minecraft.nbt.ListTag());
    }

    public void setTagList(ScriptNbt nbt, String key, ScriptNbt.ScriptList list) {
        if (nbt != null && list != null) nbt.writable().put(key, list.raw().copy());
    }

    public void setCompoundTag(ScriptNbt nbt, String key, ScriptNbt value) {
        if (nbt != null && value != null) nbt.writable().put(key, value.writable().copy());
    }

    public void appendString(ScriptNbt.ScriptList list, String value) {
        if (list != null) list.raw().add(net.minecraft.nbt.StringTag.valueOf(value));
    }

    public ScriptVector newCoords(double x, double y, double z, double dimension) {
        return new ScriptVector(x, y, z);
    }

    public void setData(HeroEntityProxy entity, String key, Object value) {
        if (entity == null || key == null) return;
        // A scripted teleport: the destination goes where the port's teleport keeps it; the delay starts it
        if ("fiskheroes:teleport_dest".equals(key) && value instanceof ScriptVector to) {
            var data = entity.getBridge().getHeroData();
            data.set("fiskheroes:teleport_last_x", to.x() + 0.5, false);
            data.set("fiskheroes:teleport_last_y", to.y(), false);
            data.set("fiskheroes:teleport_last_z", to.z() + 0.5, false);
            return;
        }
        entity.getBridge().getHeroData().set(key, value, false);
    }

    public void setDataWithNotify(HeroEntityProxy entity, String key, Object value) {
        if (entity == null || key == null) return;
        entity.getBridge().getHeroData().set(key, value, true);
    }

    public void setInterpolatedData(HeroEntityProxy entity, String key, Object value) {
        setData(entity, key, value);
    }

    public void incrementData(HeroEntityProxy entity, String key, double ticks, @Nullable Object condition) {
        if (entity == null || key == null) return;
        boolean c = toBoolean(condition);
        entity.getBridge().getHeroData().incrementData(key, (float) ticks, (float) ticks, c, !c);
    }

    public void incrementData(HeroEntityProxy entity, String key, double arg3, @Nullable Object arg4, @Nullable Object arg5) {
        if (entity == null || key == null) return;
        if (arg4 instanceof Boolean b) {
            entity.getBridge().getHeroData().incrementData(key, (float) arg3, (float) arg3, b, toBoolean(arg5));
        } else {
            float down = arg4 instanceof Number n ? n.floatValue() : (float) arg3;
            boolean c = toBoolean(arg5);
            entity.getBridge().getHeroData().incrementData(key, (float) arg3, down, c, !c);
        }
    }

    public void incrementData(HeroEntityProxy entity, String key, double ticksUp, double ticksDown,
                              @Nullable Object condUp, @Nullable Object condDown) {
        if (entity == null || key == null) return;
        entity.getBridge().getHeroData().incrementData(key, (float) ticksUp, (float) ticksDown,
                toBoolean(condUp), toBoolean(condDown));
    }

    private static boolean toBoolean(@Nullable Object val) {
        if (val == null) return false;
        if (val instanceof Boolean b) return b;
        if (val instanceof Number n) {
            double d = n.doubleValue();
            return !Double.isNaN(d) && d != 0.0;
        }
        if (val instanceof String s) return !s.isEmpty();
        return true;
    }
}
