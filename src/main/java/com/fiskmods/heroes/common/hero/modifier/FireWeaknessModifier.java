package com.fiskmods.heroes.common.hero.modifier;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.modifier.combat.CombatHelper;
import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;

/**
 * {@code fiskheroes:fire_weakness} — Martian weakness to fire proximity and fire damage.
 */
public class FireWeaknessModifier implements IHeroModifier {
    public static final String KEY_WEAK = "fiskheroes:fire_weakness";
    public static final String KEY_TIMER = "fiskheroes:fire_weakness_timer";

    private static final ResourceLocation ID = new ResourceLocation("fiskheroes", "fire_weakness");

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public void tick(@Nullable LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        if (data == null || entity == null || entity.level().isClientSide()) {
            return;
        }
        JsonObject cfg = entry != null ? entry.getConfig() : null;
        double radius = CombatHelper.getDouble(cfg, "radius", 2.5);
        int duration = Math.max(1, CombatHelper.getInt(cfg, "duration", 100));

        boolean exposed = entity.isOnFire();
        if (!exposed && entity.tickCount % 5 == 0) {
            exposed = hasNearbyFireSource(entity.level(), entity.blockPosition(), radius);
        }

        if (exposed) {
            boolean wasWeak = data.getBoolean(KEY_WEAK);
            data.set(KEY_WEAK, true, !wasWeak);
            data.set(KEY_TIMER, duration, false);
            entity.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 1, true, true));
            entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1, true, true));
            entity.addEffect(new MobEffectInstance(MobEffects.CONFUSION, Math.min(duration, 80), 0, true, false));
            if (!wasWeak) {
                CombatHelper.playConfiguredSound(entity, cfg, "INFLICT", 0.9f, 1.0f);
            }
        } else {
            int remaining = data.getInt(KEY_TIMER);
            if (remaining > 0) {
                remaining--;
                data.set(KEY_TIMER, remaining, false);
                if (remaining == 0) {
                    data.set(KEY_WEAK, false, true);
                }
            }
        }
    }

    @Override
    public float modifyIncomingDamage(
            @Nullable LivingEntity entity,
            Hero hero,
            ModifierEntry entry,
            IHeroData data,
            @Nullable DamageSource source,
            float amount
    ) {
        return amount; // the weakness acts on the tier reduction, see modifyDamageReduction
    }

    @Override
    public float modifyDamageReduction(LivingEntity entity, Hero hero, ModifierEntry entry, DamageSource source, float reduction) {
        return scaleFireReduction(reduction, source != null && source.is(DamageTypeTags.IS_FIRE));
    }

    /** Original {@code ModifierFireWeakness.damageReduction}: fire damage halves the protection. */
    public static float scaleFireReduction(float reduction, boolean isFireDamage) {
        return isFireDamage ? reduction / 2.0f : reduction;
    }

    public static float scaleFireDamage(float amount, boolean isFireDamage) {
        return isFireDamage ? amount * 2.0f : amount;
    }

    private static boolean hasNearbyFireSource(Level level, BlockPos center, double radius) {
        int r = Mth.ceil(radius);
        double rSq = radius * radius;
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (dx * dx + dy * dy + dz * dz > rSq) continue;
                    BlockPos pos = center.offset(dx, dy, dz);
                    BlockState state = level.getBlockState(pos);
                    if (state.is(Blocks.FIRE)
                            || state.is(Blocks.SOUL_FIRE)
                            || state.is(Blocks.LAVA)
                            || state.is(Blocks.MAGMA_BLOCK)
                            || ((state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE))
                            && state.hasProperty(CampfireBlock.LIT) && state.getValue(CampfireBlock.LIT))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
