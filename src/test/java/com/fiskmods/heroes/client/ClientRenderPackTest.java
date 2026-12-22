package com.fiskmods.heroes.client;

import com.fiskmods.fsk.FskAnimation;
import com.fiskmods.fsk.FskEvalContext;
import com.fiskmods.heroes.client.animation.AnimationRegistry;
import com.fiskmods.heroes.client.model.MeshDefinition;
import com.fiskmods.heroes.client.model.RenderAssetsRegistry;
import com.fiskmods.heroes.client.model.TabulaModel;
import com.fiskmods.heroes.client.model.TrailModelDefinition;
import com.fiskmods.heroes.client.pack.HeroRenderer;
import com.fiskmods.heroes.client.pack.HeroRendererRegistry;
import com.fiskmods.heroes.client.pack.RenderEntityProxy;
import com.fiskmods.heroes.client.pack.RenderPackLoader;
import com.fiskmods.heroes.client.pack.RenderScriptObjects;
import com.fiskmods.heroes.client.render.FiskShaders;
import com.fiskmods.heroes.client.render.HeroHudRenderer;
import com.fiskmods.heroes.common.data.HeroDataImpl;
import com.fiskmods.heroes.common.data.HeroEntityProxy;
import com.fiskmods.heroes.common.data.IEntityBridge;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Power;
import com.fiskmods.heroes.common.hero.PowerRegistry;
import com.fiskmods.heroes.pack.HeroPackLoader;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ClientRenderPackTest {

    private static RenderPackLoader.LoadReport report;

    @BeforeAll
    static void loadAll() {
        HeroPackLoader.loadFromClasspath();
        report = RenderPackLoader.loadFromClasspath();
    }

    @Test
    void loadsAll130RendererScriptsAndAssetsWithZeroErrors() {
        assertTrue(report.errors().isEmpty(), () -> "Expected 0 RenderPack errors, got:\n" + String.join("\n", report.errors()));
        assertEquals(127, report.renderers(), "Expected all 127 hero renderer scripts to load");
        assertEquals(16, report.externalModules(), "Expected all 16 external renderer modules to load");
        assertEquals(28, report.tabulaModels(), "Expected all 13 hero and 15 FiskTag Tabula .tbl models");
        assertEquals(19, report.beams(), "Expected all 14 hero and 5 FiskTag beam definitions");
        assertEquals(17, report.trails(), "Expected all 17 trail definitions");
        assertEquals(6, report.shapes(), "Expected all 6 shape definitions");
        assertTrue(report.meshes() >= 2, "Expected cape mesh definitions to load");
        assertTrue(AnimationRegistry.size() >= 84, "Expected all 74 .fsk + 10 .anim.json animations");
    }

    @Test
    void allFskAndAnimJsonEvaluateCleanlyWithoutNaN() {
        assertFalse(AnimationRegistry.getAll().isEmpty());

        for (Map.Entry<ResourceLocation, FskAnimation> entry : AnimationRegistry.getAll().entrySet()) {
            for (double d : new double[]{0.0, 0.5, 1.0}) {
                FskEvalContext ctx = new FskEvalContext();
                ctx.set("data", d);
                ctx.set("data_0", d);
                ctx.set("data_1", 0.5);
                ctx.set("data_2", 0.25);
                ctx.set("data_3", 0.1);
                ctx.set("data_4", 0.0);
                ctx.set("motX", 0.25);
                ctx.set("motY", 0.15);
                ctx.set("motZ", -0.2);
                ctx.set("lookX", 0.0);
                ctx.set("lookZ", 1.0);
                ctx.set("yaw", 45.0);
                ctx.set("bodyYaw", 30.0);
                ctx.set("pitch", -20.0);
                ctx.set("limbSwing", 2.4);
                ctx.set("limbSwingAmount", 0.8);
                ctx.set("scale", 1.0);

                assertDoesNotThrow(() -> entry.getValue().evaluate(ctx),
                        () -> "Animation evaluation failed for " + entry.getKey() + " at data=" + d);

                for (Map.Entry<String, Double> v : ctx.getVariables().entrySet()) {
                    assertFalse(Double.isNaN(v.getValue()) || Double.isInfinite(v.getValue()),
                            () -> "Non-finite value for " + v.getKey() + " in " + entry.getKey());
                }
            }
        }

        // Verify aiming.fsk rotates rightArm toward head - pi/2 and emits firstPerson/translate/rotate
        FskAnimation aiming = AnimationRegistry.get("fiskheroes:aiming");
        assertNotNull(aiming);
        FskEvalContext aimCtx = new FskEvalContext();
        aimCtx.set("data", 1.0);
        aimCtx.set("head_rotX", 0.2);
        aimCtx.set("head_rotY", -0.3);
        aiming.evaluate(aimCtx);
        assertEquals(0.2 - Math.PI / 2.0, aimCtx.get("rightArm_rotX"), 1e-5);
        assertTrue(aimCtx.getOut().firstPerson);
        assertFalse(aimCtx.getOut().rotations.isEmpty());

        // Verify composite .anim.json executes header + hover + boost
        FskAnimation ironManFlight = AnimationRegistry.get("fiskheroes:flight/iron_man.anim.json");
        assertNotNull(ironManFlight);
        assertEquals(3, ironManFlight.getScripts().size());
        FskEvalContext flightCtx = new FskEvalContext();
        flightCtx.set("data_0", 1.0);
        flightCtx.set("data_1", 1.0);
        flightCtx.set("data_2", 1.0);
        flightCtx.set("motZ", 0.8);
        flightCtx.set("lookZ", 1.0);
        ironManFlight.evaluate(flightCtx);
        assertNotEquals(0.0, flightCtx.get("head_rotX"));
        assertFalse(flightCtx.getOut().rotations.isEmpty());
    }

    @Test
    void tabulaModelsParseAndBuild1201ModelTrees() {
        assertEquals(28, RenderAssetsRegistry.getAllTabula().size());
        for (Map.Entry<ResourceLocation, TabulaModel> entry : RenderAssetsRegistry.getAllTabula().entrySet()) {
            TabulaModel tbl = entry.getValue();
            assertTrue(tbl.getTotalCubeCount() > 0, "Expected cubes in " + entry.getKey());
            assertNotNull(tbl.buildLayerDefinition(), "Failed building LayerDefinition for " + entry.getKey());
            TabulaModel.BakedTabulaModel baked = tbl.bake();
            assertNotNull(baked.getRoot());
            assertFalse(baked.getPartsByName().isEmpty());
        }

        TabulaModel mk46Helmet = RenderAssetsRegistry.getTabula("fiskheroes:mk46_helmet");
        assertNotNull(mk46Helmet);
        TabulaModel.BakedTabulaModel bakedHelmet = mk46Helmet.bake();
        assertTrue(bakedHelmet.getPartsByName().containsKey("faceplateB"));
        assertTrue(bakedHelmet.getPartsByName().containsKey("helmetR2"));
    }

    @Test
    void heroRendererInheritanceTexturesAndEffectsWork() {
        // Inheritance: captain_america_aou extends captain_america extends hero_basic
        HeroRenderer cap = HeroRendererRegistry.get(new ResourceLocation("fiskheroes", "captain_america"));
        HeroRenderer capAou = HeroRendererRegistry.get(new ResourceLocation("fiskheroes", "captain_america_aou"));
        assertNotNull(cap);
        assertNotNull(capAou);
        assertNotNull(capAou.findProperty("fiskheroes:equipped_item"));

        HeroDataImpl data = new HeroDataImpl();
        RenderEntityProxy capProxy = new RenderEntityProxy(new HeroEntityProxy(new DummyBridge(data)), "fiskheroes:captain_america_aou");
        assertEquals(new ResourceLocation("fiskheroes", "textures/heroes/captain_america_aou_layer1.png"),
                capAou.resolveTexture(capProxy, "CHESTPLATE"));
        assertEquals(new ResourceLocation("fiskheroes", "textures/heroes/captain_america_aou_layer2.png"),
                capAou.resolveTexture(capProxy, "LEGGINGS"));

        // Iron Man MK50 dynamic textures + effects
        HeroRenderer mk50 = HeroRendererRegistry.get(new ResourceLocation("fiskheroes", "iron_man_mk50"));
        assertNotNull(mk50);
        data.set("fiskheroes:dyn/nanite_timer", 0.0f, true);
        RenderEntityProxy mk50Proxy = new RenderEntityProxy(new HeroEntityProxy(new DummyBridge(data)), "fiskheroes:iron_man_mk50");
        assertEquals(new ResourceLocation("fiskheroes", "textures/heroes/iron_man_mk50_reactor.png"),
                mk50.resolveTexture(mk50Proxy, "CHESTPLATE"));

        data.set("fiskheroes:dyn/nanite_timer", 1.0f, true);
        data.set("fiskheroes:blade_timer", 1.0f, true);
        data.set("fiskheroes:shield_timer", 1.0f, true);
        List<RenderScriptObjects.EffectDrawCall> calls = mk50.renderEffects(mk50Proxy, "CHESTPLATE", false);
        assertFalse(calls.isEmpty());
        assertTrue(calls.stream().anyMatch(c -> "fiskheroes:shield".equals(c.type()) && c.unfold() == 1.0));

        // Doctor Strange cape mesh evaluation
        HeroRenderer strange = HeroRendererRegistry.get(new ResourceLocation("fiskheroes", "doctor_strange"));
        assertNotNull(strange);
        List<RenderScriptObjects.EffectDrawCall> strangeCalls = strange.renderEffects(mk50Proxy, "CHESTPLATE", false);
        assertTrue(strangeCalls.stream().anyMatch(c -> "fiskheroes:cape".equals(c.type()) && c.mesh() != null && c.mesh().definition != null));
        MeshDefinition capeMesh = RenderAssetsRegistry.getMesh("fiskheroes:cape_default.mesh.json");
        assertNotNull(capeMesh);
        MeshDefinition.EvaluatedGrid grid = capeMesh.evaluate(mk50Proxy, Map.of("flare", 0.5, "flutter", 0.2, "wind", 1.0), 10, 24);
        assertEquals(24, grid.rows());
        assertEquals(10, grid.cols());

        // Speedster trail inheritance (lightning_gold -> lightning_base with @COLOR = 0xFF4D00)
        TrailModelDefinition goldTrail = RenderAssetsRegistry.getTrail("fiskheroes:lightning_gold");
        assertNotNull(goldTrail);
        assertEquals(0xFF4D00, goldTrail.getLightningColor());
        assertEquals(6, goldTrail.getLightningDensity());
    }

    @Test
    void coreShadersAndPowerHudDefinitionsAreValid() {
        List<String> shaderErrors = FiskShaders.validateCoreShaderAssets();
        assertTrue(shaderErrors.isEmpty(), () -> "Core shader errors:\n" + String.join("\n", shaderErrors));

        int hudCount = 0;
        for (Power power : PowerRegistry.getAll()) {
            for (JsonObject hud : power.getHudElements()) {
                assertTrue(hud.has("type"), "HUD missing type in " + power.getId());
                String type = hud.get("type").getAsString();
                assertTrue(List.of("PROGRESS", "CIRCLE", "DIAL", "CHARGE").contains(type), "Unexpected HUD type: " + type);
                if (hud.has("color")) {
                    assertNotEquals(0, HeroHudRenderer.resolveHudColor(hud.get("color").getAsString()));
                }
                hudCount++;
            }
        }
        assertTrue(hudCount >= 18, "Expected at least 18 HUD entries across powers");
    }

    private record DummyBridge(IHeroData data) implements IEntityBridge {
        @Override public IHeroData getHeroData() { return data; }
        @Override public boolean isSprinting() { return false; }
        @Override public boolean isSneaking() { return false; }
        @Override public boolean isOnGround() { return true; }
        @Override public boolean isInWater() { return false; }
        @Override public boolean isWet() { return false; }
        @Override public boolean isPunching() { return false; }
        @Override public boolean isUsingItem() { return false; }
        @Override public double getMotionY() { return 0; }
        @Override public double getX() { return 0; }
        @Override public double getY() { return 64; }
        @Override public double getZ() { return 0; }
        @Override public boolean isBlockSolidAt(int x, int y, int z) { return true; }
        @Override public boolean hasStatusEffect(String effectId) { return false; }
        @Override public void playSound(String soundId, float volume, float pitch) {}
        @Override public String getHeldItemName() { return ""; }
        @Override public boolean isHeldItemEmpty() { return true; }
        @Override public boolean isHeldItemGun() { return false; }
        @Override public boolean isHeldItemWeapon() { return false; }
        @Override public boolean doesHeldItemNeedTwoHands() { return false; }
        @Override public boolean getHeldItemNbtBoolean(String key) { return false; }
        @Override public int getHeldItemNbtInt(String key) { return 0; }
        @Override public String getHeldItemNbtString(String key) { return ""; }
    }
}
