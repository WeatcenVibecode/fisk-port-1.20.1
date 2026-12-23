package com.fiskmods.fisktag.client.weapon;

import com.fiskmods.fisktag.FiskTagTeam;
import com.fiskmods.fisktag.FiskTagWeaponAnimation;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nullable;

/** The {@code entity} argument of weapon scripts; {@code null} inside for dropped items and frames. */
public final class WeaponEntity extends com.fiskmods.heroes.common.data.ScriptEntity {
    @Nullable private final LivingEntity entity;
    private final float partialTick;

    public WeaponEntity(@Nullable LivingEntity entity, float partialTick) {
        this.entity = entity;
        this.partialTick = partialTick;
    }

    @Override
    @Nullable
    public LivingEntity raw() {
        return entity;
    }

    @Override
    protected float partial() {
        return partialTick;
    }

    /** The script compares {@code team().name()} with {@code "fisktag_RED"} and {@code "fisktag_BLUE"}. */
    public static final class Team {
        private final FiskTagTeam team;

        private Team(FiskTagTeam team) {
            this.team = team;
        }

        public String name() {
            return "fisktag_" + team.name();
        }
    }

    public Team team() {
        return new Team(FiskTagWeaponAnimation.teamOf(entity));
    }

    public Object getData(String key) {
        if (WeaponClientState.isInterpolated(key)) {
            return getInterpolatedData(key);
        }
        IHeroData data = data();
        Object value = data == null ? null : data.getRaw(key);
        return value == null ? 0.0 : value;
    }

    public double getInterpolatedData(String key) {
        if (entity == null) {
            return 0.0;
        }
        if (WeaponClientState.isInterpolated(key)) {
            return WeaponClientState.interpolated(entity, key, partialTick);
        }
        IHeroData data = data();
        return data == null ? 0.0 : data.getFloat(key);
    }

    public double ticksExisted() {
        return entity == null ? 0 : entity.tickCount;
    }

    @Nullable
    private IHeroData data() {
        return entity == null ? null : HeroDataProvider.get(entity).orElse(null);
    }
}
