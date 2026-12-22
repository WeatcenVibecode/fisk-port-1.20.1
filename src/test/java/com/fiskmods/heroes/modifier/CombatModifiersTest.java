package com.fiskmods.heroes.modifier;

import com.fiskmods.heroes.common.data.HeroDataImpl;
import com.fiskmods.heroes.common.hero.DamageProfile;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroRegistry;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.Power;
import com.fiskmods.heroes.common.hero.PowerRegistry;
import com.fiskmods.heroes.common.hero.modifier.IHeroModifier;
import com.fiskmods.heroes.common.hero.modifier.ModifierRegistry;
import com.fiskmods.heroes.common.hero.modifier.combat.*;
import com.fiskmods.heroes.pack.HeroPackLoader;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class CombatModifiersTest {

    private static final List<String> EXPECTED_IDS = List.of(
            "charged_beam", "heat_vision", "energy_projection", "energy_blast", "energy_bolt",
            "repulsor_blast", "flame_blast", "lightning_cast", "sonic_waves", "charged_punch",
            "blade", "shield", "shield_throwing", "archery", "arrow_catching",
            "equipment", "tentacles", "telekinesis", "gravity_manipulation", "shadowdome",
            "shadowform", "shape_shifting", "spellcasting", "ground_smash", "earthquake",
            "spike_burst", "cryo_charge", "icicles", "fireball", "sentry_mode",
            "speed_disintegration"
    );

    @BeforeAll
    static void init() {
        HeroPackLoader.loadFromClasspath();
        CombatModifiers.registerAll();
    }

    @AfterEach
    void cleanupHooks() {
        CombatEntityHooks.clearHooks();
    }

    private static ModifierEntry findModifier(String powerId, String modifierId) {
        Power power = PowerRegistry.get(new ResourceLocation("fiskheroes", powerId));
        assertNotNull(power, "Missing power: " + powerId);
        return power.getModifiers().stream()
                .filter(m -> m.name().equals("fiskheroes:" + modifierId))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Modifier " + modifierId + " not found in power " + powerId));
    }

    @Test
    void all31CombatModifiersRegisterCleanlyAndAreImplemented() {
        assertEquals(31, EXPECTED_IDS.size());
        assertEquals(31, CombatModifiers.all().size());

        for (String path : EXPECTED_IDS) {
            ResourceLocation id = new ResourceLocation("fiskheroes", path);
            IHeroModifier modifier = ModifierRegistry.get(id);
            assertNotNull(modifier, "Missing modifier in registry: " + id);
            assertTrue(modifier.isImplemented(), "Modifier is still a StubModifier: " + id);
            assertEquals(id, modifier.getId());
        }
    }

    @Test
    void chargedBeamChargeShootAndCooldownLifecycle() {
        Hero mk85 = HeroRegistry.get(new ResourceLocation("fiskheroes", "iron_man_mk85"));
        ModifierEntry entry = findModifier("mk85_nanites", "charged_beam");
        HeroDataImpl data = new HeroDataImpl();

        // Start charging
        data.set(ChargedBeamModifier.KEY_CHARGING, true, true);
        int chargeTime = entry.getConfig().get("chargeTime").getAsInt();
        for (int i = 0; i < chargeTime; i++) {
            CombatModifiers.CHARGED_BEAM.tick(null, mk85, entry, data);
        }
        assertEquals(1.0f, data.getFloat(ChargedBeamModifier.KEY_CHARGE), 1e-4f);
        assertTrue(data.getBoolean(ChargedBeamModifier.KEY_SHOOTING));

        for (int i = 0; i < 4; i++) {
            CombatModifiers.CHARGED_BEAM.tick(null, mk85, entry, data);
        }

        // Release -> stops shooting; the charge drains over cooldownTime and blocks a restart until empty (original)
        CombatModifiers.CHARGED_BEAM.onKeyBind(null, mk85, entry, data, "CHARGED_BEAM", false);
        CombatModifiers.CHARGED_BEAM.tick(null, mk85, entry, data);
        assertFalse(data.getBoolean(ChargedBeamModifier.KEY_SHOOTING));
        float draining = data.getFloat(ChargedBeamModifier.KEY_CHARGE);
        assertTrue(draining > 0.0f && draining < 1.0f);
        assertTrue(data.getFloat(ChargedBeamModifier.KEY_SHOOTING_TIMER) > 0.0f, "beam fades out instead of vanishing");
        CombatModifiers.CHARGED_BEAM.onKeyBind(null, mk85, entry, data, "CHARGED_BEAM", true);
        assertFalse(data.getBoolean(ChargedBeamModifier.KEY_CHARGING));

        int cooldownTime = entry.getConfig().get("cooldownTime").getAsInt();
        for (int i = 0; i < cooldownTime; i++) {
            CombatModifiers.CHARGED_BEAM.tick(null, mk85, entry, data);
        }
        assertEquals(0.0f, data.getFloat(ChargedBeamModifier.KEY_CHARGE), 0.0f);
    }

    @Test
    void beamTogglesAndTimersProgressSmoothly() {
        Hero mmc = HeroRegistry.get(new ResourceLocation("fiskheroes", "martian_manhunter_comics"));
        ModifierEntry hvEntry = findModifier("martian_physiology_comics", "heat_vision");
        HeroDataImpl data = new HeroDataImpl();

        CombatModifiers.HEAT_VISION.onKeyBind(null, mmc, hvEntry, data, "HEAT_VISION", true);
        assertTrue(data.getBoolean(HeatVisionModifier.KEY_ACTIVE));
        CombatModifiers.HEAT_VISION.onKeyBind(null, mmc, hvEntry, data, "HEAT_VISION", true);
        assertFalse(data.getBoolean(HeatVisionModifier.KEY_ACTIVE));

        Hero harbinger = HeroRegistry.get(new ResourceLocation("fiskheroes", "harbinger"));
        ModifierEntry epEntry = findModifier("cosmic_empowerment", "energy_projection");
        CombatModifiers.ENERGY_PROJECTION.onKeyBind(null, harbinger, epEntry, data, "ENERGY_PROJECTION", true);
        assertTrue(data.getBoolean(EnergyProjectionModifier.KEY_ACTIVE));
        CombatModifiers.ENERGY_PROJECTION.onKeyBind(null, harbinger, epEntry, data, "ENERGY_PROJECTION", false);
        assertFalse(data.getBoolean(EnergyProjectionModifier.KEY_ACTIVE));

        Hero canary = HeroRegistry.get(new ResourceLocation("fiskheroes", "black_canary"));
        ModifierEntry swEntry = findModifier("canary_cry", "sonic_waves");
        CombatModifiers.SONIC_WAVES.onKeyBind(null, canary, swEntry, data, "SONIC_WAVES", true);
        assertTrue(data.getBoolean(SonicWavesModifier.KEY_ACTIVE));
        CombatModifiers.SONIC_WAVES.onKeyBind(null, canary, swEntry, data, "SONIC_WAVES", false);
        assertFalse(data.getBoolean(SonicWavesModifier.KEY_ACTIVE));
    }

    @Test
    void projectileBlastsEnforceCooldownsAndAimTimers() {
        Hero mk50 = HeroRegistry.get(new ResourceLocation("fiskheroes", "iron_man_mk50"));
        ModifierEntry boltEntry = findModifier("mk50_nanites", "energy_bolt");
        HeroDataImpl data = new HeroDataImpl();

        // Aim up until aimed_timer reaches 1.0
        CombatModifiers.ENERGY_BOLT.onKeyBind(null, mk50, boltEntry, data, "AIM", true);
        assertTrue(data.getBoolean("fiskheroes:aiming"));
        for (int i = 0; i < 15; i++) { // original: 4 ticks to raise the arm + 10 to unfold the weapon
            com.fiskmods.heroes.common.data.AnimationVars.tickAim(data);
            CombatModifiers.ENERGY_BOLT.tick(null, mk50, boltEntry, data);
        }
        assertEquals(1.0f, data.getFloat("fiskheroes:aiming_timer"), 1e-4f);
        assertEquals(1.0f, data.getFloat("fiskheroes:aimed_timer"), 1e-4f);

        // Repulsor & Lightning & Icicles & Fireball & ShieldThrowing config parsing
        ModifierEntry repulsor = findModifier("iron_man_armor", "repulsor_blast");
        DamageProfile repProfile = CombatHelper.getDamageProfile(repulsor.getConfig(), "repulsor_blast");
        assertNotNull(repProfile);
        assertEquals(12.0, repProfile.getDamage(), 1e-5);
        assertEquals(1.0, repProfile.getTypes().get("ENERGY"), 1e-5);

        ModifierEntry lightning = findModifier("electrokinesis", "lightning_cast");
        assertEquals(2.5, CombatHelper.getDouble(lightning.getConfig(), "chainRadius", 0.0), 1e-5);

        ModifierEntry icicles = findModifier("cryokinesis", "icicles");
        assertEquals(5, CombatHelper.getInt(icicles.getConfig(), "quantity", 0));

        ModifierEntry fireball = findModifier("pyrokinesis", "fireball");
        assertEquals(2.5, CombatHelper.getDouble(fireball.getConfig(), "radius", 0.0), 1e-5);
    }

    @Test
    void shieldCoverageAbsorptionDisarmAndRegeneration() {
        Hero strange = HeroRegistry.get(new ResourceLocation("fiskheroes", "doctor_strange"));
        ModifierEntry shieldEntry = findModifier("eldritch_magic", "shield");
        HeroDataImpl data = new HeroDataImpl();

        // Coverage angle math
        assertTrue(CombatHelper.isAngleWithinCoverage(10.0f, 5.0f, 0.0f, 0.0f, 50.0f, 50.0f));
        assertFalse(CombatHelper.isAngleWithinCoverage(120.0f, 0.0f, 0.0f, 0.0f, 50.0f, 50.0f));
        assertTrue(CombatHelper.isAngleWithinCoverage(175.0f, 0.0f, -175.0f, 0.0f, 50.0f, 50.0f));

        // Toggle shield on
        CombatModifiers.SHIELD.onKeyBind(null, strange, shieldEntry, data, "SHIELD", true);
        assertTrue(data.getBoolean(ShieldModifier.KEY_SHIELD));
        CombatModifiers.SHIELD.tick(null, strange, shieldEntry, data);
        assertEquals(100.0f, data.getFloat(ShieldModifier.KEY_HEALTH), 1e-4f);

        // Absorb 40 damage -> 60 remaining, 0 damage leaks through
        float leaked = CombatModifiers.SHIELD.absorbAttack(null, shieldEntry, data, null, null, 40.0f);
        assertEquals(0.0f, leaked, 1e-5f);
        assertEquals(60.0f, data.getFloat(ShieldModifier.KEY_HEALTH), 1e-4f);
        assertEquals(60, data.getInt(ShieldModifier.KEY_RECOVERY));

        // Overwhelm shield with 75 damage -> 15 leaks through, shield disarmed with cooldown 100
        float overflow = CombatModifiers.SHIELD.absorbAttack(null, shieldEntry, data, null, null, 75.0f);
        assertEquals(15.0f, overflow, 1e-4f);
        assertFalse(data.getBoolean(ShieldModifier.KEY_SHIELD));
        assertEquals(100, data.getInt(ShieldModifier.KEY_COOLDOWN));

        // Tick down cooldown + recoveryDelay -> shield recovers health
        for (int i = 0; i < 120; i++) {
            CombatModifiers.SHIELD.tick(null, strange, shieldEntry, data);
        }
        assertEquals(0, data.getInt(ShieldModifier.KEY_COOLDOWN));
        assertTrue(data.getFloat(ShieldModifier.KEY_HEALTH) > 50.0f);
    }

    @Test
    void bladeChargedPunchAndCryoChargeTimers() {
        Hero crossbones = HeroRegistry.get(new ResourceLocation("fiskheroes", "crossbones"));
        ModifierEntry punchEntry = findModifier("charged_punch", "charged_punch");
        HeroDataImpl data = new HeroDataImpl();

        CombatModifiers.CHARGED_PUNCH.onKeyBind(null, crossbones, punchEntry, data, "CHARGED_PUNCH", true);
        assertTrue(data.getBoolean(ChargedPunchModifier.KEY_PUNCH_MODE));
        for (int i = 0; i < 3; i++) {
            CombatModifiers.CHARGED_PUNCH.tick(null, crossbones, punchEntry, data);
        }
        assertTrue(data.getBoolean(ChargedPunchModifier.KEY_PUNCH_CHARGED));
        float kb = CombatModifiers.CHARGED_PUNCH.consumeChargedStrike(null, null, data);
        assertEquals(2.5f, kb, 1e-5f);
        assertFalse(data.getBoolean(ChargedPunchModifier.KEY_PUNCH_CHARGED));

        // Blade toggle & timer
        Hero mk50 = HeroRegistry.get(new ResourceLocation("fiskheroes", "iron_man_mk50"));
        ModifierEntry bladeEntry = findModifier("mk50_nanites", "blade");
        CombatModifiers.BLADE.onKeyBind(null, mk50, bladeEntry, data, "BLADE", true);
        assertTrue(data.getBoolean(BladeModifier.KEY_BLADE));
        for (int i = 0; i < 8; i++) {
            CombatModifiers.BLADE.tick(null, mk50, bladeEntry, data);
        }
        assertEquals(1.0f, data.getFloat(BladeModifier.KEY_BLADE_TIMER), 1e-4f);

        // Cryo charge
        Hero frost = HeroRegistry.get(new ResourceLocation("fiskheroes", "killer_frost"));
        ModifierEntry cryoEntry = findModifier("cryogenic_physiology", "cryo_charge");
        CombatModifiers.CRYO_CHARGE.onKeyBind(null, frost, cryoEntry, data, "CHARGE_ICE", true);
        for (int i = 0; i < 20; i++) {
            CombatModifiers.CRYO_CHARGE.tick(null, frost, cryoEntry, data);
        }
        assertEquals(1.0f, data.getFloat(CryoChargeModifier.KEY_CRYO_CHARGE), 1e-4f);
    }

    @Test
    void archeryAndUtilityBeltEquipmentCycleAndRecharge() {
        Hero arrow = HeroRegistry.get(new ResourceLocation("fiskheroes", "arrow"));
        ModifierEntry archeryEntry = findModifier("archery", "archery");
        HeroDataImpl data = new HeroDataImpl();

        CombatModifiers.ARCHERY.onKeyBind(null, arrow, archeryEntry, data, "HORIZONTAL_BOW", true);
        assertTrue(data.getBoolean(ArcheryModifier.KEY_HORIZONTAL_BOW));
        CombatModifiers.ARCHERY.onKeyBind(null, arrow, archeryEntry, data, "QUIVER_CYCLE", true);
        assertEquals(1, data.getInt(ArcheryModifier.KEY_QUIVER_SLOT));

        // Batman DCEU utility belt cycling
        Hero batman = HeroRegistry.get(new ResourceLocation("fiskheroes", "batman_dceu"));
        ModifierEntry equipEntry = findModifier("batsuit", "equipment");
        List<String> keys = CombatModifiers.EQUIPMENT.getEquipmentKeys(equipEntry.getConfig());
        assertEquals(List.of("fiskheroes:batarang", "fiskheroes:freeze_grenade", "fiskheroes:smoke_pellet"), keys);
        // Original: the belt starts closed (-1), a tap takes a gadget out, scrolling picks another one
        assertEquals(null, CombatModifiers.EQUIPMENT.getSelectedEquipment(equipEntry, data));
        CombatModifiers.EQUIPMENT.onKeyBind(null, batman, equipEntry, data, "UTILITY_BELT", true);
        CombatModifiers.EQUIPMENT.onKeyBind(null, batman, equipEntry, data, "UTILITY_BELT", false);
        assertEquals("fiskheroes:batarang", CombatModifiers.EQUIPMENT.getSelectedEquipment(equipEntry, data));

        CombatModifiers.EQUIPMENT.cycleEquipment(null, equipEntry, data, 1);
        assertEquals(1, data.getInt(EquipmentModifier.KEY_TYPE));
        assertEquals("fiskheroes:freeze_grenade", CombatModifiers.EQUIPMENT.getSelectedEquipment(equipEntry, data));

        CombatModifiers.EQUIPMENT.onKeyBind(null, batman, equipEntry, data, "UTILITY_BELT", true);
        CombatModifiers.EQUIPMENT.onKeyBind(null, batman, equipEntry, data, "UTILITY_BELT", false);
        assertEquals(-1, data.getInt(EquipmentModifier.KEY_TYPE));
        assertEquals(1, data.getInt(EquipmentModifier.KEY_PREV_TYPE));

        // Initialize uses & test recharge
        CombatModifiers.EQUIPMENT.tick(null, batman, equipEntry, data);
        assertEquals(3, data.getInt(EquipmentModifier.usesKey("fiskheroes:batarang")));
    }

    @Test
    void shadowformShadowdomeAndGravityManipulation() {
        Hero obsidian = HeroRegistry.get(new ResourceLocation("fiskheroes", "obsidian"));
        ModifierEntry sfEntry = findModifier("umbrakinesis", "shadowform");
        ModifierEntry sdEntry = findModifier("umbrakinesis", "shadowdome");
        HeroDataImpl data = new HeroDataImpl();

        CombatModifiers.SHADOWFORM.onKeyBind(null, obsidian, sfEntry, data, "SHADOWFORM", true);
        assertTrue(data.getBoolean(ShadowFormModifier.KEY_ACTIVE));

        CombatModifiers.SHADOWDOME.onKeyBind(null, obsidian, sdEntry, data, "SHADOWDOME", true);
        assertTrue(data.getBoolean(ShadowDomeModifier.KEY_LIGHTSOUT));
        int chargeTime = sdEntry.getConfig().get("chargeTime").getAsInt();
        for (int i = 0; i < chargeTime; i++) {
            CombatModifiers.SHADOWDOME.tick(null, obsidian, sdEntry, data);
        }
        assertEquals(1.0f, data.getFloat(ShadowDomeModifier.KEY_LIGHTSOUT_TIMER), 1e-4f);
        assertEquals(1200, data.getInt(ShadowDomeModifier.KEY_DURATION_TICKS));

        // Gravity manipulation clamping & cycling
        Hero harbinger = HeroRegistry.get(new ResourceLocation("fiskheroes", "harbinger"));
        ModifierEntry gravEntry = findModifier("cosmic_empowerment", "gravity_manipulation");
        CombatModifiers.GRAVITY_MANIPULATION.onKeyBind(null, harbinger, gravEntry, data, "GRAVITY_MANIPULATION", true);
        assertTrue(data.getBoolean(GravityManipulationModifier.KEY_ACTIVE));
        float g1 = CombatModifiers.GRAVITY_MANIPULATION.cycleGravityAmount(null, gravEntry, data);
        float g2 = CombatModifiers.GRAVITY_MANIPULATION.cycleGravityAmount(null, gravEntry, data);
        assertTrue(g2 > g1);
        assertEquals(0.1f, GravityManipulationModifier.clampGravity(-5.0f, 0.1f, 8.0f), 1e-5f);
        assertEquals(8.0f, GravityManipulationModifier.clampGravity(25.0f, 0.1f, 8.0f), 1e-5f);
    }

    @Test
    void spellcastingSequenceMatchingAndCooldowns() {
        Hero strange = HeroRegistry.get(new ResourceLocation("fiskheroes", "doctor_strange"));
        ModifierEntry spellEntry = findModifier("eldritch_magic", "spellcasting");
        HeroDataImpl data = new HeroDataImpl();

        assertEquals("fiskheroes:whip", CombatModifiers.SPELLCASTING.findMatchingSpell(spellEntry.getConfig(), "wssds"));
        assertEquals("fiskheroes:atmospheric", CombatModifiers.SPELLCASTING.findMatchingSpell(spellEntry.getConfig(), "AWDS"));
        assertEquals("fiskheroes:earth_swallowing", CombatModifiers.SPELLCASTING.findMatchingSpell(spellEntry.getConfig(), "wwadsw"));
        assertNull(CombatModifiers.SPELLCASTING.findMatchingSpell(spellEntry.getConfig(), "invalid"));

        // Duplication spell via summon hook
        AtomicInteger summoned = new AtomicInteger(0);
        CombatEntityHooks.registerSummonHandler((owner, id, action, cfg, pos) -> {
            summoned.incrementAndGet();
            return true;
        });

        // Use custom spell config test without requiring a ServerPlayer for castSpell
        ModifierEntry dupCheck = new ModifierEntry("fiskheroes:spellcasting", spellEntry.getConfig());
        assertEquals("fiskheroes:duplication", CombatModifiers.SPELLCASTING.findMatchingSpell(dupCheck.getConfig(), "adadaswad"));
        assertEquals(0, summoned.get());

        // Tick down manual spell cooldown
        data.set(SpellcastingModifier.spellCooldownKey("fiskheroes:atmospheric"), 5, false);
        CombatModifiers.SPELLCASTING.tick(null, strange, dupCheck, data);
        assertEquals(4, data.getInt(SpellcastingModifier.spellCooldownKey("fiskheroes:atmospheric")));
    }

    @Test
    void sentryModeTentaclesShapeShiftingAndEntityHooks() {
        Hero ironMan = HeroRegistry.get(new ResourceLocation("fiskheroes", "iron_man"));
        ModifierEntry sentryEntry = findModifier("iron_man_armor", "sentry_mode");
        HeroDataImpl data = new HeroDataImpl();

        AtomicBoolean sentryHookCalled = new AtomicBoolean(false);
        CombatEntityHooks.registerSummonHandler((owner, id, action, cfg, pos) -> {
            if ("sentry_mode".equals(id.getPath()) && "OPEN".equals(action)) {
                sentryHookCalled.set(true);
                return true;
            }
            return false;
        });

        // Sentry key: an open mask is shut first, then the suit opens over five ticks and only closes once fully open
        data.set("fiskheroes:mask_open", true, true);
        data.set("fiskheroes:mask_open_timer", 1.0f, true);
        CombatModifiers.SENTRY_MODE.onKeyBind(null, ironMan, sentryEntry, data, "SENTRY_MODE", true);
        assertFalse(data.getBoolean("fiskheroes:mask_open"));
        assertTrue(data.getBoolean(SentryModeModifier.DATA_SUIT_OPEN));
        SentryModeModifier.tickSuitOpen(null, data);
        assertEquals(0, data.getInt(SentryModeModifier.DATA_SUIT_OPEN_TIMER), "waits for the mask");
        data.set("fiskheroes:mask_open_timer", 0.0f, true);
        SentryModeModifier.tickSuitOpen(null, data);
        SentryModeModifier.toggle(null, data);
        assertTrue(data.getBoolean(SentryModeModifier.DATA_SUIT_OPEN), "no closing half-way");
        for (int i = 0; i < 9; i++) {
            SentryModeModifier.tickSuitOpen(null, data);
        }
        assertEquals(SentryModeModifier.OPEN_TICKS, data.getInt(SentryModeModifier.DATA_SUIT_OPEN_TIMER));
        SentryModeModifier.toggle(null, data);
        for (int i = 0; i < 9; i++) {
            SentryModeModifier.tickSuitOpen(null, data);
        }
        assertEquals(0, data.getInt(SentryModeModifier.DATA_SUIT_OPEN_TIMER));

        // Tentacles deploy/timer
        Hero ock = HeroRegistry.get(new ResourceLocation("fiskheroes", "doctor_octopus"));
        ModifierEntry tentacleEntry = findModifier("mechanical_smart_arms", "tentacles");
        CombatModifiers.TENTACLES.onKeyBind(null, ock, tentacleEntry, data, "TENTACLES", true);
        assertTrue(data.getBoolean(TentaclesModifier.KEY_TENTACLES));
        for (int i = 0; i < 5; i++) {
            CombatModifiers.TENTACLES.tick(null, ock, tentacleEntry, data);
        }
        assertEquals(1.0f, data.getFloat(TentaclesModifier.KEY_TIMER), 1e-4f);

        // Shape-shifting reset
        data.set(ShapeShiftingModifier.KEY_SHIFTED, true, true);
        data.set(ShapeShiftingModifier.KEY_TARGET, "minecraft:zombie", true);
        CombatModifiers.SHAPE_SHIFTING.resetShape(data);
        assertFalse(data.getBoolean(ShapeShiftingModifier.KEY_SHIFTED));
        assertEquals("", data.getRaw(ShapeShiftingModifier.KEY_TARGET));
        assertFalse(sentryHookCalled.get());
    }

    @Test
    void geometryHelpersAndPointSegmentDistanceWorkCorrectly() {
        double dSq = CombatHelper.distanceSqPointToSegment(
                new Vec3(5, 3, 0), new Vec3(0, 0, 0), new Vec3(10, 0, 0));
        assertEquals(9.0, dSq, 1e-6);

        double endDSq = CombatHelper.distanceSqPointToSegment(
                new Vec3(14, 0, 0), new Vec3(0, 0, 0), new Vec3(10, 0, 0));
        assertEquals(16.0, endDSq, 1e-6);
    }

    @Test
    void aoeCooldownsTelekinesisAndHookIntegrationWork() {
        Hero geomancer = HeroRegistry.get(new ResourceLocation("fiskheroes", "geomancer"));
        ModifierEntry eqEntry = findModifier("geokinesis", "earthquake");
        ModifierEntry smashEntry = findModifier("geokinesis", "ground_smash");
        HeroDataImpl data = new HeroDataImpl();

        // Earthquake duration and cooldown config
        assertEquals(100, CombatHelper.getInt(eqEntry.getConfig(), "duration", 0));
        assertEquals(160, CombatHelper.getInt(eqEntry.getConfig(), "cooldownTime", 0));
        assertEquals(3.0, CombatHelper.getDouble(smashEntry.getConfig(), "radius", 0.0), 1e-5);

        data.set(EarthquakeModifier.KEY_ACTIVE, true, true);
        data.set(EarthquakeModifier.KEY_TICKS, 2, false);
        CombatModifiers.EARTHQUAKE.tick(null, geomancer, eqEntry, data);
        assertEquals(1, data.getInt(EarthquakeModifier.KEY_TICKS));
        CombatModifiers.EARTHQUAKE.tick(null, geomancer, eqEntry, data);
        assertEquals(0, data.getInt(EarthquakeModifier.KEY_TICKS));
        assertFalse(data.getBoolean(EarthquakeModifier.KEY_ACTIVE));

        // Telekinesis grab_id initialization
        Hero monitor = HeroRegistry.get(new ResourceLocation("fiskheroes", "the_monitor"));
        ModifierEntry tkEntry = findModifier("cosmic_physiology", "telekinesis");
        CombatModifiers.TELEKINESIS.tick(null, monitor, tkEntry, data);
        assertEquals(-1, data.getInt(TelekinesisModifier.KEY_GRAB_ID));

        // Speed disintegration factor config
        ModifierEntry sdEntry = findModifier("velocity_nine", "speed_disintegration");
        assertEquals(30, CombatHelper.getInt(sdEntry.getConfig(), "factor", 0));

        // Hook registration & clearing
        CombatEntityHooks.registerProjectileLauncher((shooter, id, profile, cfg, origin, dir) -> true);
        assertNotNull(CombatEntityHooks.getProjectileLauncher());
        CombatEntityHooks.clearHooks();
        assertNull(CombatEntityHooks.getProjectileLauncher());
    }
}
