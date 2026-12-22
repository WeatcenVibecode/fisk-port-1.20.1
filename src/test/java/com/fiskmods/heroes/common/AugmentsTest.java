package com.fiskmods.heroes.common;

import com.fiskmods.heroes.common.augment.Augments;
import com.fiskmods.heroes.common.augment.Augments.Type;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AugmentsTest {
    @Test
    void levelsTakeFourBitsEach() {
        int upgrades = 2 | 5 << 4 | 1 << 20;
        assertEquals(2, Augments.level(upgrades, 0));
        assertEquals(5, Augments.level(upgrades, 1));
        assertEquals(0, Augments.level(upgrades, 2));
        assertEquals(1, Augments.level(upgrades, 5));
    }

    @Test
    void levelsRaiseAttributesAsTheOriginalDid() {
        assertEquals(1.0 - 0.25 / 1.2, Type.DAMAGE_REDUCTION.apply(0.75, 1, 2), 1.0e-9);
        assertEquals(2.2, Type.BASE_SPEED_LEVELS.apply(1.0, 0, 2), 1.0e-9);
        assertEquals(6.0, Type.PUNCH_DAMAGE.apply(4.0, 0, 2), 1.0e-9);
        assertEquals(0.9, Type.PUNCH_DAMAGE.apply(0.5, 1, 2), 1.0e-9);
        assertEquals(0.3, Type.SPRINT_SPEED.apply(0.1, 1, 2), 1.0e-9);
        // No rule for this operator: unchanged
        assertEquals(0.3, Type.BASE_SPEED.apply(0.3, 0, 4), 1.0e-9);
    }
}
