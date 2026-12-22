package com.fiskmods.heroes;

import com.fiskmods.heroes.client.ClientSpellMenuHandler;
import com.fiskmods.heroes.client.model.BeamModelDefinition;
import com.fiskmods.heroes.client.model.RenderAssetsRegistry;
import com.fiskmods.heroes.client.model.ShapeModelDefinition;
import com.fiskmods.heroes.client.pack.RenderPackLoader;
import com.fiskmods.heroes.common.data.HeroDataImpl;
import com.fiskmods.heroes.common.data.HeroDataManagerProxy;
import com.fiskmods.heroes.common.data.HeroEntityProxy;
import com.fiskmods.heroes.common.data.IEntityBridge;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroRegistry;
import com.fiskmods.heroes.common.hero.modifier.combat.CombatModifiers;
import com.fiskmods.heroes.common.hero.modifier.movement.MovementModifiers;
import com.fiskmods.heroes.pack.HeroPackLoader;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Regression tests covering the 4 bugs reported in VISUAL_REPORT.md (Iteration 2):
 * 1) HeroDataManagerProxy.incrementData Rhino overload resolution across all 67 hero tickHandlers;
 * 2) BeamModelDefinition.hasCore and ShapeModelDefinition LINES/CIRCLES parsing;
 * 3) ClientSpellMenuHandler.isMenuOpen(IHeroData) synced menu visibility + Mysterio spells.
 */
public class VisualReportFixesTest {

    @BeforeAll
    static void loadAllPacks() {
        HeroPackLoader.LoadReport heroReport = HeroPackLoader.loadFromClasspath();
        assertFalse(heroReport.hasErrors(), () -> "HeroPackLoader errors: " + heroReport.errors());
        RenderPackLoader.LoadReport renderReport = RenderPackLoader.loadFromClasspath();
        assertFalse(renderReport.hasErrors(), () -> "RenderPackLoader errors: " + renderReport.errors());
        MovementModifiers.registerAll();
        CombatModifiers.registerAll();
    }

    @Test
    void testAll67HeroTickHandlersRunCleanlyWithoutEvaluatorException() {
        assertEquals(73, HeroRegistry.size(), "Expected the 67 heroes and 6 FiskTag classes");
        HeroDataManagerProxy managerProxy = new HeroDataManagerProxy();
        List<String> failures = new ArrayList<>();

        for (Hero hero : HeroRegistry.getAll()) {
            Hero.TickHandler tickHandler = hero.getTickHandler();
            if (tickHandler == null) {
                continue;
            }

            // Pass 1: completely empty HeroDataImpl (getData returns 0 -> checks JS numeric condition bug)
            try {
                IHeroData emptyData = new HeroDataImpl();
                HeroEntityProxy emptyProxy = new HeroEntityProxy(new AuditEntityBridge(emptyData, false));
                tickHandler.tick(emptyProxy, managerProxy);
            } catch (Exception e) {
                failures.add(hero.getId() + " [empty]: " + e.getMessage());
            }

            // Pass 2: populated flying/nanite/boost/sprinting state (exercises super_boost & branch paths)
            try {
                IHeroData activeData = new HeroDataImpl();
                activeData.set("fiskheroes:flying", true, false);
                activeData.set("fiskheroes:dyn/nanites", true, false);
                activeData.set("fiskheroes:dyn/nanite_timer", 1.0f, false);
                activeData.set("fiskheroes:dyn/flight_super_boost", 2, false);
                activeData.set("fiskheroes:beam_charging", true, false);
                activeData.set("fiskheroes:size_state", 1, false);
                activeData.set("fiskheroes:speeding", true, false);
                activeData.set("fiskheroes:speed", 3, false);
                activeData.set("fiskheroes:speed_sprinting", true, false);
                HeroEntityProxy activeProxy = new HeroEntityProxy(new AuditEntityBridge(activeData, true));
                tickHandler.tick(activeProxy, managerProxy);
            } catch (Exception e) {
                failures.add(hero.getId() + " [active]: " + e.getMessage());
            }
        }

        assertTrue(failures.isEmpty(), () -> "Hero tickHandler failures: " + String.join("; ", failures));
    }

