package com.fiskmods.heroes.common.flight;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlightPhysicsTest {

    @Test
    void hoverWithoutInputStaysAtRestHeight() {
        // motionY far below -0.11 gets pushed up by 0.15; resting near zero bobs on sin(tick/10)*0.025
        assertEquals(-0.3 + 0.15f, FlightPhysics.hoverPreMove(-0.3, 0, 0, 0.1, 0.2, false, true, false, 1f, 1f, 0).motionY(), 1e-6);
        assertEquals(Math.sin(5 / 10.0f) * 0.025f, FlightPhysics.hoverPreMove(0.0, 0, 0, 0.1, 0.2, false, true, false, 1f, 1f, 5).motionY(), 1e-6);
        assertEquals(0.5 - 0.001f, FlightPhysics.hoverPreMove(0.5, 0, 0, 0.1, 0.2, false, true, false, 1f, 1f, 0).motionY(), 1e-6);
    }

    @Test
    void hoverForwardPitchedDownDives() {
        FlightPhysics.Hover h = FlightPhysics.hoverPreMove(0.0, 45f, 1f, 0.1, 0.2, false, true, false, 1f, 1f, 0);
        // pitch = sin(-45deg) = -0.7071; dy = (0.7071*-0.7071*1*0.1 + 0.08) * 0.95
        assertEquals((-0.05 + 0.08) * 0.95, h.motionY(), 1e-5);
        // forward reduced by 1 - pitch^2 = 0.5
        assertEquals(0.5f, h.forward(), 1e-5);
        assertEquals(0.1f, h.friction(), 1e-6);
    }

    @Test
    void hoverUsesBoostSpeedWhenSprintingWithoutBoostAbility() {
        assertEquals(0.25f, FlightPhysics.hoverPreMove(0, 0, 1f, 0.1, 0.25, true, false, false, 1f, 1f, 0).friction(), 1e-6);
        assertEquals(0.1f, FlightPhysics.hoverPreMove(0, 0, 1f, 0.1, 0.25, true, true, false, 1f, 1f, 0).friction(), 1e-6);
    }

    @Test
    void hoverPostMoveAppliesGravityAndDrag() {
        double[] m = {1.0, 0.5, -1.0};
        FlightPhysics.hoverPostMove(m, 1f);
        assertEquals(0.91, m[0], 1e-9);
        assertEquals(-0.91, m[2], 1e-9);
        assertEquals((0.5 - 0.08) * 0.98, m[1], 1e-9);
    }

    @Test
    void boostAcceleratesAlongLookAndPostMoveDecays() {
        double[] m = {0, 0, 0};
        double vel = FlightPhysics.boostPreMove(m, 0, 0, 1, 0f, 0.25, false, 1f, 0f, 0f, 0f);
        assertEquals(0.25, m[2], 1e-9);
        assertEquals(0.25, vel, 1e-9);
        FlightPhysics.boostPostMove(m, FlightPhysics.gravityAcceleration(1f));
        assertEquals(0.25 * 0.99, m[2], 1e-9);
    }

    @Test
    void boostTerminalSpeedConverges() {
        double[] m = {0, 0, 0};
        for (int i = 0; i < 400; i++) {
            FlightPhysics.boostPreMove(m, 0, 0, 1, 0f, 0.25, false, 1f, 0f, 0f, 0f);
            FlightPhysics.boostPostMove(m, 0.0);
        }
        // terminal: v = (v*0.96 + 0.25)*0.99  ->  v = 0.2475 / (1 - 0.9504)
        assertEquals(0.2475 / (1 - 0.9504), m[2], 1e-6);
    }

    @Test
    void boostRedirectsMomentumTowardLookDirection() {
        double[] m = {1.0, 0, 0};
        // looking along +z (yaw irrelevant to the math: only look vector counts), no thrust
        FlightPhysics.boostPreMove(m, 0, 0, 1, 0f, 0.0, false, 1f, 0f, 0f, 0f);
        assertEquals(0.96 * 0.9, m[0], 1e-9);
        assertTrue(m[2] > 0);
    }

    @Test
    void barrelRollStrafesAndDragsAtMidpoint() {
        double[] m = {0, 0, 1.0};
        FlightPhysics.boostPreMove(m, 0, 0, 1, 0f, 0.0, false, 1f, 0.5f, 0.15f, 0.06f);
        // sin(0.5*pi)=1 -> drag 0.06 applied on top of the 0.96 drag; strafe amt = 0.15 * vel
        double vz = 0.96 * (1 - 0.06);
        assertEquals(vz, m[2], 1e-6);
        assertTrue(Math.abs(m[0]) > 0.1);
    }

    @Test
    void rollDecayReachesZeroAfterDuration() {
        float t = 1.0f;
        int steps = 0;
        while (t != 0.0f && steps < 100) {
            t = FlightPhysics.rollDecay(t, 10);
            steps++;
        }
        assertTrue(steps >= 10 && steps <= 11, "steps=" + steps);
        assertEquals(0f, FlightPhysics.rollDecay(-0.05f, 10), 0f);
        assertEquals(-0.4f, FlightPhysics.rollDecay(-0.5f, 10), 1e-6);
        assertEquals(0f, FlightPhysics.rollDecay(0.7f, 0), 0f);
    }

    @Test
    void collisionDamageFormulas() {
        assertEquals(7.0f, FlightPhysics.wallDamage(1.0, 0.0), 1e-5f);
        assertTrue(FlightPhysics.wallDamage(0.3, 0.1) < 0);
        assertEquals(3.0f, FlightPhysics.entityDamage(1.0), 1e-5f);
        assertTrue(FlightPhysics.entityDamage(0.3) < 0);
    }

    @Test
    void diveAndFallRules() {
        assertEquals(1.0 + 0.0989f * 0.5f, FlightPhysics.diveFactor(0.5f), 1e-6);
        assertTrue(FlightPhysics.boostResetsFallDistance(-0.5, 0.25, 1f));
        assertFalse(FlightPhysics.boostResetsFallDistance(-1.5, 0.25, 1f));
    }

    @Test
    void configParsesMk85Style() {
        FlightConfig c = FlightConfig.fromJson(JsonParser.parseString("""
                {"speed":0.1,"boostSpeed":0.25,"canBoost":true,"barrelRoll":{"duration":10,"speed":0.15,"drag":0.06},
                 "diveSpeedRetention":0.5,"knockback":0.4,
                 "collision":{"blocks":{"stopFlying":false,"takeDamage":true},"entities":{"stopFlying":false,"dealDamage":true}}}
                """).getAsJsonObject());
        assertEquals(0.25f, c.boostSpeed());
        assertEquals(10, c.rollDuration());
        assertEquals(0.5f, c.diveSpeedRetention());
        assertEquals(0.4f, c.knockback());
        assertFalse(c.blocksStopFlying());
        assertTrue(c.blocksTakeDamage());
        assertFalse(c.entitiesStopFlying());
        assertTrue(c.entitiesDealDamage());
    }

    @Test
    void configDefaultsFollowOriginal() {
        FlightConfig c = FlightConfig.fromJson(JsonParser.parseString("{\"canRoll\":true}").getAsJsonObject());
        assertEquals(0.1f, c.speed());
        assertEquals(0.2f, c.boostSpeed());
        assertEquals(10, c.rollDuration());
        // absent "collision" == Collision.GLIDING (everything on)
        assertTrue(c.blocksStopFlying() && c.entitiesStopFlying() && c.blocksTakeDamage() && c.entitiesDealDamage());
        assertEquals(0.75f, c.knockback());
        assertEquals(0, FlightConfig.fromJson(new com.google.gson.JsonObject()).rollDuration());
    }
}
