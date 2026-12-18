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
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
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
    public static final int COOLDOWN_TICKS = 40;

    public static final String KEY_HEAT = "fiskheroes:metal_heat";
    public static final String KEY_COOLDOWN = "fiskheroes:metal_heat_cooldown";

    private static final ResourceLocation ID = new ResourceLocation("fiskheroes", "metal_skin");

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public void tick(@Nullable LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        if (data == null) return;

        float heat = data.getFloat(KEY_HEAT);
        int cooldown = data.getInt(KEY_COOLDOWN);

        if (entity != null && entity.isInWater()) {
            if (heat > 0.0f) {
                float next = Math.max(0.0f, heat - (1.0f / WATER_COOLING_TICKS));
                data.set(KEY_HEAT, next, false);
                data.set(KEY_COOLDOWN, 0, false);

                if (!entity.level().isClientSide()) {
                    if (entity.tickCount % 2 == 0) {
                        float pitch = 0.8f + 0.6f * (1.0f - next)
                                + (entity.getRandom().nextFloat() - entity.getRandom().nextFloat()) * 0.4f;
                        entity.level().playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                                SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.7f, pitch);
                    }
                    if (entity.level() instanceof ServerLevel sl) {
                        AABB bb = entity.getBoundingBox();
                        sl.sendParticles(ParticleTypes.LARGE_SMOKE,
                                entity.getX(), bb.minY + bb.getYsize() * 0.5, entity.getZ(),
                                3, bb.getXsize() * 0.35, bb.getYsize() * 0.35, bb.getZsize() * 0.35, 0.01);
                    }
                }
            }
            return;
        }

        if (entity != null && (entity.isInLava() || entity.isOnFire())) {
            applyHeat(data, entity.isInLava() ? 0.03f : 0.01f);
            return;
        }

        if (cooldown > 0) {
            data.set(KEY_COOLDOWN, cooldown - 1, false);
        } else if (heat > 0.0f) {
            float next = Math.max(0.0f, heat - (1.0f / AIR_COOLING_TICKS));
            data.set(KEY_HEAT, next, false);
        }

        float clamped = Mth.clamp(data.getFloat(KEY_HEAT), 0.0f, 1.0f);
        if (Math.abs(clamped - data.getFloat(KEY_HEAT)) > 1e-6f) {
            data.set(KEY_HEAT, clamped, false);
        }
    }

    @Override
    public float modifyIncomingDamage(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data, DamageSource source, float amount) {
        if (data != null && source != null && source.is(DamageTypeTags.IS_FIRE)) {
            applyHeat(data, 0.15f);
        }
        return amount;
    }

    public static void applyHeat(IHeroData data, float delta) {
        if (data == null || delta <= 0.0f) return;
        float current = data.getFloat(KEY_HEAT);
        float next = Mth.clamp(current + delta, 0.0f, 1.0f);
        data.set(KEY_HEAT, next, next >= 1.0f || Math.abs(next - current) >= 0.1f);
        data.set(KEY_COOLDOWN, COOLDOWN_TICKS, false);
    }

    public static void applyHeatTransfer(@Nullable LivingEntity target, double heatTransfer) {
        if (target == null || heatTransfer <= 0.0) return;
        Hero hero = HeroHelper.getHero(target);
        if (hero == null) return;
        HeroDataProvider.get(target).ifPresent(data -> {
            HeroEntityProxy proxy = HeroHelper.createProxy(target, data);
            for (ModifierEntry entry : HeroHelper.getActiveModifiers(hero, proxy)) {
                if (ID.equals(entry.getBaseId())) {
                    applyHeat(data, (float) Math.min(1.0, heatTransfer / 200.0));
                    if (data.isDirty() && !target.level().isClientSide()) {
                        ModNetwork.sendToTrackingAndSelf(target, new SyncHeroDataPacket(target.getId(), data.popDirtyTag()));
                    }
                    break;
                }
            }
        });
    }
}
