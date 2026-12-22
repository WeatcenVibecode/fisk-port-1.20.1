package com.fiskmods.heroes;

import com.fiskmods.heroes.client.model.MeshDefinition;
import com.fiskmods.heroes.client.model.RenderAssetsRegistry;
import com.fiskmods.heroes.client.pack.HeroRenderer;
import com.fiskmods.heroes.client.pack.HeroRendererRegistry;
import com.fiskmods.heroes.client.pack.RenderEntityProxy;
import com.fiskmods.heroes.client.pack.RenderPackLoader;
import com.fiskmods.heroes.client.pack.RenderScriptObjects;
import com.fiskmods.heroes.common.data.HeroDataImpl;
import com.fiskmods.heroes.common.data.HeroEntityProxy;
import com.fiskmods.heroes.common.data.IEntityBridge;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroRegistry;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.Power;
import com.fiskmods.heroes.common.hero.PowerRegistry;
import com.fiskmods.heroes.common.hero.modifier.combat.CombatModifiers;
import com.fiskmods.heroes.common.hero.modifier.combat.EnergyProjectionModifier;
import com.fiskmods.heroes.common.projectile.EnergyProjectileEntity;
import com.fiskmods.heroes.pack.HeroPackLoader;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PriorityFixesTest {

    @BeforeAll
    static void init() {
        HeroPackLoader.loadFromClasspath();
        CombatModifiers.registerAll();
        RenderPackLoader.loadFromClasspath();
    }

    @Test
    void buildGradleDeclaresRhinoMinecraftLibrary() throws Exception {
        Path buildGradle = Path.of("build.gradle");
        assertTrue(Files.exists(buildGradle), "build.gradle must exist at project root");
        String content = Files.readString(buildGradle);
        assertTrue(content.contains("minecraftLibrary 'org.mozilla:rhino:1.7.15'"),
                "build.gradle must declare minecraftLibrary for Rhino so runClient includes org.mozilla.javascript.Scriptable");
    }

    @Test
    void ironManMaskAndStitcherAssetsAreConfigured() {
        assertNotNull(getClass().getClassLoader().getResource("assets/fiskheroes/textures/stitchers/mk46_helmet.json"),
                "mk46_helmet.json stitcher must exist on classpath");
        assertNotNull(getClass().getClassLoader().getResource("assets/fiskheroes/textures/heroes/empty_armor.png"),
                "empty_armor.png must exist for SentryRenderer");

        HeroRenderer mk45 = HeroRendererRegistry.get(new ResourceLocation("fiskheroes", "iron_man_mk45"));
        assertNotNull(mk45);
        HeroDataImpl data = new HeroDataImpl();
        data.set("fiskheroes:mask_open_timer2", 0.0f, false);
        RenderEntityProxy proxy = new RenderEntityProxy(new HeroEntityProxy(new TestBridge(data)), "fiskheroes:iron_man_mk45");
        List<RenderScriptObjects.EffectDrawCall> calls = mk45.renderEffects(proxy, "HELMET", false);
        assertTrue(calls.stream().anyMatch(c -> "fiskheroes:opening_mask".equals(c.type()) && c.progress() == 0.0),
                "Closed MK45 helmet must emit opening_mask with progress=0.0");
    }

    @Test
    void mk50AndMk85MaskToggleAndCrabCannonWorkCorrectly() {
        Hero mk50 = HeroRegistry.get(new ResourceLocation("fiskheroes", "iron_man_mk50"));
        Hero mk85 = HeroRegistry.get(new ResourceLocation("fiskheroes", "iron_man_mk85"));
        assertNotNull(mk50);
        assertNotNull(mk85);

        HeroDataImpl data = new HeroDataImpl();
        HeroEntityProxy proxy = new HeroEntityProxy(new TestBridge(data));

        data.set("fiskheroes:dyn/nanite_timer", 0.0f, false);
        assertFalse(mk50.getHasProperty().test(proxy, "MASK_TOGGLE"), "MASK_TOGGLE must be false before nanite transform");
        assertFalse(mk85.getHasProperty().test(proxy, "MASK_TOGGLE"), "MASK_TOGGLE must be false before nanite transform");

        data.set("fiskheroes:dyn/nanites", true, false);
        data.set("fiskheroes:dyn/nanite_timer", 1.0f, false);
        assertTrue(mk50.getHasProperty().test(proxy, "MASK_TOGGLE"));
        assertTrue(mk85.getHasProperty().test(proxy, "MASK_TOGGLE"));

        data.set("fiskheroes:aimed_timer", 1.0f, false);
        Power mk50Power = PowerRegistry.get(new ResourceLocation("fiskheroes", "mk50_nanites"));
        ModifierEntry bolt = mk50Power.getModifiers().stream()
                .filter(m -> m.name().equals("fiskheroes:energy_bolt")).findFirst().orElseThrow();
        assertTrue(mk50.isModifierEnabled(proxy, bolt), "energy_bolt must enable when aimed_timer >= 1");

        HeroRenderer mk50Renderer = HeroRendererRegistry.get(new ResourceLocation("fiskheroes", "iron_man_mk50"));
        RenderEntityProxy renderProxy = new RenderEntityProxy(proxy, "fiskheroes:iron_man_mk50");
        List<RenderScriptObjects.EffectDrawCall> calls = mk50Renderer.renderEffects(renderProxy, "CHESTPLATE", false);
        assertTrue(calls.stream().anyMatch(c -> "fiskheroes:lines".equals(c.type()) && c.shape() != null && !c.shape().boundLines.isEmpty()),
                "MK50 cannon lines must carry boundLines");
    }

    @Test
    void repulsorProjectileUsesGoldenColor() {
        assertEquals(0xFFC462, EnergyProjectileEntity.Kind.REPULSOR.defaultColor);
    }

    @Test
    void mysterioAbilitiesAndCloakWorkCorrectly() {
        Hero mysterio = HeroRegistry.get(new ResourceLocation("fiskheroes", "mysterio"));
        assertNotNull(mysterio);
        HeroDataImpl data = new HeroDataImpl();
        data.set("fiskheroes:time_since_damaged", 20, false);
        HeroEntityProxy proxy = new HeroEntityProxy(new TestBridge(data));

        assertEquals(Boolean.TRUE, mysterio.getSuppliedFunctions().get("canAim").invoke(proxy));
        assertFalse(mysterio.isKeyBindEnabled(proxy, "ENERGY_PROJECTION"));

        data.set("fiskheroes:aiming", true, false);
        data.set("fiskheroes:aiming_timer", 1.0f, false);
        data.set("fiskheroes:aimed_timer", 1.0f, false);
        assertTrue(mysterio.isKeyBindEnabled(proxy, "ENERGY_PROJECTION"));

        Power dronePower = PowerRegistry.get(new ResourceLocation("fiskheroes", "drone_illusions"));
        ModifierEntry projEntry = dronePower.getModifiers().stream()
                .filter(m -> m.name().equals("fiskheroes:energy_projection")).findFirst().orElseThrow();
        CombatModifiers.ENERGY_PROJECTION.tick(null, mysterio, projEntry, data);
        assertTrue(data.getBoolean(EnergyProjectionModifier.KEY_ACTIVE),
                "Paired AIM+ENERGY_PROJECTION must activate automatically once aimed_timer >= 1");

        ModifierEntry spellEntry = dronePower.getModifiers().stream()
                .filter(m -> m.name().equals("fiskheroes:spellcasting")).findFirst().orElseThrow();
        assertTrue(com.fiskmods.heroes.common.spell.Spells.list(spellEntry).stream()
                .anyMatch(spell -> spell.type().id().equals("fiskheroes:drones") && spell.sequence().equals("dwasdsa")));
        assertTrue(com.fiskmods.heroes.common.spell.Spells.list(spellEntry).stream()
                .anyMatch(spell -> spell.type().id().equals("fiskheroes:duplication") && spell.sequence().equals("ddaas")));
        assertTrue(com.fiskmods.heroes.common.spell.Spells.list(spellEntry).stream()
                .anyMatch(spell -> spell.type().id().equals("fiskheroes:blindness") && spell.sequence().equals("ssda")));

        HeroRenderer mysterioRenderer = HeroRendererRegistry.get(new ResourceLocation("fiskheroes", "mysterio"));
        assertNotNull(mysterioRenderer);
        RenderEntityProxy renderProxy = new RenderEntityProxy(proxy, "fiskheroes:mysterio");
        List<RenderScriptObjects.EffectDrawCall> calls = mysterioRenderer.renderEffects(renderProxy, "CHESTPLATE", false);
        assertTrue(calls.stream().anyMatch(c -> "fiskheroes:cape".equals(c.type())
                && Math.abs(c.width() - 16.0) < 1e-4
                && "cape".equals(c.baseTextureKey())
                && "cape_lights".equals(c.lightsTextureKey())),
                "Mysterio cloak must have width=16 and cape_lights texture");

        MeshDefinition capeMesh = RenderAssetsRegistry.getMesh("fiskheroes:cape_default.mesh.json");
        MeshDefinition.EvaluatedGrid grid = capeMesh.evaluate(renderProxy, Map.of("flare", 0.2, "flutter", 0.1, "wind", 1.0), 16, 24);
        assertEquals(16, grid.cols());
        assertEquals(24, grid.rows());
        assertTrue(Math.abs(grid.vertices()[24][16].vertY) <= 2.0, "Evaluated cape vertices must be in meters (~1.5 blocks), not pixels");
    }

    private record TestBridge(IHeroData data) implements IEntityBridge {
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
