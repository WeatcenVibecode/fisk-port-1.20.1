package com.fiskmods.heroes;

import com.fiskmods.heroes.client.animation.AnimationRegistry;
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
import com.fiskmods.heroes.common.hero.modifier.IHeroModifier;
import com.fiskmods.heroes.common.hero.modifier.ModifierRegistry;
import com.fiskmods.heroes.common.hero.modifier.combat.CombatModifiers;
import com.fiskmods.heroes.common.hero.modifier.movement.LeapingModifier;
import com.fiskmods.heroes.common.hero.modifier.movement.MovementModifiers;
import com.fiskmods.heroes.pack.HeroPackLoader;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Iteration 3 tests covering Priority 1 movement modifier parity and Priority 2 render effects,
 * dynamic .tx.json textures, animations, core shaders, and GUI HUD bars.
 */
public class PriorityTwoRenderAndMovementTest {

    @BeforeAll
    static void setupPacksAndModifiers() {
        HeroPackLoader.LoadReport heroReport = HeroPackLoader.loadFromClasspath();
        assertFalse(heroReport.hasErrors(), () -> "HeroPackLoader errors: " + heroReport.errors());
        RenderPackLoader.LoadReport renderReport = RenderPackLoader.loadFromClasspath();
        assertFalse(renderReport.hasErrors(), () -> "RenderPackLoader errors: " + renderReport.errors());
        MovementModifiers.registerAll();
        CombatModifiers.registerAll();
    }

    @Test
    void testAllNineMovementModifiersRegisteredAsNonStubs() {
        String[] movementModifiers = {
                "web_swinging",
                "web_zip",
                "wall_crawling",
                "leaping",
                "size_manipulation",
                "intangibility",
                "teleportation",
                "slow_motion",
                "frost_walking"
        };
        for (String name : movementModifiers) {
            IHeroModifier mod = ModifierRegistry.get(new ResourceLocation("fiskheroes", name));
            assertNotNull(mod, "Missing modifier: " + name);
            assertFalse(mod.getClass().getSimpleName().contains("Stub"),
                    "Movement modifier should not be stub: " + name + " -> " + mod.getClass().getName());
        }
    }

    @Test
    void testLeapingUpwardJumpDetectionHandlesClientPredictedDeltaY() {
        assertTrue(LeapingModifier.isUpwardJump(0.0, 0.2),
                "Client-predicted upward deltaY should trigger leaping boost even when ServerPlayer deltaMovement.y is 0");
        assertTrue(LeapingModifier.isUpwardJump(0.15, 0.0));
        assertFalse(LeapingModifier.isUpwardJump(0.0, 0.0));
        assertFalse(LeapingModifier.isUpwardJump(-0.1, -0.1));
    }

