package com.fiskmods.heroes.flight;

import com.fiskmods.heroes.common.flight.GlidePhysics;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GlidePhysicsTest {
    @Test
    void levelGlideSinksSlowlyAndKeepsTheFallDistanceEmpty() {
        GlidePhysics.Config cfg = GlidePhysics.Config.fromJson(null);
        double[] m = {0, 0, 0};
        GlidePhysics.Step step = GlidePhysics.step(m, 0, 0, 1, 0.0f, false, cfg);
        assertTrue(step.resetFall());
        assertEquals(-0.018 * 0.98, m[1], 1e-6);
        assertEquals(0.0018 * 0.99, m[2], 1e-6);
    }

    @Test
    void readsTheWebWingSettings() {
        GlidePhysics.Config cfg = GlidePhysics.Config.fromJson(JsonParser.parseString(
                "{\"gliding\":{\"speed\":1.3,\"lift\":1.5,\"gravity\":1.25,\"stall\":1.0},\"canJumpActivate\":false}")
                .getAsJsonObject());
        assertEquals(1.3f, cfg.speed());
        assertEquals(1.25f, cfg.gravity());
        assertFalse(cfg.jumpActivate());
    }
}
