package com.fiskmods.heroes;

import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.pack.HeroScriptEngine;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ScriptApiTest {
    /** Calls the original's JSHero offers, deprecated ones included, must not stop a pack's hero from loading. */
    @Test
    void acceptsTheOriginalHeroCalls() {
        Hero hero = new HeroScriptEngine(path -> null).loadHero(new ResourceLocation("test", "old"), """
                function init(hero) {
                    hero.setName("x");
                    hero.setCosmic();
                    hero.setHelmet("a");
                    hero.addEquipment("minecraft:arrow", 0);
                    hero.addEquipment("minecraft:arrow", "{a:1}");
                    hero.setPrimaryEquipment("fiskheroes:compound_bow");
                    hero.setOnToggleMask((entity, state) => {});
                    hero.setRuleValueModifier((entity, rule) => null);
                    hero.supplyFunction("name", "value");
                    hero.supplyFunction("number", 2.5);
                }
                """);
        assertEquals(1, hero.getWeapons().size());
    }
}
