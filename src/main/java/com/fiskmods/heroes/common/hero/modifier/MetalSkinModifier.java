package com.fiskmods.heroes.common.hero.modifier;

import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.HeroEntityProxy;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.network.ModNetwork;
import com.fiskmods.heroes.common.network.SyncHeroDataPacket;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;

import javax.annotation.Nullable;

/**
 * {@code fiskheroes:metal_skin} — Tracks metal skin heating from fire/lava/HEAT_TRANSFER
 * attacks and water/air cooling via {@code fiskheroes:metal_heat}.
 */
public class MetalSkinModifier implements IHeroModifier {
    public static final int WATER_COOLING_TICKS = 30;
    public static final int AIR_COOLING_TICKS = 300;
    public static final int COOLDOWN_TICKS = 200;
    public static final int LAVA_HEATING_TICKS = 120;

    public static final String KEY_HEAT = "fiskheroes:metal_heat";
    public static final String KEY_COOLDOWN = "fiskheroes:metal_heat_cooldown";

    private static final String KEY_PREV_HEAT = "fiskheroes:metal_heat_prev";

    private static final ResourceLocation ID = new ResourceLocation("fiskheroes", "metal_skin");

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    /** Original {@code ModifierMetalSkin.onUpdateGlobal}: water quenches, lava heats, heat at rest wears off. */
    @Override
    public void tick(@Nullable LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        if (data == null) return;

        if (entity != null && entity.isInWater()) {
            float heat = data.getFloat(KEY_HEAT);
            if (heat > 0.0f) {
                float next = Math.max(0.0f, heat - (1.0f / WATER_COOLING_TICKS));
                data.set(KEY_HEAT, next, false);

                if (!entity.level().isClientSide()) {
                    if (entity.tickCount % 2 == 0) {
                        float pitch = 0.8f + 0.6f * (1.0f - next)
                                + (entity.getRandom().nextFloat() - entity.getRandom().nextFloat()) * 0.4f;
                        entity.level().playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                                SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 1.0f, pitch);
                    }
                    if (entity.level() instanceof ServerLevel sl) {
                        AABB bb = entity.getBoundingBox();
                        sl.sendParticles(ParticleTypes.LARGE_SMOKE,
                                entity.getX(), bb.minY + bb.getYsize() * 0.5, entity.getZ(),
                                3, bb.getXsize() * 0.35, bb.getYsize() * 0.35, bb.getZsize() * 0.35, 0.01);
                    }
                }
            }
        } else if (entity != null && entity.isInLava()) {
            applyHeat(data, 1.0f / LAVA_HEATING_TICKS);
        }

        int cooldown = data.getInt(KEY_COOLDOWN);
        if (data.getFloat(KEY_HEAT) >= 1.0f && cooldown <= 0) {
            cooldown = COOLDOWN_TICKS;
        }
        if (cooldown > 0) {
            data.set(KEY_COOLDOWN, --cooldown, false);
        }
        float heat = data.getFloat(KEY_HEAT);
        if (heat == data.getFloat(KEY_PREV_HEAT) && heat > 0.0f && cooldown <= 0) {
            heat = Math.max(0.0f, heat - (1.0f / AIR_COOLING_TICKS));
            data.set(KEY_HEAT, heat, false);
        }
        data.set(KEY_PREV_HEAT, heat, false);
    }

    public static void applyHeat(IHeroData data, float delta) {
        if (data == null || delta <= 0.0f) return;
        float current = data.getFloat(KEY_HEAT);
        if (current >= 1.0f) return;
        float next = Math.min(current + delta, 1.0f);
        data.set(KEY_HEAT, next, next >= 1.0f || delta >= 0.1f);
    }

    public static void applyHeatTransfer(@Nullable LivingEntity target, double heatTransfer) {
        if (target == null || heatTransfer <= 0.0) return;
        Hero hero = HeroHelper.getHero(target);
        if (hero == null) return;
        HeroDataProvider.get(target).ifPresent(data -> {
            HeroEntityProxy proxy = HeroHelper.createProxy(target, data);
            for (ModifierEntry entry : HeroHelper.getActiveModifiers(hero, proxy)) {
                if (ID.equals(entry.getBaseId())) {
                    applyHeat(data, (float) Math.min(1.0, 1.0 / heatTransfer));
                    if (data.isDirty() && !target.level().isClientSide()) {
                        ModNetwork.sendToTrackingAndSelf(target, new SyncHeroDataPacket(target.getId(), data.popDirtyTag()));
                    }
                    break;
                }
            }
        });
    }
}