    @Test
    void testHeroDataManagerProxyIncrementDataOverloadsAndTruthiness() {
        IHeroData data = new HeroDataImpl();
        HeroEntityProxy proxy = new HeroEntityProxy(new AuditEntityBridge(data, false));
        HeroDataManagerProxy mgr = new HeroDataManagerProxy();

        // 4-arg with numeric truthiness (1 -> true, 0 -> false)
        mgr.incrementData(proxy, "fiskheroes:test_num", 2.0, 1);
        assertEquals(0.5f, data.getFloat("fiskheroes:test_num"), 1e-5f);
        mgr.incrementData(proxy, "fiskheroes:test_num", 4.0, 0);
        assertEquals(0.25f, data.getFloat("fiskheroes:test_num"), 1e-5f);

        // 5-arg (ticksUp, ticksDown, cond)
        mgr.incrementData(proxy, "fiskheroes:test_asym", 2.0, 10.0, true);
        assertEquals(0.5f, data.getFloat("fiskheroes:test_asym"), 1e-5f);
        mgr.incrementData(proxy, "fiskheroes:test_asym", 2.0, 10.0, false);
        assertEquals(0.4f, data.getFloat("fiskheroes:test_asym"), 1e-5f);

        // 5-arg (ticks, condUp, condDown) holding value when both are false
        mgr.incrementData(proxy, "fiskheroes:test_hold", 4.0, true, false);
        assertEquals(0.25f, data.getFloat("fiskheroes:test_hold"), 1e-5f);
        mgr.incrementData(proxy, "fiskheroes:test_hold", 4.0, Boolean.FALSE, false);
        assertEquals(0.25f, data.getFloat("fiskheroes:test_hold"), 1e-5f);

        // 6-arg (ticksUp, ticksDown, condUp, condDown) as in super_boost_with_cooldown.js
        mgr.incrementData(proxy, "fiskheroes:test_6arg", 2.0, 4.0, 1, 0);
        assertEquals(0.5f, data.getFloat("fiskheroes:test_6arg"), 1e-5f);
        mgr.incrementData(proxy, "fiskheroes:test_6arg", 2.0, 4.0, 0, 0);
        assertEquals(0.5f, data.getFloat("fiskheroes:test_6arg"), 1e-5f);
        mgr.incrementData(proxy, "fiskheroes:test_6arg", 2.0, 4.0, 0, 1);
        assertEquals(0.25f, data.getFloat("fiskheroes:test_6arg"), 1e-5f);

        // setInterpolatedData compatibility alias
        mgr.setInterpolatedData(proxy, "fiskheroes:test_interp", 0.75f);
        assertEquals(0.75f, data.getFloat("fiskheroes:test_interp"), 1e-5f);
    }

    @Test
    void testBeamHasCoreAndMysterioShapeDefinitions() {
        BeamModelDefinition mysterioBeam = RenderAssetsRegistry.getBeam("fiskheroes:mysterio_beam");
        assertNotNull(mysterioBeam, "Missing mysterio_beam");
        assertFalse(mysterioBeam.getAspects().isEmpty());
        assertFalse(mysterioBeam.getAspects().get(0).hasCore(),
                "mysterio_beam has core=null so hasCore must be false");

        BeamModelDefinition chargedBeam = RenderAssetsRegistry.getBeam("fiskheroes:charged_beam");
        assertNotNull(chargedBeam, "Missing charged_beam");
        assertFalse(chargedBeam.getAspects().isEmpty());
        assertTrue(chargedBeam.getAspects().get(0).hasCore(),
                "charged_beam defines a core object so hasCore must be true");

        ShapeModelDefinition mysterioEye = RenderAssetsRegistry.getShape("fiskheroes:mysterio_eye");
        assertNotNull(mysterioEye, "Missing mysterio_eye shape");
        assertEquals("LINES", mysterioEye.getDataFormat());
        assertFalse(mysterioEye.getShapes().isEmpty());
        assertTrue(mysterioEye.getShapes().get(0).points().length >= 27,
                "mysterio_eye LINES data should retain all 27+ coordinate floats");

        ShapeModelDefinition mysterioGlyph2 = RenderAssetsRegistry.getShape("fiskheroes:mysterio_glyph2");
        assertNotNull(mysterioGlyph2, "Missing mysterio_glyph2 shape");
        assertEquals("CIRCLES", mysterioGlyph2.getDataFormat());
        assertEquals(4, mysterioGlyph2.getShapes().size(), "mysterio_glyph2 should parse 4 circle rings");
    }

    @Test
    void testSpellMenuReadsSyncedHeroDataAndListsMysterioSpells() {
        ClientSpellMenuHandler.reset();
        IHeroData data = new HeroDataImpl();
        assertFalse(ClientSpellMenuHandler.isMenuOpen(data));

        data.set("fiskheroes:spell_menu", true, false);
        assertTrue(ClientSpellMenuHandler.isMenuOpen(data),
                "ClientSpellMenuHandler.isMenuOpen(data) must honor synced fiskheroes:spell_menu");

        Hero mysterio = HeroRegistry.get(new ResourceLocation("fiskheroes", "mysterio"));
        assertNotNull(mysterio, "Missing mysterio hero");
        List<ClientSpellMenuHandler.SpellInfo> spells = ClientSpellMenuHandler.getHeroSpells(mysterio);
        assertEquals(3, spells.size(), "Mysterio should expose 3 spells");
        Set<String> spellIds = spells.stream().map(ClientSpellMenuHandler.SpellInfo::id).collect(Collectors.toSet());
        assertTrue(spellIds.containsAll(List.of(
                "fiskheroes:drones",
                "fiskheroes:duplication",
                "fiskheroes:blindness"
        )), "Unexpected Mysterio spell IDs: " + spellIds);
    }

    private record AuditEntityBridge(IHeroData data, boolean sprinting) implements IEntityBridge {
        @Override public IHeroData getHeroData() { return data; }
        @Override public boolean isSprinting() { return sprinting; }
        @Override public boolean isSneaking() { return false; }
        @Override public boolean isOnGround() { return !sprinting; }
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
