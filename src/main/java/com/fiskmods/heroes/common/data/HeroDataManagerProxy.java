package com.fiskmods.heroes.common.data;

public class HeroDataManagerProxy {

    public void setData(HeroEntityProxy entity, String key, Object value) {
        if (entity == null || key == null) return;
        entity.getBridge().getHeroData().set(key, value, false);
    }

    public void setDataWithNotify(HeroEntityProxy entity, String key, Object value) {
        if (entity == null || key == null) return;
        entity.getBridge().getHeroData().set(key, value, true);
    }

    public void incrementData(HeroEntityProxy entity, String key, int ticks, boolean condition) {
        if (entity == null || key == null) return;
        entity.getBridge().getHeroData().incrementData(key, ticks, ticks, condition);
    }

    public void incrementData(HeroEntityProxy entity, String key, int ticksUp, int ticksDown, boolean condition) {
        if (entity == null || key == null) return;
        entity.getBridge().getHeroData().incrementData(key, ticksUp, ticksDown, condition);
    }
}
