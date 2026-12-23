package com.fiskmods.heroes.common.data;

import com.fiskmods.heroes.FiskHeroesMod;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.common.util.LazyOptional;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

public class HeroDataProvider implements ICapabilitySerializable<CompoundTag> {
    public static final ResourceLocation CAPABILITY_ID = new ResourceLocation(FiskHeroesMod.MOD_ID, "hero_data");
    public static final Capability<IHeroData> HERO_DATA_CAP = CapabilityManager.get(new CapabilityToken<>() {});

    private final HeroDataImpl instance = new HeroDataImpl();
    private LazyOptional<IHeroData> optional = LazyOptional.of(() -> instance);

    @Nonnull
    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
        return HERO_DATA_CAP.orEmpty(cap, optional);
    }

    @Override
    public CompoundTag serializeNBT() {
        return instance.serializeNBT();
    }

    @Override
    public void deserializeNBT(CompoundTag nbt) {
        instance.deserializeNBT(nbt);
    }

    /**
     * Forge invalidates when the player leaves a level and revives the same player in the next one: the old handle is
     * dead by then, so a fresh one takes its place. Without it every ability stopped after a trip to the moon.
     */
    public void invalidate() {
        optional.invalidate();
        optional = LazyOptional.of(() -> instance);
    }

    public static LazyOptional<IHeroData> get(LivingEntity entity) {
        if (entity == null) {
            return LazyOptional.empty();
        }
        try {
            return entity.getCapability(HERO_DATA_CAP);
        } catch (Exception e) {
            return LazyOptional.empty();
        }
    }
}
