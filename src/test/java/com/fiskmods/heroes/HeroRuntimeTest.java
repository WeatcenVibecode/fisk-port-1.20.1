package com.fiskmods.heroes;

import com.fiskmods.heroes.common.data.HeroDataImpl;
import com.fiskmods.heroes.common.data.HeroDataManagerProxy;
import com.fiskmods.heroes.common.data.HeroEntityProxy;
import com.fiskmods.heroes.common.data.IEntityBridge;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.HeroRegistry;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.pack.HeroPackLoader;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HeroRuntimeTest {

    @BeforeAll
    static void loadPack() {
        HeroPackLoader.loadFromClasspath();
    }

    @Test
    void ironManMk50ScriptCallbacksAndTimersWork() {
        Hero mk50 = HeroRegistry.get(new ResourceLocation("fiskheroes", "iron_man_mk50"));
        assertNotNull(mk50);

        HeroDataImpl data = new HeroDataImpl();
        MockEntityBridge bridge = new MockEntityBridge(data);
        HeroEntityProxy proxy = new HeroEntityProxy(bridge);
        HeroDataManagerProxy manager = new HeroDataManagerProxy();

        // Initially nanites inactive -> tier 0, flight modifier disabled
        assertEquals(0, mk50.resolveTier(proxy));
        List<ModifierEntry> inactiveMods = HeroHelper.getActiveModifiers(mk50, proxy);
        assertTrue(inactiveMods.stream().anyMatch(m -> m.name().equals("fiskheroes:transformation")));
        assertFalse(inactiveMods.stream().anyMatch(m -> m.name().equals("fiskheroes:controlled_flight")));

        // Activate nanites and complete nanite_timer
        data.set("fiskheroes:dyn/nanites", true, true);
        data.set("fiskheroes:dyn/nanite_timer", 1.0f, true);
        assertEquals(8, mk50.resolveTier(proxy));

        List<ModifierEntry> activeMods = HeroHelper.getActiveModifiers(mk50, proxy);
        assertTrue(activeMods.stream().anyMatch(m -> m.name().equals("fiskheroes:controlled_flight")));

        // Enable flight and run JS tickHandler -> booster_timer increments smoothly
        data.set("fiskheroes:flying", true, true);
        mk50.getTickHandler().tick(proxy, manager);
        assertEquals(0.5f, data.getFloat("fiskheroes:dyn/booster_timer"), 1e-4f);
        mk50.getTickHandler().tick(proxy, manager);
        assertEquals(1.0f, data.getFloat("fiskheroes:dyn/booster_timer"), 1e-4f);
    }

    @Test
    void antManModifierVariantAndKeyBindFuncWork() {
        Hero antMan = HeroRegistry.get(new ResourceLocation("fiskheroes", "ant_man"));
        assertNotNull(antMan);

        HeroDataImpl data = new HeroDataImpl();
        HeroEntityProxy proxy = new HeroEntityProxy(new MockEntityBridge(data));
        HeroDataManagerProxy manager = new HeroDataManagerProxy();

        Hero.KeyBindAction giantAction = antMan.getKeyBindActions().get("func_GIANT_MODE");
        assertNotNull(giantAction);
        assertTrue(giantAction.onPress(proxy, manager));
        assertTrue(data.getBoolean("fiskheroes:dyn/giant_mode"));
        assertEquals(1, data.getInt("fiskheroes:size_state"));
        assertEquals(6, antMan.resolveTier(proxy));

        List<ModifierEntry> giantMods = HeroHelper.getActiveModifiers(antMan, proxy);
        assertTrue(giantMods.stream().anyMatch(m -> m.name().equals("fiskheroes:size_manipulation") && "giant".equals(m.id())));
        assertFalse(giantMods.stream().anyMatch(m -> m.name().equals("fiskheroes:size_manipulation") && "small".equals(m.id())));
    }

    @Test
    void heroDataNbtRoundTripPreservesTypes() {
        HeroDataImpl original = new HeroDataImpl();
        original.set("fiskheroes:flying", true, true);
        original.set("fiskheroes:speed", 4, true);
        original.set("fiskheroes:dyn/booster_timer", 0.75f, true);
        original.set("custom:label", "mk50", true);

        CompoundTag tag = original.serializeNBT();
        HeroDataImpl restored = new HeroDataImpl();
        restored.deserializeNBT(tag);

        assertTrue(restored.getBoolean("fiskheroes:flying"));
        assertEquals(4, restored.getInt("fiskheroes:speed"));
        assertEquals(0.75f, restored.getFloat("fiskheroes:dyn/booster_timer"), 1e-5f);
        assertEquals("mk50", restored.getRaw("custom:label"));
    }

    private static class MockEntityBridge implements IEntityBridge {
        private final IHeroData data;

        MockEntityBridge(IHeroData data) {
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
