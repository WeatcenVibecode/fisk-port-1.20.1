package com.fiskmods.heroes;

import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroRegistry;
import com.fiskmods.heroes.pack.HeroPackLoader;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HeroVariantTest {
    @Test
    void altsBecomeLooksOfTheirSuit() {
        HeroPackLoader.loadFromClasspath();
        Hero cap = HeroRegistry.get(new ResourceLocation("fiskheroes", "captain_america"));
        Hero nomad = HeroRegistry.get(new ResourceLocation("fiskheroes", "captain_america_nomad"));

        assertSame(cap, nomad.base());
        assertSame(nomad, HeroRegistry.findByNameOrAlias("captain_america/nomad"));
        assertEquals("item.superhero_armor.piece.beard", nomad.getHelmet());
        assertEquals(cap.getPowers(), nomad.getPowers());
        assertEquals(6, HeroRegistry.looks(nomad).size());
        assertTrue(HeroRegistry.getAll().stream().noneMatch(Hero::isVariant));
        assertEquals(43, HeroRegistry.getVariants().size());
    }
}