    @Test
    void testHeroEffectsRendererEmitsEffectDrawCallsForNewEffectTypes() {
        // 1. reverse_flash -> vibration when mask_open is true
        IHeroData rfData = new HeroDataImpl();
        rfData.set("fiskheroes:mask_open", true, false);
        List<RenderScriptObjects.EffectDrawCall> rfCalls = renderHero("reverse_flash", rfData, "HELMET");
        assertTrue(rfCalls.stream().anyMatch(c -> "fiskheroes:vibration".equals(c.type())),
                "reverse_flash should emit fiskheroes:vibration when mask_open=true, got: " + rfCalls);

        // 2. colossus_xmen -> metal_heat with expected opacity
        IHeroData colData = new HeroDataImpl();
        colData.set("fiskheroes:metal_heat", 0.65f, false);
        List<RenderScriptObjects.EffectDrawCall> colCalls = renderHero("colossus_xmen", colData, "HELMET");
        RenderScriptObjects.EffectDrawCall heatCall = colCalls.stream()
                .filter(c -> "fiskheroes:metal_heat".equals(c.type()))
                .findFirst()
                .orElse(null);
        assertNotNull(heatCall, "colossus_xmen should emit fiskheroes:metal_heat, got: " + colCalls);
        assertEquals(0.65, heatCall.opacity(), 1e-4);

        // 3. the_rival -> ears on HELMET (angle=20, inset=0.075)
        List<RenderScriptObjects.EffectDrawCall> rivalCalls = renderHero("the_rival", new HeroDataImpl(), "HELMET");
        RenderScriptObjects.EffectDrawCall earsCall = rivalCalls.stream()
                .filter(c -> "fiskheroes:ears".equals(c.type()))
                .findFirst()
                .orElse(null);
        assertNotNull(earsCall, "the_rival should emit fiskheroes:ears on HELMET, got: " + rivalCalls);
        assertEquals(20.0, earsCall.angle(), 1e-4);
        assertEquals(0.075, earsCall.inset(), 1e-4);

        // 4. killer_frost -> chest on CHESTPLATE (extrude=0.75, yOffset=1)
        List<RenderScriptObjects.EffectDrawCall> frostCalls = renderHero("killer_frost", new HeroDataImpl(), "CHESTPLATE");
        RenderScriptObjects.EffectDrawCall chestCall = frostCalls.stream()
                .filter(c -> "fiskheroes:chest".equals(c.type()))
                .findFirst()
                .orElse(null);
        assertNotNull(chestCall, "killer_frost should emit fiskheroes:chest on CHESTPLATE, got: " + frostCalls);
        assertEquals(0.75, chestCall.extrude(), 1e-4);
        assertEquals(1.0, chestCall.yOffset(), 1e-4);

        // 5. falcon -> wings on CHESTPLATE (unfold=1.0 via dyn/wing_timer)
        IHeroData falconData = new HeroDataImpl();
        falconData.set("fiskheroes:dyn/wing_timer", 1.0f, false);
        List<RenderScriptObjects.EffectDrawCall> falconCalls = renderHero("falcon", falconData, "CHESTPLATE");
        RenderScriptObjects.EffectDrawCall wingsCall = falconCalls.stream()
                .filter(c -> "fiskheroes:wings".equals(c.type()))
                .findFirst()
                .orElse(null);
        assertNotNull(wingsCall, "falcon should emit fiskheroes:wings on CHESTPLATE, got: " + falconCalls);
        assertEquals(1.0, wingsCall.unfold(), 1e-4);

        // 6. spider_man -> wingsuit on CHESTPLATE (unfold=0.8 via wing_animation_timer)
        IHeroData spideyData = new HeroDataImpl();
        spideyData.set("fiskheroes:wing_animation_timer", 0.8f, false);
        List<RenderScriptObjects.EffectDrawCall> spideyCalls = renderHero("spider_man", spideyData, "CHESTPLATE");
        RenderScriptObjects.EffectDrawCall wingsuitCall = spideyCalls.stream()
                .filter(c -> "fiskheroes:wingsuit".equals(c.type()))
                .findFirst()
                .orElse(null);
        assertNotNull(wingsuitCall, "spider_man should emit fiskheroes:wingsuit on CHESTPLATE, got: " + spideyCalls);
        assertEquals(0.8, wingsuitCall.unfold(), 1e-4);

        // 7. the_tick -> antennae on HELMET (angle=90.0)
        List<RenderScriptObjects.EffectDrawCall> tickCalls = renderHero("the_tick", new HeroDataImpl(), "HELMET");
        RenderScriptObjects.EffectDrawCall antennaeCall = tickCalls.stream()
                .filter(c -> "fiskheroes:antennae".equals(c.type()))
                .findFirst()
                .orElse(null);
        assertNotNull(antennaeCall, "the_tick should emit fiskheroes:antennae on HELMET, got: " + tickCalls);
        assertEquals(90.0, antennaeCall.angle(), 1e-4);
    }

