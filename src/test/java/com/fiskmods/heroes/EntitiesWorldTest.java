package com.fiskmods.heroes;

import com.fiskmods.heroes.common.entity.EntityKinematics;
import com.fiskmods.heroes.common.projectile.ProjectilePhysics;
import com.fiskmods.heroes.common.projectile.TrickArrowType;
import com.fiskmods.heroes.common.world.WorldGenConstants;
import com.fiskmods.heroes.common.world.WorldGenValidator;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class EntitiesWorldTest {

    @Test
    void worldgenAndBiomeModifierJsonsValidateWithAllCanonicalOreIds() {
        WorldGenValidator.ValidationReport report = WorldGenValidator.validateClasspathWorldGen();
        assertTrue(report.isValid(), () -> "Worldgen validation errors:\n" + String.join("\n", report.errors()));
        assertEquals(6, report.configuredCount());
        assertEquals(6, report.placedCount());
        assertEquals(6, report.biomeModifierCount());
        assertEquals(WorldGenConstants.CANONICAL_BLOCK_IDS, report.discoveredBlockIds());

        // Also validate the End biome modifier for nexus_soil
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(
                "data/fiskheroes/forge/biome_modifier/add_nexus_soil_end.json")) {
            assertNotNull(in, "add_nexus_soil_end.json must exist on classpath");
            JsonObject obj = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            assertEquals("forge:add_features", obj.get("type").getAsString());
            assertEquals("#minecraft:is_end", obj.get("biomes").getAsString());
            assertEquals("fiskheroes:nexus_soil", obj.get("features").getAsString());
            assertEquals("underground_ores", obj.get("step").getAsString());
        } catch (Exception e) {
            fail("Failed reading add_nexus_soil_end.json", e);
        }

        assertEquals(11, WorldGenConstants.CANONICAL_BLOCK_IDS.size());
        assertEquals(6, WorldGenConstants.ORE_SPECS.size());
        assertEquals("fiskheroes:tutridium_ore", WorldGenConstants.FEATURE_TUTRIDIUM_ORE.toString());
        assertEquals("fiskheroes:vibranium_ore", WorldGenConstants.FEATURE_VIBRANIUM_ORE.toString());
        assertEquals("fiskheroes:eternium_ore", WorldGenConstants.FEATURE_ETERNIUM_ORE.toString());
        assertEquals("fiskheroes:dwarf_star_ore", WorldGenConstants.FEATURE_DWARF_STAR_ORE.toString());
        assertEquals("fiskheroes:olivine_ore", WorldGenConstants.FEATURE_OLIVINE_ORE.toString());
        assertEquals("fiskheroes:nexus_soil", WorldGenConstants.FEATURE_NEXUS_SOIL.toString());
    }

    @Test
    void entityModuleAndRenderersExposeAllExpectedContracts() throws Exception {
        ClassLoader cl = getClass().getClassLoader();
        Class<?> moduleClass = Class.forName("com.fiskmods.heroes.common.entity.EntitiesWorldModule", false, cl);

        assertNotNull(moduleClass.getMethod("register", IEventBus.class));
        assertNotNull(moduleClass.getMethod("registerAttributes", EntityAttributeCreationEvent.class));
        assertNotNull(moduleClass.getMethod("registerRenderers", EntityRenderersEvent.RegisterRenderers.class));

        Set<String> expectedFields = Set.of(
                "ENTITY_TYPES",
                "TRICK_ARROW",
                "ENERGY_PROJECTILE",
                "GRAPPLE_HOOK",
                "THROWN_SHIELD",
                "TENTACLE",
                "SHADOW_DOME",
                "SENTRY"
        );
        for (String fieldName : expectedFields) {
            Field f = moduleClass.getField(fieldName);
            assertNotNull(f);
        }

        List<String> entityAndRendererClasses = List.of(
                "com.fiskmods.heroes.common.projectile.TrickArrowEntity",
                "com.fiskmods.heroes.common.projectile.EnergyProjectileEntity",
                "com.fiskmods.heroes.common.projectile.EnergyProjectileEntity$Kind",
                "com.fiskmods.heroes.common.projectile.GrapplingHookEntity",
                "com.fiskmods.heroes.common.projectile.GrapplingHookEntity$GrappleState",
                "com.fiskmods.heroes.common.projectile.ThrownShieldEntity",
                "com.fiskmods.heroes.common.entity.TentacleEntity",
                "com.fiskmods.heroes.common.entity.TentacleEntity$TentacleMode",
                "com.fiskmods.heroes.common.entity.ShadowDomeEntity",
                "com.fiskmods.heroes.common.entity.SentryEntity",
                "com.fiskmods.heroes.common.entity.SentryEntity$SentryBehaviorMode",
                "com.fiskmods.heroes.common.entity.client.TrickArrowRenderer",
                "com.fiskmods.heroes.common.entity.client.EnergyProjectileRenderer",
                "com.fiskmods.heroes.common.entity.client.GrapplingHookRenderer",
                "com.fiskmods.heroes.common.entity.client.ThrownShieldRenderer",
                "com.fiskmods.heroes.common.entity.client.TentacleRenderer",
                "com.fiskmods.heroes.common.entity.client.ShadowDomeRenderer",
                "com.fiskmods.heroes.common.entity.client.SentryRenderer"
        );
        for (String fqcn : entityAndRendererClasses) {
            assertNotNull(Class.forName(fqcn, false, cl), "Missing class: " + fqcn);
        }
    }

    @Test
    void trickArrowTypesAliasesTripleSpreadGrappleAndBounceMath() {
        assertEquals(TrickArrowType.EXPLOSIVE, TrickArrowType.byName("explosive"));
        assertEquals(TrickArrowType.FIRE, TrickArrowType.byName("fire"));
        assertEquals(TrickArrowType.FIRE, TrickArrowType.byName("fiskheroes:arrow_fire_charge"));
        assertEquals(TrickArrowType.FROST, TrickArrowType.byName("frost"));
        assertEquals(TrickArrowType.SMOKE, TrickArrowType.byName("smoke_bomb"));
        assertEquals(TrickArrowType.GRAPPLE, TrickArrowType.byName("grapple"));
        assertEquals(TrickArrowType.GRAPPLE, TrickArrowType.byName("grappling_hook"));
        assertEquals(TrickArrowType.EMP, TrickArrowType.byName("emp"));
        assertEquals(TrickArrowType.EMP, TrickArrowType.byName("pulse"));
        assertEquals(TrickArrowType.KRYPTONITE, TrickArrowType.byName("kryptonite"));
        assertEquals(TrickArrowType.KRYPTONITE, TrickArrowType.byName("tutridium"));
        assertEquals(TrickArrowType.SONIC, TrickArrowType.byName("sonic"));
        assertEquals(TrickArrowType.TRIPLE, TrickArrowType.byName("triple"));
        assertTrue(TrickArrowType.TRIPLE.isTripleVolley());
        assertTrue(TrickArrowType.TRIPLE_EXPLOSIVE.isTripleVolley());
        assertTrue(TrickArrowType.EXPLOSIVE.isExplosive());
        assertTrue(TrickArrowType.KRYPTONITE.isArmorPiercing());

        float[] offsets = ProjectilePhysics.computeTripleYawOffsets(7.5f);
        assertArrayEquals(new float[]{-7.5f, 0.0f, 7.5f}, offsets, 1e-5f);

        Vec3 pull = ProjectilePhysics.computeTrickArrowGrapplePull(new Vec3(0, 64, 0), new Vec3(10, 74, 0), 1.6);
        assertTrue(pull.x > 0.0 && pull.y > 0.0);

        Vec3 bounced = ProjectilePhysics.computeReflectionVelocity(new Vec3(1.0, -2.0, 0.0), new Vec3(0.0, 1.0, 0.0), 0.85);
        assertEquals(0.85, bounced.x, 1e-5);
        assertEquals(1.70, bounced.y, 1e-5);
        assertEquals(0.0, bounced.z, 1e-5);
    }

    @Test
    void energyProjectileAoeFalloffAndColorUnpacking() {
        float centerDmg = ProjectilePhysics.computeAoeDamage(10.0f, 0.0, 4.0f);
        float midDmg = ProjectilePhysics.computeAoeDamage(10.0f, 2.0, 4.0f);
        float outsideDmg = ProjectilePhysics.computeAoeDamage(10.0f, 4.5, 4.0f);
        assertEquals(10.0f, centerDmg, 1e-4f);
        assertTrue(midDmg > 0.0f && midDmg < centerDmg);
        assertEquals(0.0f, outsideDmg, 1e-4f);

        int cyan = 0x38BDF8;
        assertEquals(0x38 / 255.0f, ProjectilePhysics.unpackRed(cyan), 1e-4f);
        assertEquals(0xBD / 255.0f, ProjectilePhysics.unpackGreen(cyan), 1e-4f);
        assertEquals(0xF8 / 255.0f, ProjectilePhysics.unpackBlue(cyan), 1e-4f);
    }

    @Test
    void grapplingHookPullAndPendulumConstraintPreserveTangentialSwing() {
        Vec3 pull = ProjectilePhysics.computeGrapplePullVelocity(new Vec3(0, 0, 0), new Vec3(0, 10, 0), 1.4);
        assertEquals(0.0, pull.x, 1e-5);
        assertEquals(1.4, pull.y, 1e-5);

        Vec3 anchor = new Vec3(0, 20, 0);
        Vec3 ownerPos = new Vec3(0, 8, 0);
        Vec3 ownerVel = new Vec3(0.8, -0.5, 0.0);
        Vec3 constrained = ProjectilePhysics.computePendulumConstraint(ownerPos, ownerVel, anchor, 10.0);
        assertEquals(0.8, constrained.x, 1e-5);
        assertTrue(constrained.y > 0.0, "Taut pendulum constraint should cancel downward stretch and apply inward tension");
    }

    @Test
    void thrownShieldBoomerangReflectionReturnAndCatch() {
        Vec3 reflected = ProjectilePhysics.computeReflectionVelocity(new Vec3(1.0, 0.0, 1.0), new Vec3(-1.0, 0.0, 0.0), 0.9);
        assertEquals(-0.9, reflected.x, 1e-5);
        assertEquals(0.9, reflected.z, 1e-5);

        Vec3 returnVel = ProjectilePhysics.computeReturnVelocity(new Vec3(10, 64, 0), new Vec3(0, 64, 0), 1.35);
        assertEquals(-1.35, returnVel.x, 1e-5);
        assertEquals(0.0, returnVel.y, 1e-5);

        assertTrue(ProjectilePhysics.shouldCatch(new Vec3(0.5, 64, 0.5), new Vec3(0, 64, 0), 1.6));
        assertFalse(ProjectilePhysics.shouldCatch(new Vec3(3.0, 64, 0), new Vec3(0, 64, 0), 1.6));
    }

    @Test
    void tentacleArticulationReachClampAndShoulderOffsets() {
        Vec3 leftUpper = EntityKinematics.computeShoulderOffset(0, 0.0f);
        Vec3 rightUpper = EntityKinematics.computeShoulderOffset(1, 0.0f);
        assertEquals(-leftUpper.x, rightUpper.x, 1e-5);
        assertEquals(leftUpper.y, rightUpper.y, 1e-5);

        Vec3 base = new Vec3(0, 65, 0);
        Vec3 clamped = EntityKinematics.clampToReach(base, new Vec3(20, 65, 0), 8.0);
        assertEquals(8.0, clamped.distanceTo(base), 1e-5);

        List<Vec3> segments = EntityKinematics.computeArticulatedSegments(base, clamped, new Vec3(4, 67, 0), 8);
        assertEquals(9, segments.size());
        assertEquals(base, segments.get(0));
        assertEquals(clamped, segments.get(segments.size() - 1));
    }

    @Test
    void shadowDomeRadiusLifecycleAndSphericalBounds() {
        assertEquals(0.0f, EntityKinematics.computeEffectiveRadius(24.0f, 0, 1200, 20), 1e-4f);
        assertEquals(12.0f, EntityKinematics.computeEffectiveRadius(24.0f, 10, 1200, 20), 1e-4f);
        assertEquals(24.0f, EntityKinematics.computeEffectiveRadius(24.0f, 100, 1200, 20), 1e-4f);
        assertEquals(12.0f, EntityKinematics.computeEffectiveRadius(24.0f, 1190, 1200, 20), 1e-4f);
        assertEquals(0.0f, EntityKinematics.computeEffectiveRadius(24.0f, 1200, 1200, 20), 1e-4f);

        Vec3 center = new Vec3(0, 64, 0);
        assertTrue(EntityKinematics.isPointInsideSphere(center, 24.0f, new Vec3(10, 64, 10)));
        assertFalse(EntityKinematics.isPointInsideSphere(center, 24.0f, new Vec3(20, 64, 20)));

        AABB touchingBox = new AABB(23.5, 63.0, -0.5, 25.0, 65.0, 0.5);
        AABB outsideBox = new AABB(25.0, 63.0, -0.5, 26.0, 65.0, 0.5);
        assertTrue(EntityKinematics.isBoxIntersectingSphere(center, 24.0f, touchingBox));
        assertFalse(EntityKinematics.isBoxIntersectingSphere(center, 24.0f, outsideBox));
    }

    @Test
    void entitiesWorldLangJsonIsValidAndComplete() throws Exception {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(
                "assets/fiskheroes/lang/en_us_entities_world.json")) {
            assertNotNull(in, "en_us_entities_world.json must exist");
            JsonObject obj = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            assertTrue(obj.has("entity.fiskheroes.trick_arrow"));
            assertTrue(obj.has("entity.fiskheroes.energy_projectile"));
            assertTrue(obj.has("entity.fiskheroes.grappling_hook"));
            assertTrue(obj.has("entity.fiskheroes.thrown_shield"));
            assertTrue(obj.has("entity.fiskheroes.tentacle"));
            assertTrue(obj.has("entity.fiskheroes.shadow_dome"));
            assertTrue(obj.has("entity.fiskheroes.sentry"));
            assertTrue(obj.has("arrow.fiskheroes.kryptonite"));
        }
    }
}
