package com.fiskmods.heroes;

import com.fiskmods.heroes.client.ClientAutotestHarness;
import com.fiskmods.heroes.common.data.HeroDataImpl;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroRegistry;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.Power;
import com.fiskmods.heroes.common.hero.PowerRegistry;
import com.fiskmods.heroes.common.hero.modifier.CactusRecruitmentModifier;
import com.fiskmods.heroes.common.hero.modifier.DamageBonusModifier;
import com.fiskmods.heroes.common.hero.modifier.DamageWeaknessModifier;
import com.fiskmods.heroes.common.hero.modifier.EnergyManipulationModifier;
import com.fiskmods.heroes.common.hero.modifier.EterniumWeaknessModifier;
import com.fiskmods.heroes.common.hero.modifier.FireWeaknessModifier;
import com.fiskmods.heroes.common.hero.modifier.IHeroModifier;
import com.fiskmods.heroes.common.hero.modifier.MetalSkinModifier;
import com.fiskmods.heroes.common.hero.modifier.ModifierRegistry;
import com.fiskmods.heroes.common.hero.modifier.PotionImmunityModifier;
import com.fiskmods.heroes.common.hero.modifier.ThornsModifier;
import com.fiskmods.heroes.pack.HeroPackLoader;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PriorityOneModifiersTest {

    @BeforeAll
    static void init() {
        HeroPackLoader.loadFromClasspath();
    }

    @Test
    void allPowerModifiersAreImplementedWithZeroStubs() {
        List<String> unimplemented = new ArrayList<>();
        for (Power power : PowerRegistry.getAll()) {
            for (ModifierEntry entry : power.getModifiers()) {
                IHeroModifier modifier = ModifierRegistry.get(entry.getBaseId());
                if (modifier == null || !modifier.isImplemented()) {
                    unimplemented.add(power.getId() + " -> " + entry.getBaseId());
                }
            }
        }
        assertTrue(unimplemented.isEmpty(), "Expected 0 StubModifiers across all 97 powers, found: " + unimplemented);
    }

    @Test
    void metalSkinHeatingAndCoolingMath() {
        MetalSkinModifier metalSkin = (MetalSkinModifier) ModifierRegistry.get(new ResourceLocation("fiskheroes", "metal_skin"));
        assertTrue(metalSkin.isImplemented());

        Hero ironMan = HeroRegistry.get(new ResourceLocation("fiskheroes", "iron_man"));
        Power power = PowerRegistry.get(new ResourceLocation("fiskheroes", "iron_man_armor"));
        ModifierEntry entry = power.getModifiers().stream()
                .filter(m -> m.name().equals("fiskheroes:metal_skin")).findFirst().orElseThrow();

        HeroDataImpl data = new HeroDataImpl();
        MetalSkinModifier.applyHeat(data, 0.5f);
        assertEquals(0.5f, data.getFloat(MetalSkinModifier.KEY_HEAT), 1e-5f);
        assertEquals(MetalSkinModifier.COOLDOWN_TICKS, data.getInt(MetalSkinModifier.KEY_COOLDOWN));

        // Clamp upper bound at 1.0
        MetalSkinModifier.applyHeat(data, 0.8f);
        assertEquals(1.0f, data.getFloat(MetalSkinModifier.KEY_HEAT), 1e-5f);

        // During COOLDOWN_TICKS, heat does not cool down yet
        for (int i = 0; i < MetalSkinModifier.COOLDOWN_TICKS; i++) {
            metalSkin.tick(null, ironMan, entry, data);
        }
        assertEquals(0, data.getInt(MetalSkinModifier.KEY_COOLDOWN));
        assertEquals(1.0f, data.getFloat(MetalSkinModifier.KEY_HEAT), 1e-5f);

        // Next tick cools by 1 / AIR_COOLING_TICKS
        metalSkin.tick(null, ironMan, entry, data);
        assertEquals(1.0f - (1.0f / MetalSkinModifier.AIR_COOLING_TICKS), data.getFloat(MetalSkinModifier.KEY_HEAT), 1e-5f);
    }

    @Test
    void damageBonusConsumesCryoChargeUses() {
        DamageBonusModifier bonusMod = (DamageBonusModifier) ModifierRegistry.get(new ResourceLocation("fiskheroes", "damage_bonus"));
        assertTrue(bonusMod.isImplemented());

        Hero kf = HeroRegistry.get(new ResourceLocation("fiskheroes", "killer_frost"));
        Power cryo = PowerRegistry.get(new ResourceLocation("fiskheroes", "cryokinesis"));
        ModifierEntry entry = cryo.getModifiers().stream()
                .filter(m -> m.name().equals("fiskheroes:damage_bonus")).findFirst().orElseThrow();

        HeroDataImpl data = new HeroDataImpl();
        data.set("fiskheroes:cryo_charge", 1.0f, false);

        float dealt = bonusMod.modifyOutgoingDamage(null, null, kf, entry, data, null, 4.0f);
        assertEquals(7.0f, dealt, 1e-5f, "cryo_charge=1.0 should add full +3.0 melee bonus");
        assertEquals(0.8f, data.getFloat("fiskheroes:cryo_charge"), 1e-5f, "5 uses should consume 1/5 per hit");
    }

    @Test
    void damageWeaknessFireWeaknessAndThornsMath() {
        DamageWeaknessModifier weakness = (DamageWeaknessModifier) ModifierRegistry.get(new ResourceLocation("fiskheroes", "damage_weakness"));
        FireWeaknessModifier fireWeakness = (FireWeaknessModifier) ModifierRegistry.get(new ResourceLocation("fiskheroes", "fire_weakness"));
        ThornsModifier thorns = (ThornsModifier) ModifierRegistry.get(new ResourceLocation("fiskheroes", "thorns"));
        assertTrue(weakness.isImplemented());
        assertTrue(fireWeakness.isImplemented());
        assertTrue(thorns.isImplemented());

        Hero shazam = HeroRegistry.get(new ResourceLocation("fiskheroes", "shazam_dceu"));
        Power divine = PowerRegistry.get(new ResourceLocation("fiskheroes", "divine_empowerment"));
        ModifierEntry eterniumWeakness = divine.getModifiers().stream()
                .filter(m -> m.name().equals("fiskheroes:damage_weakness")).findFirst().orElseThrow();

        HeroDataImpl data = new HeroDataImpl();
        assertEquals(5.0f, weakness.modifyIncomingDamage(null, shazam, eterniumWeakness, data, null, 5.0f), 1e-5f);

        data.set(EterniumWeaknessModifier.KEY_WEAK, true, false);
        assertEquals(10.0f, weakness.modifyIncomingDamage(null, shazam, eterniumWeakness, data, null, 5.0f), 1e-5f);

        assertEquals(0.4f, FireWeaknessModifier.scaleFireReduction(0.8f, true), 1e-5f);
        assertEquals(0.8f, FireWeaknessModifier.scaleFireReduction(0.8f, false), 1e-5f);
        assertEquals(5.0f, ThornsModifier.computeReflectedDamage(10.0f, 0.5f), 1e-5f);
        assertEquals(1.0f, ThornsModifier.computeReflectedDamage(0.5f, 0.5f), 1e-5f);
    }

    @Test
    void potionImmunityParsesConfiguredEffects() {
        PotionImmunityModifier potionImmunity = (PotionImmunityModifier) ModifierRegistry.get(new ResourceLocation("fiskheroes", "potion_immunity"));
        assertTrue(potionImmunity.isImplemented());

        Power spider = PowerRegistry.get(new ResourceLocation("fiskheroes", "spider_physiology"));
        ModifierEntry entry = spider.getModifiers().stream()
                .filter(m -> m.name().equals("fiskheroes:potion_immunity")).findFirst().orElseThrow();

        List<ResourceLocation> effects = PotionImmunityModifier.getConfiguredEffects(entry);
        assertEquals(List.of(
                new ResourceLocation("minecraft", "nausea"),
                new ResourceLocation("minecraft", "poison"),
                new ResourceLocation("minecraft", "wither")
        ), effects);
    }

    @Test
    void energyManipulationChargesAndDischargesMelee() {
        EnergyManipulationModifier energyMod = (EnergyManipulationModifier) ModifierRegistry.get(new ResourceLocation("fiskheroes", "energy_manipulation"));
        assertTrue(energyMod.isImplemented());

        Hero rupture = HeroRegistry.get(new ResourceLocation("fiskheroes", "rupture"));
        Power power = PowerRegistry.get(new ResourceLocation("fiskheroes", "energy_manipulation"));
        ModifierEntry entry = power.getModifiers().stream()
                .filter(m -> m.name().equals("fiskheroes:energy_manipulation")).findFirst().orElseThrow();

        HeroDataImpl data = new HeroDataImpl();
        energyMod.onKeyBind(null, rupture, entry, data, "CHARGE_ENERGY", true);
        assertTrue(data.getBoolean(EnergyManipulationModifier.KEY_CHARGING));

        for (int i = 0; i < 15; i++) {
            energyMod.tick(null, rupture, entry, data);
        }
        assertEquals(1.0f, data.getFloat(EnergyManipulationModifier.KEY_CHARGE), 1e-5f);

        float dealt = energyMod.modifyOutgoingDamage(null, null, rupture, entry, data, null, 4.5f);
        assertEquals(8.5f, dealt, 1e-5f); // 4.5 + Rule.DMG_ENERGYCHARGEBONUS
        assertEquals(0.0f, data.getFloat(EnergyManipulationModifier.KEY_CHARGE), 1e-5f);
        assertFalse(data.getBoolean(EnergyManipulationModifier.KEY_CHARGING));
    }

    @Test
    void cactusRecruitmentCooldownAndAutotestSuitParser() {
        CactusRecruitmentModifier cactusMod = (CactusRecruitmentModifier) ModifierRegistry.get(new ResourceLocation("fiskheroes", "cactus_recruitment"));
        assertTrue(cactusMod.isImplemented());

        Hero cactus = HeroRegistry.get(new ResourceLocation("fiskheroes", "senor_cactus"));
        Power power = PowerRegistry.get(new ResourceLocation("fiskheroes", "cactus_physiology"));
        ModifierEntry entry = power.getModifiers().stream()
                .filter(m -> m.name().equals("fiskheroes:cactus_recruitment")).findFirst().orElseThrow();

        HeroDataImpl data = new HeroDataImpl();
        cactusMod.onKeyBind(null, cactus, entry, data, "RECRUIT_CACTUS", true);
        assertEquals(100, data.getInt(CactusRecruitmentModifier.KEY_COOLDOWN));

        cactusMod.tick(null, cactus, entry, data);
        assertEquals(99, data.getInt(CactusRecruitmentModifier.KEY_COOLDOWN));

        assertEquals(List.of("iron_man", "mysterio"), ClientAutotestHarness.parseSuitList("iron_man, mysterio, "));
        assertEquals(List.of(), ClientAutotestHarness.parseSuitList("   "));
    }
}