    @Test
    void testAll25TxJsonFilesAndReferencedAssetsResolveOnClasspath() throws Exception {
        Path txDir = Path.of("src/main/resources/assets/fiskheroes/textures/heroes");
        assertTrue(Files.isDirectory(txDir), "Expected textures/heroes directory at " + txDir.toAbsolutePath());

        List<Path> txFiles;
        try (Stream<Path> walk = Files.list(txDir)) {
            txFiles = walk.filter(p -> p.getFileName().toString().endsWith(".tx.json")).sorted().toList();
        }
        assertEquals(25, txFiles.size(), "Expected 25 .tx.json files");

        List<String> missing = new ArrayList<>();
        for (Path txFile : txFiles) {
            JsonObject root = JsonParser.parseString(Files.readString(txFile, StandardCharsets.UTF_8)).getAsJsonObject();
            Map<String, List<String>> expansions = collectGetterValues(root);

            JsonElement texEl = root.get("texture");
            assertNotNull(texEl, "Missing 'texture' field in " + txFile.getFileName());

            if (texEl.isJsonPrimitive()) {
                for (String concrete : expandPlaceholders(texEl.getAsString(), expansions)) {
                    String cpPath = toHeroPngPath(concrete);
                    if (!resourceExists(cpPath)) {
                        missing.add(txFile.getFileName() + " -> " + cpPath);
                    }
                }
            } else if (texEl.isJsonObject()) {
                JsonObject texObj = texEl.getAsJsonObject();
                if (texObj.has("in")) {
                    for (String concrete : expandPlaceholders(texObj.get("in").getAsString(), expansions)) {
                        String cpPath = toHeroPngPath(concrete);
                        if (!resourceExists(cpPath)) {
                            missing.add(txFile.getFileName() + " [in] -> " + cpPath);
                        }
                    }
                }
                JsonArray transforms = texObj.getAsJsonArray("transform");
                if (transforms != null) {
                    for (JsonElement trEl : transforms) {
                        JsonObject tr = trEl.getAsJsonObject();
                        String op = tr.get("operation").getAsString();
                        String supply = tr.get("supply").getAsString();
                        if ("HUE".equals(op)) {
                            continue;
                        }
                        for (String concrete : expandPlaceholders(supply, expansions)) {
                            String cpPath = "STITCH".equals(op) ? toStitcherJsonPath(concrete) : toHeroPngPath(concrete);
                            if (!resourceExists(cpPath)) {
                                missing.add(txFile.getFileName() + " [" + op + "] -> " + cpPath);
                            }
                        }
                    }
                }
            }
        }
        assertTrue(missing.isEmpty(), () -> "Missing .tx.json referenced assets: " + missing);
    }

    @Test
    void testGuiBarTexturesExistAndResolveInHeroHudRenderer() {
        String[] bars = {
                "cryo_charge",
                "falcon_boost",
                "giant_mode",
                "intangibility",
                "nanite_transformation",
                "shadowform",
                "steel_transformation"
        };
        for (String bar : bars) {
            ResourceLocation expected = new ResourceLocation("fiskheroes", "textures/gui/bars/" + bar + ".png");
            assertEquals(expected, HeroHudRenderer.resolveBarTexture("fiskheroes:textures/gui/bars/" + bar + ".png"));
            assertEquals(expected, HeroHudRenderer.resolveBarTexture(bar));
            String cpPath = "assets/" + expected.getNamespace() + "/" + expected.getPath();
            assertTrue(resourceExists(cpPath), "Missing extracted HUD bar texture: " + cpPath);
        }
        assertNull(HeroHudRenderer.resolveBarTexture(null));
        assertNull(HeroHudRenderer.resolveBarTexture("   "));
    }

    @Test
    void testCoreShadersAndAnimationsLoaded() {
        List<String> missingShaders = FiskShaders.validateCoreShaderAssets();
        assertTrue(missingShaders.isEmpty(), () -> "Missing core shader assets: " + missingShaders);
        assertTrue(AnimationRegistry.size() >= 84,
                () -> "Expected at least 84 loaded animations (74 .fsk + 10 .anim.json), got " + AnimationRegistry.size());
    }

    private static List<RenderScriptObjects.EffectDrawCall> renderHero(String slug, IHeroData data, String renderLayer) {
        ResourceLocation heroId = new ResourceLocation("fiskheroes", slug);
        HeroRenderer renderer = HeroRendererRegistry.get(heroId);
        assertNotNull(renderer, "Missing HeroRenderer for " + heroId);
        HeroEntityProxy heroProxy = new HeroEntityProxy(new TestEntityBridge(data));
        RenderEntityProxy renderProxy = new RenderEntityProxy(heroProxy, heroId.toString());
        return renderer.renderEffects(renderProxy, renderLayer, false);
    }

