package com.fiskmods.heroes;

import com.fiskmods.heroes.common.hero.AugmentRegistry;
import com.fiskmods.heroes.common.hero.FabricatorRegistry;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroRegistry;
import com.fiskmods.heroes.common.hero.PowerRegistry;
import com.fiskmods.heroes.pack.HeroPackLoader;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HeroPackLoadingTest {

    private static HeroPackLoader.LoadReport report;

    @BeforeAll
    static void loadPack() {
        report = HeroPackLoader.loadFromClasspath();
    }

    @Test
    void loadsAllBuiltInHeroPackContentWithZeroErrors() {
        assertTrue(report.errors().isEmpty(), () -> "Expected 0 HeroPack errors, got:\n" + String.join("\n", report.errors()));
        assertTrue(report.heroes() >= 67, "Expected >= 67 heroes, got " + report.heroes());
        assertEquals(102, report.powers(), "Expected 102 powers");
        assertEquals(67, report.augments(), "Expected 67 augments");
        assertEquals(102, report.fabricatorNodes(), "Expected 102 fabricator nodes");
    }

    @Test
    void captainAmericaLoadedCorrectly() {
        Hero cap = HeroRegistry.get(new ResourceLocation("fiskheroes", "captain_america"));
        assertNotNull(cap);
        assertEquals(6, cap.getTier());
        assertEquals(List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET), cap.getRequiredSlots());
        assertTrue(cap.getAliases().contains("cap"));
        assertTrue(cap.getPowers().contains(new ResourceLocation("fiskheroes", "super_soldier_serum")));
        assertTrue(cap.getPowers().contains(new ResourceLocation("fiskheroes", "shield_throwing")));
        assertEquals(1, cap.getKeyBinds().size());
        assertEquals("SHIELD_THROW", cap.getKeyBinds().get(0).id());
        assertSame(cap, HeroRegistry.findByNameOrAlias("cap"));
    }

    @Test
    void ironManMk50LoadedWithSingleChestSlotAndProfiles() {
        Hero mk50 = HeroRegistry.get(new ResourceLocation("fiskheroes", "iron_man_mk50"));
        assertNotNull(mk50);
        assertEquals(8, mk50.getTier());
        assertEquals(List.of(EquipmentSlot.CHEST), mk50.getRequiredSlots());
        assertNotNull(mk50.getTickHandler());
        assertNotNull(mk50.getTierOverride());
        assertTrue(mk50.getAttributeProfiles().containsKey("INACTIVE"));
        assertTrue(mk50.getAttributeProfiles().containsKey("BLADE"));
        assertTrue(mk50.getDamageProfiles().containsKey("BLADE"));
    }

    @Test
    void speedsterAndSpiderManModulesLoadedViaImplement() {
        Hero flash = HeroRegistry.get(new ResourceLocation("fiskheroes", "the_flash"));
        assertNotNull(flash);
        assertNotNull(flash.getTickHandler());

        Hero spidey = HeroRegistry.get(new ResourceLocation("fiskheroes", "spider_man"));
        assertNotNull(spidey);
        assertEquals(7, spidey.getTier());
        assertTrue(spidey.getKeyBindActions().containsKey("func_WEB_SWINGING"));
        assertTrue(spidey.getKeyBindActions().containsKey("func_WEB_WINGS"));

        assertNotNull(PowerRegistry.get(new ResourceLocation("fiskheroes", "mk50_nanites")));
        assertNotNull(AugmentRegistry.get(new ResourceLocation("fiskheroes", "captain_america")));
        assertNotNull(FabricatorRegistry.get(new ResourceLocation("fiskheroes", "captain_america")));
    }
}
