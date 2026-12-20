package com.fiskmods.heroes.client;

import com.fiskmods.heroes.client.particle.ParticleEmitterMath;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ParticleEmitterMathTest {
    @Test
    void rightHandOfSouthFacingEntityIsOnTheWestSide() {
        // yaw 0 = facing +Z (south); the entity's right hand is towards -X (west).
        Vec3 p = ParticleEmitterMath.worldPosition(Vec3.ZERO, 0.0f, "rightArm", new double[]{1, 10, 0}, false);
        assertEquals(-4.0 / 16.0, p.x, 1e-6); // pivot x -5 plus offset +1 (towards the body)
        assertEquals((24.0 - 12.0) / 16.0, p.y, 1e-6);
        assertEquals(0.0, p.z, 1e-6);
    }

    @Test
    void mirroringFlipsTheSideAndTheAnchorMapsToTheOtherArm() {
        assertEquals("leftArm", ParticleEmitterMath.mirrorAnchor("rightArm"));
        Vec3 left = ParticleEmitterMath.worldPosition(Vec3.ZERO, 0.0f, "leftArm", new double[]{1, 10, 0}, false);
        Vec3 mirrored = ParticleEmitterMath.worldPosition(Vec3.ZERO, 0.0f, "rightArm", new double[]{-1, 10, 0}, true);
        assertEquals(left.x, mirrored.x, 1e-6);
    }

    @Test
    void frontIsAlongFacingDirection() {
        // Model -Z is the front; a south-facing entity (yaw 0) has its front towards +Z.
        Vec3 p = ParticleEmitterMath.worldPosition(Vec3.ZERO, 0.0f, "body", new double[]{0, 0, -8}, false);
        assertEquals(-8.0 / 16.0 * -1.0, p.z, 1e-6);
    }

    @Test
    void tpFpSelectsByViewAndAmountsAreProbabilistic() {
        JsonElement el = JsonParser.parseString("{\"tp\": 6, \"fp\": 1}");
        assertEquals(6, ParticleEmitterMath.tpFp(el, false).getAsInt());
        assertEquals(1, ParticleEmitterMath.tpFp(el, true).getAsInt());
        assertEquals(2, ParticleEmitterMath.particleCount(2.0, 0.99));
        assertEquals(3, ParticleEmitterMath.particleCount(2.5, 0.1));
        assertEquals(2, ParticleEmitterMath.particleCount(2.5, 0.9));
        assertEquals(0, ParticleEmitterMath.particleCount(0.0, 0.0));
    }
}