    private static Map<String, List<String>> collectGetterValues(JsonObject root) {
        Map<String, List<String>> result = new LinkedHashMap<>();
        if (!root.has("getters") || !root.get("getters").isJsonObject()) {
            return result;
        }
        JsonObject getters = root.getAsJsonObject("getters");
        for (String key : getters.keySet()) {
            JsonObject getter = getters.getAsJsonObject(key);
            JsonElement valuesEl = getter.get("values");
            List<String> expanded = new ArrayList<>();
            if (valuesEl != null && valuesEl.isJsonArray()) {
                for (JsonElement v : valuesEl.getAsJsonArray()) {
                    expanded.add(v.getAsString());
                }
            } else if (valuesEl != null && valuesEl.isJsonObject()) {
                JsonObject range = valuesEl.getAsJsonObject();
                int min = range.get("min").getAsInt();
                int max = range.get("max").getAsInt();
                int step = range.has("step") ? range.get("step").getAsInt() : 1;
                for (int i = min; i <= max; i += Math.max(1, step)) {
                    expanded.add(Integer.toString(i));
                }
            }
            if (!expanded.isEmpty()) {
                result.put(key, expanded);
            }
        }
        return result;
    }

    private static List<String> expandPlaceholders(String pattern, Map<String, List<String>> getters) {
        List<String> current = List.of(pattern);
        for (Map.Entry<String, List<String>> entry : getters.entrySet()) {
            String token = "<" + entry.getKey() + ">";
            List<String> next = new ArrayList<>();
            for (String s : current) {
                if (s.contains(token)) {
                    for (String val : entry.getValue()) {
                        next.add(s.replace(token, val));
                    }
                } else {
                    next.add(s);
                }
            }
            current = next;
        }
        return current;
    }

    private static String toHeroPngPath(String rlRaw) {
        ResourceLocation rl = rlRaw.contains(":") ? new ResourceLocation(rlRaw) : new ResourceLocation("fiskheroes", rlRaw);
        return "assets/" + rl.getNamespace() + "/textures/heroes/" + rl.getPath() + ".png";
    }

    private static String toStitcherJsonPath(String rlRaw) {
        ResourceLocation rl = rlRaw.contains(":") ? new ResourceLocation(rlRaw) : new ResourceLocation("fiskheroes", rlRaw);
        return "assets/" + rl.getNamespace() + "/textures/stitchers/" + rl.getPath() + ".json";
    }

    private static boolean resourceExists(String classpathPath) {
        try (InputStream in = PriorityTwoRenderAndMovementTest.class.getClassLoader().getResourceAsStream(classpathPath)) {
            return in != null;
        } catch (Exception e) {
            return false;
        }
    }

    private record TestEntityBridge(IHeroData data) implements IEntityBridge {
        @Override public IHeroData getHeroData() { return data; }
        @Override public boolean isSprinting() { return false; }
        @Override public boolean isSneaking() { return false; }
        @Override public boolean isOnGround() { return true; }
        @Override public boolean isInWater() { return false; }
        @Override public boolean isWet() { return false; }
        @Override public boolean isPunching() { return false; }
        @Override public boolean isUsingItem() { return false; }
        @Override public double getMotionY() { return 0.0; }
        @Override public double getX() { return 0.0; }
        @Override public double getY() { return 64.0; }
        @Override public double getZ() { return 0.0; }
        @Override public boolean isBlockSolidAt(int x, int y, int z) { return false; }
        @Override public boolean hasStatusEffect(String effectId) { return false; }
        @Override public void playSound(String soundId, float volume, float pitch) {}
        @Override public String getHeldItemName() { return "minecraft:air"; }
        @Override public boolean isHeldItemEmpty() { return true; }
        @Override public boolean isHeldItemGun() { return false; }
        @Override public boolean isHeldItemWeapon() { return false; }
        @Override public boolean doesHeldItemNeedTwoHands() { return false; }
        @Override public boolean getHeldItemNbtBoolean(String key) { return false; }
        @Override public int getHeldItemNbtInt(String key) { return 0; }
        @Override public String getHeldItemNbtString(String key) { return ""; }
    }
}
