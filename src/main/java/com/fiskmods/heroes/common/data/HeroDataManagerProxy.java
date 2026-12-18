package com.fiskmods.heroes.common.data;

import javax.annotation.Nullable;

public class HeroDataManagerProxy {

    public void setData(HeroEntityProxy entity, String key, Object value) {
        if (entity == null || key == null) return;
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
