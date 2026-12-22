package com.fiskmods.heroes.common.hero;

import java.util.List;

/**
 * Suit attribute arithmetic of the original {@code AttributeWrapper}: operations 1 and 2 multiply the value by
 * {@code 1 + amount} one after another, then operation 0 amounts are added. "Lower is better" attributes (fall
 * distance, bow draw time) are mirrored around the base value, as {@code SHAttributes.getModifier} does.
 */
public final class AttributeMath {
    private AttributeMath() {}

    public static double value(List<AttributeEntry> entries, HeroAttribute attribute, double base) {
        double result = base;
        for (int operation = 1; operation <= 2; operation++) {
            for (AttributeEntry e : entries) {
                if (e.attribute() == attribute && e.operation() == operation) {
                    result *= 1.0 + e.amount();
                }
            }
        }
        for (AttributeEntry e : entries) {
            if (e.attribute() == attribute && e.operation() == 0) {
                result += e.amount();
            }
        }
        return result;
    }

    /** Fall distance or draw time: {@code base * 2 - value(base)}, never negative. */
    public static double reduced(List<AttributeEntry> entries, HeroAttribute attribute, double base) {
        return Math.max(0.0, base * 2.0 - value(entries, attribute, base));
    }

    public static double sum(List<AttributeEntry> entries, HeroAttribute attribute, int operation) {
        double sum = 0.0;
        for (AttributeEntry e : entries) {
            if (e.attribute() == attribute && e.operation() == operation) {
                sum += e.amount();
            }
        }
        return sum;
    }
}
