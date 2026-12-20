package com.fiskmods.heroes;

import com.fiskmods.heroes.common.hero.TierProtection;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TierProtectionTest {
    /** Values of the original 2.4.0 table (percent), see {@code Tier.getProtection} with baseline 75 / factor 1.3. */
    private static final double[] TABLE = {75.0, 80.8, 85.2, 88.6, 91.2, 93.3, 94.8, 96.0, 96.9, 97.6};

    @Test
    void protectionMatchesOriginalTable() {
        for (int tier = 1; tier <= 10; tier++) {
            assertEquals(TABLE[tier - 1], TierProtection.protection(tier) * 100.0, 0.051, "tier " + tier);
        }
    }

    @Test
    void tiersClampAndGrowMonotonically() {
        assertEquals(TierProtection.protection(1), TierProtection.protection(-3), 0.0);
        assertEquals(TierProtection.protection(10), TierProtection.protection(99), 0.0);
        for (int t = 1; t < 10; t++) {
            assertTrue(TierProtection.protection(t + 1) > TierProtection.protection(t));
        }
    }

    @Test
    void augmentLevelsReduceRemainingDamage() {
        double p = TierProtection.protection(5);
        assertEquals(p, TierProtection.augmented(p, 0), 1e-9);
        assertEquals(1.0 - (1.0 - p) / 1.5, TierProtection.augmented(p, 5), 1e-9);
    }
}
