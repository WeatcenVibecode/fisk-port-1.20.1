package com.fiskmods.heroes.hero;

import com.fiskmods.heroes.common.hero.AttributeEntry;
import com.fiskmods.heroes.common.hero.AttributeMath;
import com.fiskmods.heroes.common.hero.HeroAttribute;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Arithmetic of the original AttributeWrapper / SHAttributes.getModifier. */
class AttributeMathTest {
    private static AttributeEntry entry(HeroAttribute attribute, double amount, int operation) {
        return new AttributeEntry(attribute, amount, operation);
    }

    @Test
    void multipliersApplyBeforeAdditions() {
        List<AttributeEntry> entries = List.of(entry(HeroAttribute.PUNCH_DAMAGE, 3.0, 0),
                entry(HeroAttribute.PUNCH_DAMAGE, 0.5, 1));
        assertEquals(6.0, AttributeMath.value(entries, HeroAttribute.PUNCH_DAMAGE, 2.0), 1e-9);
    }

    @Test
    void fallResistanceRemovesBlocksOrTheWholeFall() {
        assertEquals(6.0, AttributeMath.reduced(List.of(entry(HeroAttribute.FALL_RESISTANCE, 4.0, 0)),
                HeroAttribute.FALL_RESISTANCE, 10.0), 1e-9);
        assertEquals(0.0, AttributeMath.reduced(List.of(entry(HeroAttribute.FALL_RESISTANCE, 1.0, 1)),
                HeroAttribute.FALL_RESISTANCE, 50.0), 1e-9);
    }

    @Test
    void bowDrawbackShortensTheDraw() {
        assertEquals(13.5, AttributeMath.reduced(List.of(entry(HeroAttribute.BOW_DRAWBACK, 0.55, 1)),
                HeroAttribute.BOW_DRAWBACK, 30.0), 1e-9);
    }
}
