package com.fiskmods.heroes.client;

import com.fiskmods.heroes.client.render.TentacleGeometry;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TentacleGeometryTest {
    private static final Vec3 BASE = new Vec3(2, 4.5, 2);
    private static final Vec3 DIR = TentacleGeometry.scriptToModel(13, 10, -10);

    @Test
    void scriptVectorFlipsYAndZ() {
        assertEquals(new Vec3(13, -10, 10), DIR);
    }

    @Test
    void fullyDeployedChainHasAllSegmentsWithConstantSpacing() {
        List<Vec3> joints = TentacleGeometry.buildChain(BASE, DIR, 1.8, 16, 1.0, 10.0, 0);
        assertEquals(17, joints.size());
        assertEquals(BASE, joints.get(0));
        for (int i = 1; i < joints.size(); i++) {
            assertEquals(1.8, joints.get(i).distanceTo(joints.get(i - 1)), 0.2);
        }
    }

    @Test
    void chainLeavesTheBaseInTheRequestedDirection() {
        List<Vec3> joints = TentacleGeometry.buildChain(BASE, DIR, 1.8, 16, 1.0, 0.0, 0);
        Vec3 first = joints.get(1).subtract(joints.get(0)).normalize();
        assertTrue(first.dot(DIR.normalize()) > 0.8, "first segment should follow the direction vector");
    }

    @Test
    void deployGrowsTheChainAndZeroHidesIt() {
        int half = TentacleGeometry.buildChain(BASE, DIR, 1.8, 16, 0.5, 0.0, 1).size();
        int full = TentacleGeometry.buildChain(BASE, DIR, 1.8, 16, 1.0, 0.0, 1).size();
        assertTrue(half > 2 && half < full);
        assertTrue(TentacleGeometry.buildChain(BASE, DIR, 1.8, 16, 0.0, 0.0, 1).isEmpty());
        assertTrue(TentacleGeometry.buildChain(BASE, Vec3.ZERO, 1.8, 16, 1.0, 0.0, 1).isEmpty());
    }

    @Test
    void reachChainEndsExactlyOnTheTargetAndStretchesWhenFar() {
        Vec3 target = new Vec3(60, 10, -40);
        List<Vec3> joints = TentacleGeometry.buildReachChain(BASE, target, 1.8, 16);
        assertEquals(17, joints.size());
        assertEquals(0.0, joints.get(16).distanceTo(target), 1e-6);
        assertTrue(TentacleGeometry.spacing(joints, 0) > 1.8, "far targets stretch the segments");

        List<Vec3> near = TentacleGeometry.buildReachChain(BASE, BASE.add(0, 0, 9), 1.8, 16);
        assertEquals(6, near.size()); // ceil(9 / 1.8) = 5 segments
        assertEquals(1.8, TentacleGeometry.spacing(near, 0), 0.1);
    }

    @Test
    void worldToModelInvertsTheEmitterTransform() {
        Vec3 world = com.fiskmods.heroes.client.particle.ParticleEmitterMath.worldPosition(
                Vec3.ZERO, 37.0f, "body", new double[]{3, 5, -2}, false);
        Vec3 model = TentacleGeometry.worldToModel(world, 37.0f);
        assertEquals(3.0, model.x, 1e-6);
        assertEquals(5.0, model.y, 1e-6);
        assertEquals(-2.0, model.z, 1e-6);
    }
}
