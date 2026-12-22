package com.fiskmods.heroes;

import com.fiskmods.heroes.common.hero.modifier.movement.TimeField;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TimeFieldTest {
    @Test
    void theFasterOneRanksHigher() {
        int idle = TimeField.rank(false, false, 0, 4);
        int perception = TimeField.rank(true, false, 0, 0);
        int flash = TimeField.rank(false, true, 4, 4);
        int zoom = TimeField.rank(true, false, 0, 6);
        assertEquals(0, idle);
        assertTrue(perception > idle);
        assertTrue(flash > perception);
        assertTrue(zoom > flash);
    }
}
