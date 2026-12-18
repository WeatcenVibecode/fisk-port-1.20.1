package com.fiskmods.heroes.modifier;

import com.fiskmods.heroes.common.data.HeroDataImpl;
import com.fiskmods.heroes.common.data.HeroDataManagerProxy;
import com.fiskmods.heroes.common.data.HeroEntityProxy;
import com.fiskmods.heroes.common.data.IEntityBridge;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.HeroRegistry;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.Power;
import com.fiskmods.heroes.common.hero.PowerRegistry;
import com.fiskmods.heroes.common.hero.modifier.IHeroModifier;
import com.fiskmods.heroes.common.hero.modifier.ModifierRegistry;
import com.fiskmods.heroes.common.hero.modifier.movement.FrostWalkingModifier;
import com.fiskmods.heroes.common.hero.modifier.movement.IntangibilityModifier;
import com.fiskmods.heroes.common.hero.modifier.movement.LeapingModifier;
import com.fiskmods.heroes.common.hero.modifier.movement.MovementHelper;
import com.fiskmods.heroes.common.hero.modifier.movement.MovementModifiers;
import com.fiskmods.heroes.common.hero.modifier.movement.SizeManipulationModifier;
import com.fiskmods.heroes.common.hero.modifier.movement.SlowMotionModifier;
import com.fiskmods.heroes.common.hero.modifier.movement.TeleportationModifier;
import com.fiskmods.heroes.common.hero.modifier.movement.WallCrawlingModifier;
import com.fiskmods.heroes.common.hero.modifier.movement.WebSwingingModifier;
import com.fiskmods.heroes.common.hero.modifier.movement.WebZipModifier;
import com.fiskmods.heroes.pack.HeroPackLoader;
import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MovementModifiersTest {

    private static final List<String> MOVEMENT_IDS = List.of(
            "web_swinging",
            "web_zip",
            "wall_crawling",
            "leaping",
            "size_manipulation",
            "intangibility",
            "teleportation",
            "slow_motion",
            "frost_walking"
    );

    @BeforeAll
    static void init() {
        HeroPackLoader.loadFromClasspath();
        MovementModifiers.registerAll();
    }

    @Test
    void registerAllRegistersAllNineImplementedModifiers() {
        for (String name : MOVEMENT_IDS) {
            ResourceLocation id = new ResourceLocation("fiskheroes", name);
            IHeroModifier modifier = ModifierRegistry.get(id);
            assertNotNull(modifier, "Modifier should be registered: " + id);
            assertTrue(modifier.isImplemented(), "Modifier should be implemented: " + id);
            assertEquals(id, modifier.getId());
        }
    }

    @Test
    void webSwingingTracksStateSpringboardTimerAndPendulumPhysics() {
        Hero spidey = HeroRegistry.get(new ResourceLocation("fiskheroes", "spider_man"));
        Power webShooters = PowerRegistry.get(new ResourceLocation("fiskheroes", "web_shooters"));
        assertNotNull(spidey);
        assertNotNull(webShooters);

        ModifierEntry swingEntry = findModifier(webShooters, "fiskheroes:web_swinging");
        WebSwingingModifier modifier = (WebSwingingModifier) ModifierRegistry.get(WebSwingingModifier.ID);
        HeroDataImpl data = new HeroDataImpl();
        HeroEntityProxy proxy = new HeroEntityProxy(new MockBridge(data));

        // Direct WEB_SWINGING keybind toggles fiskheroes:web_swinging
        modifier.onKeyBind(null, spidey, swingEntry, data, "WEB_SWINGING", true);
        assertTrue(data.getBoolean("fiskheroes:web_swinging"));
        modifier.tick(null, spidey, swingEntry, data);
        assertTrue(data.getBoolean(WebSwingingModifier.DATA_ATTACHED));
        assertEquals(0, data.getInt(WebSwingingModifier.DATA_TICKS_SINCE_SWINGING));

        // func_WEB_SWINGING JS action toggles once; modifier detaches immediately and must not double-toggle it back
        Hero.KeyBindAction funcAction = spidey.getKeyBindActions().get("func_WEB_SWINGING");
        assertNotNull(funcAction);
        funcAction.onPress(proxy, new HeroDataManagerProxy());
        assertFalse(data.getBoolean("fiskheroes:web_swinging"));
        modifier.onKeyBind(null, spidey, swingEntry, data, "func_WEB_SWINGING", true);
        assertFalse(data.getBoolean("fiskheroes:web_swinging"));
        assertFalse(data.getBoolean(WebSwingingModifier.DATA_ATTACHED));
        assertEquals(0, data.getInt(WebSwingingModifier.DATA_TICKS_SINCE_SWINGING));

        // Ticking after release increments ticks_since_swinging (< 5 enables leaping|springboard)
        modifier.tick(null, spidey, swingEntry, data);
        assertEquals(1, data.getInt(WebSwingingModifier.DATA_TICKS_SINCE_SWINGING));
        assertTrue(HeroHelper.getActiveModifiers(spidey, proxy).stream()
                .anyMatch(m -> m.name().equals("fiskheroes:leaping") && "springboard".equals(m.id())));

        for (int i = 0; i < 4; i++) {
            modifier.tick(null, spidey, swingEntry, data);
        }
        assertEquals(5, data.getInt(WebSwingingModifier.DATA_TICKS_SINCE_SWINGING));
        assertFalse(HeroHelper.getActiveModifiers(spidey, proxy).stream()
                .anyMatch(m -> m.name().equals("fiskheroes:leaping") && "springboard".equals(m.id())));

        // Pendulum velocity removes outward radial motion beyond rope length
        Vec3 anchor = new Vec3(0, 30, 0);
        Vec3 pos = new Vec3(0, 10, 0);
        Vec3 outwardVel = new Vec3(0.5, -1.0, 0.0);
        Vec3 nextVel = WebSwingingModifier.computePendulumVelocity(pos, outwardVel, anchor, 18.0, new Vec3(0, 0, 1), true);
        assertTrue(nextVel.y > outwardVel.y, "Pendulum tension should pull upward against downward stretch");
        assertTrue(nextVel.z > 0.0, "Look thrust should accelerate forward");

        // Sound resolution from power JSON
        assertEquals(List.of("fiskheroes:web_shoot"), MovementHelper.resolveSoundIds(spidey, swingEntry, "SHOOT"));
        assertEquals(List.of("fiskheroes:web_swinging_whoosh", "fiskheroes:web_swinging_fall_loop"),
                MovementHelper.resolveSoundIds(spidey, swingEntry, "RELEASE"));
    }

    @Test
    void webZipActivationTicksDownAndClearsState() {
        Power webShooters = PowerRegistry.get(new ResourceLocation("fiskheroes", "web_shooters"));
        assertNotNull(webShooters);
        ModifierEntry zipEntry = findModifier(webShooters, "fiskheroes:web_zip");
        WebZipModifier modifier = (WebZipModifier) ModifierRegistry.get(WebZipModifier.ID);
        HeroDataImpl data = new HeroDataImpl();

        Vec3 origin = new Vec3(0, 64, 0);
        Vec3 target = new Vec3(0, 74, 24);
        Vec3 vel = WebZipModifier.activateWebZip(data, origin, target, 20);

        assertTrue(data.getBoolean("fiskheroes:web_zip"));
        assertEquals(20, data.getInt(WebZipModifier.DATA_COOLDOWN));
        assertTrue(vel.z > 0 && vel.y > 0);

        // Tick through zip duration
        for (int i = 0; i < 8; i++) {
            modifier.tick(null, null, zipEntry, data);
        }
        assertFalse(data.getBoolean("fiskheroes:web_zip"));
        assertEquals(12, data.getInt(WebZipModifier.DATA_COOLDOWN));
    }

    @Test
    void wallCrawlingToggleAndClimbMotion() {
        WallCrawlingModifier modifier = (WallCrawlingModifier) ModifierRegistry.get(WallCrawlingModifier.ID);
        ModifierEntry entry = new ModifierEntry("fiskheroes:wall_crawling", new JsonObject());
        HeroDataImpl data = new HeroDataImpl();

        data.set("fiskheroes:wall_crawling", true, false);
        modifier.onKeyBind(null, null, entry, data, "WALL_CRAWLING", true);
        assertTrue(data.getBoolean(WallCrawlingModifier.DATA_DISABLED));
        assertFalse(data.getBoolean("fiskheroes:wall_crawling"));

        modifier.onKeyBind(null, null, entry, data, "WALL_CRAWLING", true);
        assertFalse(data.getBoolean(WallCrawlingModifier.DATA_DISABLED));

        Vec3 climbUp = WallCrawlingModifier.computeWallClimbMotion(new Vec3(0, -0.1, 0.2), -20.0f, 1.0f, false);
        assertTrue(climbUp.y > 0.1);

        Vec3 climbDown = WallCrawlingModifier.computeWallClimbMotion(new Vec3(0, 0.0, 0.2), 60.0f, 1.0f, false);
        assertTrue(climbDown.y < -0.1);

        Vec3 cling = WallCrawlingModifier.computeWallClimbMotion(new Vec3(0.2, -0.3, 0.2), 0.0f, 1.0f, true);
        assertEquals(0.0, cling.y, 1e-6);
    }

    @Test
    void leapingParsesConfigsAndBoostsVelocity() {
        Power capPower = PowerRegistry.get(new ResourceLocation("fiskheroes", "super_soldier_serum"));
        Power spideyPower = PowerRegistry.get(new ResourceLocation("fiskheroes", "spider_physiology"));
        assertNotNull(capPower);
        assertNotNull(spideyPower);

        ModifierEntry capLeap = findModifier(capPower, "fiskheroes:leaping");
        ModifierEntry springboard = findModifier(spideyPower, "fiskheroes:leaping|springboard");

        double[] capAmounts = LeapingModifier.parseLeapAmount(capLeap);
        assertArrayEquals(new double[]{0.5, 0.0}, capAmounts, 1e-6);

        double[] springAmounts = LeapingModifier.parseLeapAmount(springboard);
        assertArrayEquals(new double[]{2.0, 0.75}, springAmounts, 1e-6);

        Vec3 leaped = LeapingModifier.computeLeapVelocity(new Vec3(0.0, 0.42, 0.1), new Vec3(0.0, 0.0, 1.0), springAmounts[0], springAmounts[1]);
        assertTrue(leaped.z > 1.0);
        assertTrue(leaped.y > 0.7);
    }

    @Test
    void sizeManipulationInstantAndGradualTransitions() {
        Hero antMan = HeroRegistry.get(new ResourceLocation("fiskheroes", "ant_man"));
        Power pym = PowerRegistry.get(new ResourceLocation("fiskheroes", "pym_particles"));
        Hero antiMonitor = HeroRegistry.get(new ResourceLocation("fiskheroes", "anti_monitor"));
        Power antiPower = PowerRegistry.get(new ResourceLocation("fiskheroes", "antimatter_physiology"));
        assertNotNull(antMan);
        assertNotNull(pym);
        assertNotNull(antiMonitor);
        assertNotNull(antiPower);

        SizeManipulationModifier modifier = (SizeManipulationModifier) ModifierRegistry.get(SizeManipulationModifier.ID);
        ModifierEntry smallEntry = findModifier(pym, "fiskheroes:size_manipulation|small");
        ModifierEntry giantEntry = findModifier(pym, "fiskheroes:size_manipulation|giant");

        // Instant shrink & grow cycle on Ant-Man
        HeroDataImpl antData = new HeroDataImpl();
        modifier.tick(null, antMan, smallEntry, antData);
        assertEquals(1.0f, antData.getFloat("fiskheroes:scale"), 1e-4f);
        assertEquals(0, antData.getInt("fiskheroes:size_state"));

        modifier.onKeyBind(null, antMan, smallEntry, antData, "SIZE_MANIPULATION", true);
        assertEquals(-1, antData.getInt("fiskheroes:size_state"));
        modifier.tick(null, antMan, smallEntry, antData);
        assertEquals(0.0625f, antData.getFloat("fiskheroes:scale"), 1e-4f);
        assertEquals(0, antData.getInt("fiskheroes:size_state"));

        modifier.onKeyBind(null, antMan, smallEntry, antData, "SIZE_MANIPULATION", true);
        assertEquals(1, antData.getInt("fiskheroes:size_state"));
        modifier.tick(null, antMan, smallEntry, antData);
        assertEquals(1.0f, antData.getFloat("fiskheroes:scale"), 1e-4f);
        assertEquals(0, antData.getInt("fiskheroes:size_state"));

        // Giant mode variant (1.0 -> 5.0)
        antData.set("fiskheroes:size_state", 1, true);
        modifier.tick(null, antMan, giantEntry, antData);
        assertEquals(5.0f, antData.getFloat("fiskheroes:scale"), 1e-4f);
        assertEquals(0, antData.getInt("fiskheroes:size_state"));

        // Gradual scaling on Anti-Monitor (isInstant=false, defaultScale=1.1, maxSize=12.0)
        ModifierEntry antiSize = findModifier(antiPower, "fiskheroes:size_manipulation");
        HeroDataImpl antiData = new HeroDataImpl();
        modifier.tick(null, antiMonitor, antiSize, antiData);
        assertEquals(1.1f, antiData.getFloat("fiskheroes:scale"), 1e-4f);

        modifier.onKeyBind(null, antiMonitor, antiSize, antiData, "SIZE_MANIPULATION", true);
        assertEquals(1, antiData.getInt("fiskheroes:size_state"));
        modifier.tick(null, antiMonitor, antiSize, antiData);
        float midScale = antiData.getFloat("fiskheroes:scale");
        assertTrue(midScale > 1.1f && midScale < 12.0f, "Gradual grow should step smoothly, got " + midScale);
        assertEquals(1, antiData.getInt("fiskheroes:size_state"));

        for (int i = 0; i < 25; i++) {
            modifier.tick(null, antiMonitor, antiSize, antiData);
        }
        assertEquals(12.0f, antiData.getFloat("fiskheroes:scale"), 1e-4f);
        assertEquals(0, antiData.getInt("fiskheroes:size_state"));

        // Releasing keybind mid-transition in non-instant mode pauses at intermediate scale
        Hero atomSmasher = HeroRegistry.get(MovementHelper.id("atom_smasher"));
        Power radiokinesis = PowerRegistry.get(MovementHelper.id("radiokinesis"));
        assertNotNull(atomSmasher);
        assertNotNull(radiokinesis);
        ModifierEntry radioSize = findModifier(radiokinesis, "fiskheroes:size_manipulation");
        HeroDataImpl radioData = new HeroDataImpl();
        modifier.tick(null, atomSmasher, radioSize, radioData);
        modifier.onKeyBind(null, atomSmasher, radioSize, radioData, "SIZE_MANIPULATION", true);
        modifier.tick(null, atomSmasher, radioSize, radioData);
        float pausedScale = radioData.getFloat("fiskheroes:scale");
        assertTrue(pausedScale > 1.1f && pausedScale < 3.0f);
        modifier.onKeyBind(null, atomSmasher, radioSize, radioData, "SIZE_MANIPULATION", false);
        assertEquals(0, radioData.getInt("fiskheroes:size_state"));
        modifier.tick(null, atomSmasher, radioSize, radioData);
        assertEquals(pausedScale, radioData.getFloat("fiskheroes:scale"), 1e-4f);
    }

    @Test
    void intangibilityTogglesAndResolvesConfig() {
        Hero vision = HeroRegistry.get(new ResourceLocation("fiskheroes", "vision"));
        Power mindStone = PowerRegistry.get(new ResourceLocation("fiskheroes", "mind_stone"));
        assertNotNull(vision);
        assertNotNull(mindStone);

        ModifierEntry intangEntry = findModifier(mindStone, "fiskheroes:intangibility");
        IntangibilityModifier modifier = (IntangibilityModifier) ModifierRegistry.get(IntangibilityModifier.ID);
        HeroDataImpl data = new HeroDataImpl();

        assertFalse(data.getBoolean("fiskheroes:intangible"));
        modifier.onKeyBind(null, vision, intangEntry, data, "INTANGIBILITY", true);
        assertTrue(data.getBoolean("fiskheroes:intangible"));

        // Release should not untoggle
        modifier.onKeyBind(null, vision, intangEntry, data, "INTANGIBILITY", false);
        assertTrue(data.getBoolean("fiskheroes:intangible"));

        modifier.onKeyBind(null, vision, intangEntry, data, "INTANGIBILITY", true);
        assertFalse(data.getBoolean("fiskheroes:intangible"));

        assertEquals(List.of("fiskheroes:vision_intang_on"), MovementHelper.resolveSoundIds(vision, intangEntry, "ENABLE"));
        assertEquals(List.of("fiskheroes:vision_intang_off"), MovementHelper.resolveSoundIds(vision, intangEntry, "DISABLE"));
    }

    @Test
    void teleportationComputesTargetsAndCooldown() {
        Power cosmic = PowerRegistry.get(new ResourceLocation("fiskheroes", "cosmic_empowerment"));
        Power basic = PowerRegistry.get(new ResourceLocation("fiskheroes", "teleportation"));
        assertNotNull(cosmic);
        assertNotNull(basic);

        ModifierEntry cosmicTp = findModifier(cosmic, "fiskheroes:teleportation");
        ModifierEntry basicTp = findModifier(basic, "fiskheroes:teleportation");
        TeleportationModifier modifier = (TeleportationModifier) ModifierRegistry.get(TeleportationModifier.ID);

        assertEquals(128.0, TeleportationModifier.getRange(cosmicTp), 1e-6);
        assertTrue(TeleportationModifier.canReachMoon(cosmicTp));
        assertEquals(64.0, TeleportationModifier.getRange(basicTp), 1e-6);
        assertFalse(TeleportationModifier.canReachMoon(basicTp));

        Vec3 openAirDest = TeleportationModifier.computeTeleportTarget(new Vec3(0, 65, 0), new Vec3(0, 0, 1), 128.0, null);
        assertEquals(0.0, openAirDest.x, 1e-5);
        assertEquals(65.0, openAirDest.y, 1e-5);
        assertEquals(128.0, openAirDest.z, 1e-5);

        BlockHitResult hit = new BlockHitResult(new Vec3(10.0, 65.0, 0.0), Direction.UP, new BlockPos(10, 64, 0), false);
        Vec3 blockDest = TeleportationModifier.computeTeleportTarget(new Vec3(0, 66, 0), new Vec3(1, 0, 0), 64.0, hit);
        assertEquals(10.5, blockDest.x, 1e-5);
        assertEquals(65.0, blockDest.y, 1e-5);
        assertEquals(0.5, blockDest.z, 1e-5);

        HeroDataImpl data = new HeroDataImpl();
        TeleportationModifier.recordTeleport(data, blockDest, 10);
        assertEquals(1, data.getInt(TeleportationModifier.DATA_COUNT));
        assertEquals(10, data.getInt(TeleportationModifier.DATA_COOLDOWN));
        modifier.tick(null, null, cosmicTp, data);
        assertEquals(9, data.getInt(TeleportationModifier.DATA_COOLDOWN));
    }

    @Test
    void slowMotionSupportsToggleAndHoldModes() {
        Power speedForce = PowerRegistry.get(new ResourceLocation("fiskheroes", "speed_force"));
        Power spiderPhys = PowerRegistry.get(new ResourceLocation("fiskheroes", "spider_physiology"));
        assertNotNull(speedForce);
        assertNotNull(spiderPhys);

        ModifierEntry toggleEntry = findModifier(speedForce, "fiskheroes:slow_motion");
        ModifierEntry holdEntry = findModifier(spiderPhys, "fiskheroes:slow_motion");
        SlowMotionModifier modifier = (SlowMotionModifier) ModifierRegistry.get(SlowMotionModifier.ID);

        assertTrue(SlowMotionModifier.isToggleMode(toggleEntry));
        assertFalse(SlowMotionModifier.isToggleMode(holdEntry));

        // Toggle mode (Flash)
        HeroDataImpl toggleData = new HeroDataImpl();
        modifier.onKeyBind(null, null, toggleEntry, toggleData, "SLOW_MOTION", true);
        assertTrue(toggleData.getBoolean("fiskheroes:slow_motion"));
        modifier.onKeyBind(null, null, toggleEntry, toggleData, "SLOW_MOTION", false);
        assertTrue(toggleData.getBoolean("fiskheroes:slow_motion"));
        for (int i = 0; i < 4; i++) {
            modifier.tick(null, null, toggleEntry, toggleData);
        }
        assertEquals(1.0f, toggleData.getFloat(SlowMotionModifier.DATA_SLOW_MOTION_TIMER), 1e-4f);

        modifier.onKeyBind(null, null, toggleEntry, toggleData, "SLOW_MOTION", true);
        assertFalse(toggleData.getBoolean("fiskheroes:slow_motion"));

        // Hold mode (Spider-Man)
        HeroDataImpl holdData = new HeroDataImpl();
        modifier.onKeyBind(null, null, holdEntry, holdData, "SLOW_MOTION", true);
        assertTrue(holdData.getBoolean("fiskheroes:slow_motion"));
        modifier.onKeyBind(null, null, holdEntry, holdData, "SLOW_MOTION", false);
        assertFalse(holdData.getBoolean("fiskheroes:slow_motion"));
    }

    @Test
    void frostWalkingStateToggleAndDiscOffsets() {
        Power cryo = PowerRegistry.get(new ResourceLocation("fiskheroes", "cryogenic_physiology"));
        assertNotNull(cryo);
        ModifierEntry frostEntry = findModifier(cryo, "fiskheroes:frost_walking");
        FrostWalkingModifier modifier = (FrostWalkingModifier) ModifierRegistry.get(FrostWalkingModifier.ID);

        HeroDataImpl data = new HeroDataImpl();
        modifier.tick(null, null, frostEntry, data);
        assertTrue(data.getBoolean("fiskheroes:frost_walking"));

        modifier.onKeyBind(null, null, frostEntry, data, "FROST_WALKING", true);
        assertFalse(data.getBoolean("fiskheroes:frost_walking"));
        modifier.tick(null, null, frostEntry, data);
        assertFalse(data.getBoolean("fiskheroes:frost_walking"));

        List<int[]> offsets = FrostWalkingModifier.getFrostWalkOffsets(2);
        assertEquals(13, offsets.size());
        for (int[] off : offsets) {
            assertTrue(off[0] * off[0] + off[1] * off[1] <= 4);
        }
    }

    private static ModifierEntry findModifier(Power power, String fullKey) {
        return power.getModifiers().stream()
                .filter(m -> m.getFullKey().equals(fullKey))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Missing modifier " + fullKey + " in power " + power.getId()));
    }

    private static class MockBridge implements IEntityBridge {
        private final IHeroData data;

        MockBridge(IHeroData data) {
            this.data = data;
        }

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
        @Override public boolean isBlockSolidAt(int x, int y, int z) { return y <= 63; }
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
