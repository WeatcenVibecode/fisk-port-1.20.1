package com.fiskmods.heroes.mixin;

import com.fiskmods.heroes.client.hook.ClientMixinHooks;
import com.fiskmods.heroes.common.data.HeroDataImpl;
import com.fiskmods.heroes.common.hook.MixinHooks;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class MixinConfigTest {

    @AfterEach
    void cleanupPoseCallbacks() {
        MixinHooks.clearPoseCallbacks();
    }

    private JsonObject loadMixinsConfig() throws Exception {
        try (InputStream in = MixinConfigTest.class.getResourceAsStream("/fiskheroes.mixins.json")) {
            assertNotNull(in, "fiskheroes.mixins.json must exist on the classpath");
            try (InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                return JsonParser.parseReader(reader).getAsJsonObject();
            }
        }
    }

    private static List<String> toStringList(JsonArray array) {
        List<String> list = new ArrayList<>();
        for (JsonElement element : array) {
            list.add(element.getAsString());
        }
        return list;
    }

    @Test
    void mixinsJsonHasRequiredMetadata() throws Exception {
        JsonObject root = loadMixinsConfig();
        assertTrue(root.get("required").getAsBoolean());
        assertEquals("0.8", root.get("minVersion").getAsString());
        assertEquals("com.fiskmods.heroes.mixin", root.get("package").getAsString());
        assertEquals("JAVA_17", root.get("compatibilityLevel").getAsString());
        assertEquals("fiskheroes.refmap.json", root.get("refmap").getAsString());

        assertTrue(root.has("injectors"), "injectors block must be configured");
        assertTrue(root.getAsJsonObject("injectors").get("defaultRequire").getAsInt() >= 1);
    }

    @Test
    void nonMixinHelpersLiveOutsideMixinPackage() {
        assertFalse(MixinHooks.class.getName().startsWith("com.fiskmods.heroes.mixin."));
        assertFalse(ClientMixinHooks.class.getName().startsWith("com.fiskmods.heroes.mixin."));
    }

    @Test
    void declaredMixinClassesExistAndRespectCommonClientSplit() throws Exception {
        JsonObject root = loadMixinsConfig();
        String basePackage = root.get("package").getAsString();
        List<String> common = toStringList(root.getAsJsonArray("mixins"));
        List<String> client = toStringList(root.getAsJsonArray("client"));

        assertTrue(common.containsAll(List.of(
                "EntityIntangibilityMixin",
                "LivingEntityIntangibilityMixin",
                "BlockCollisionMixin",
                "EntitySizeMixin",
                "PlayerSizeMixin",
                "LivingEntityWallCrawlMixin"
        )));

        assertTrue(client.containsAll(List.of(
                "client.LivingEntityRendererScaleMixin",
                "client.CameraScaleMixin",
                "client.HumanoidModelMixin",
                "client.MinecraftTimerMixin",
                "client.SoundEngineMixin"
        )));

        for (String entry : common) {
            assertFalse(entry.startsWith("client."), "Common mixins must not contain client entry: " + entry);
        }
        for (String entry : client) {
            assertTrue(entry.startsWith("client."), "Client mixins must live under client subpackage: " + entry);
        }

        Set<String> intersection = new HashSet<>(common);
        intersection.retainAll(client);
        assertTrue(intersection.isEmpty(), "Common and client mixin lists must be disjoint: " + intersection);

        ClassLoader cl = MixinConfigTest.class.getClassLoader();
        List<String> allEntries = new ArrayList<>(common);
        allEntries.addAll(client);
        for (String entry : allEntries) {
            String fqcn = basePackage + "." + entry;
            Class<?> clazz = Class.forName(fqcn, false, cl);
            assertNotNull(clazz, "Mixin class must be loadable: " + fqcn);
            String classResource = fqcn.replace('.', '/') + ".class";
            try (InputStream classStream = cl.getResourceAsStream(classResource)) {
                assertNotNull(classStream, "Classfile must exist for " + fqcn);
                String rawConstantPool = new String(classStream.readAllBytes(), StandardCharsets.ISO_8859_1);
                assertTrue(
                        rawConstantPool.contains("Lorg/spongepowered/asm/mixin/Mixin;"),
                        "Mixin class must carry @Mixin in bytecode: " + fqcn
                );
            }
        }
    }

    @Test
    void intangibilityHooksReadCanonicalHeroDataKey() {
        assertFalse(MixinHooks.isIntangible((HeroDataImpl) null));

        HeroDataImpl data = new HeroDataImpl();
        assertFalse(MixinHooks.isIntangible(data));

        data.set(MixinHooks.KEY_INTANGIBLE, true, true);
        assertTrue(MixinHooks.isIntangible(data));

        data.set(MixinHooks.KEY_INTANGIBLE, false, true);
        assertFalse(MixinHooks.isIntangible(data));
    }

    @Test
    void scaleHooksClampToSafeBoundsAndHandleInvalidValues() {
        assertEquals(1.0f, MixinHooks.getScale((HeroDataImpl) null), 1e-6f);

        HeroDataImpl data = new HeroDataImpl();
        assertEquals(1.0f, MixinHooks.getScale(data), 1e-6f);

        data.set(MixinHooks.KEY_SCALE, 0.5f, true);
        assertEquals(0.5f, MixinHooks.getScale(data), 1e-6f);

        data.set(MixinHooks.KEY_SCALE, 1.3f, true);
        assertEquals(1.3f, MixinHooks.getScale(data), 1e-6f);

        data.set(MixinHooks.KEY_SCALE, 0.001f, true);
        assertEquals(MixinHooks.MIN_SCALE, MixinHooks.getScale(data), 1e-6f);

        data.set(MixinHooks.KEY_SCALE, -3.0f, true);
        assertEquals(MixinHooks.MIN_SCALE, MixinHooks.getScale(data), 1e-6f);

        data.set(MixinHooks.KEY_SCALE, 64.0f, true);
        assertEquals(MixinHooks.MAX_SCALE, MixinHooks.getScale(data), 1e-6f);

        assertEquals(1.0f, MixinHooks.clampScale(Float.NaN), 1e-6f);
        assertEquals(1.0f, MixinHooks.clampScale(Float.POSITIVE_INFINITY), 1e-6f);
    }

    @Test
    void slowMotionAndWallCrawlingHooksReadCanonicalKeys() {
        assertFalse(MixinHooks.isSlowMotion((HeroDataImpl) null));
        assertFalse(MixinHooks.isWallCrawling((HeroDataImpl) null));
        assertEquals(1.0f, MixinHooks.getSlowMotionFactor((HeroDataImpl) null), 1e-6f);
        assertEquals(1.0f, MixinHooks.getSoundPitchScale((HeroDataImpl) null), 1e-6f);

        HeroDataImpl data = new HeroDataImpl();
        assertEquals(1.0f, MixinHooks.getSlowMotionFactor(data), 1e-6f);
        assertEquals(1.0f, MixinHooks.getSoundPitchScale(data), 1e-6f);

        data.set(MixinHooks.KEY_SLOW_MOTION, true, true);
        data.set(MixinHooks.KEY_SPEEDING, true, true);
        data.set(MixinHooks.KEY_WALL_CRAWLING, true, true);

        assertTrue(MixinHooks.isSlowMotion(data));
        assertTrue(MixinHooks.isSpeeding(data));
        assertTrue(MixinHooks.isWallCrawling(data));
        assertEquals(MixinHooks.SLOW_MOTION_FACTOR, MixinHooks.getSlowMotionFactor(data), 1e-6f);
        assertEquals(MixinHooks.SLOW_MOTION_SOUND_PITCH, MixinHooks.getSoundPitchScale(data), 1e-6f);
    }

    @Test
    void poseCallbackRegistryDispatchesDeduplicatesAndIsolatesExceptions() {
        AtomicInteger calls = new AtomicInteger();
        Object fakeModel = new Object();

        MixinHooks.PoseCallback failing = (model, entity, ls, lsa, age, yaw, pitch) -> {
            throw new IllegalStateException("simulated listener error");
        };
        MixinHooks.PoseCallback healthy = (model, entity, ls, lsa, age, yaw, pitch) -> {
            assertSame(fakeModel, model);
            assertEquals(1.5f, ls, 1e-6f);
            assertEquals(0.75f, lsa, 1e-6f);
            assertEquals(20.0f, age, 1e-6f);
            assertEquals(15.0f, yaw, 1e-6f);
            assertEquals(-10.0f, pitch, 1e-6f);
            calls.incrementAndGet();
        };

        MixinHooks.registerPoseCallback(failing);
        MixinHooks.registerPoseCallback(healthy);
        MixinHooks.registerPoseCallback(healthy); // duplicate ignored
        assertEquals(2, MixinHooks.getPoseCallbackCount());

        MixinHooks.dispatchPoseCallbacks(fakeModel, null, 1.5f, 0.75f, 20.0f, 15.0f, -10.0f);
        assertEquals(1, calls.get());

        assertTrue(MixinHooks.unregisterPoseCallback(healthy));
        assertFalse(MixinHooks.unregisterPoseCallback(healthy));
        assertEquals(1, MixinHooks.getPoseCallbackCount());

        MixinHooks.dispatchPoseCallbacks(fakeModel, null, 1.5f, 0.75f, 20.0f, 15.0f, -10.0f);
        assertEquals(1, calls.get());
    }
}
