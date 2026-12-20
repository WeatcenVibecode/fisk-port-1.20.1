package com.fiskmods.heroes.common.hero;

import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;

/**
 * Tier based damage reduction of the original mod (2.4.0 {@code Tier.getProtection}, {@code SHHelper.getDamageMult},
 * {@code ArmorAttribute.DAMAGE_REDUCTION}). Protection is a fraction 0..1 of incoming damage that is negated.
 */
public final class TierProtection {
    /** Original rule {@code DAMAGE_REDUCTION_BASELINE}: protection of tier 1 in percent. */
    public static final double BASELINE = 75.0;
    /** Original rule {@code DAMAGE_REDUCTION_FACTOR}. */
    public static final double FACTOR = 1.3;
    public static final int MAX_TIER = 10;

    private TierProtection() {}

    /** {@code round((100 - (100 - b) * d / d^tier) * 10) / 1000}, e.g. tier 5 gives 0.912. */
    public static double protection(int tier) {
        return protection(tier, BASELINE, FACTOR);
    }

    public static double protection(int tier, double baseline, double factor) {
        int t = Math.max(1, Math.min(MAX_TIER, tier));
        return Math.round((100.0 - (100.0 - baseline) * factor / Math.pow(factor, t)) * 10.0) / 1000.0;
    }

    /** Suit Augmentor level of {@code DAMAGE_REDUCTION}: {@code 1 - (1 - p) / (1 + 0.1 * level)}. */
    public static double augmented(double protection, int augmentLevel) {
        return 1.0 - (1.0 - protection) / (1.0 + augmentLevel * 0.1);
    }

    /**
     * Fraction of damage that is negated for this source: fire/lava damage only counts half, armor-piercing damage
     * (void, starvation, ..) is not reduced at all, except indirect magic.
     */
    public static float reductionFor(double protection, DamageSource source) {
        float f = (float) protection;
        if (!source.is(DamageTypes.INDIRECT_MAGIC)) {
            if (source.is(DamageTypes.IN_FIRE) || source.is(DamageTypes.ON_FIRE) || source.is(DamageTypes.LAVA)) {
                f *= 0.5f;
            } else if (source.is(DamageTypeTags.BYPASSES_ARMOR)) {
                return 0.0f;
            }
        }
        return Math.min(f, 1.0f);
    }
}
