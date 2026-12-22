package com.fiskmods.heroes.common.block.iterator;

import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroRegistry;
import com.fiskmods.heroes.common.item.SuperheroArmorItem;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.List;

/** The variants of the suit pieces in the first four places of a container. */
public final class Looks {
    private static final int PIECES = 4;

    private Looks() {}

    /** The look of the first piece there is. */
    @Nullable
    public static Hero of(Container container) {
        for (int i = 0; i < Math.min(PIECES, container.getContainerSize()); i++) {
            Hero hero = SuperheroArmorItem.getHero(container.getItem(i));
            if (hero != null) {
                return hero;
            }
        }
        return null;
    }

    /** The one after it, rewards left out. */
    @Nullable
    public static Hero next(@Nullable Hero current) {
        if (current == null) {
            return null;
        }
        List<Hero> looks = HeroRegistry.looks(current);
        int index = looks.indexOf(current);
        for (int i = 1; i < looks.size(); i++) {
            Hero look = looks.get((index + i) % looks.size());
            if (!look.isVanity()) {
                return look;
            }
        }
        return null;
    }

    /** Turns every piece of that suit into the look. */
    public static boolean apply(Container container, Hero look) {
        boolean changed = false;
        for (int i = 0; i < Math.min(PIECES, container.getContainerSize()); i++) {
            ItemStack stack = container.getItem(i);
            Hero hero = SuperheroArmorItem.getHero(stack);
            if (hero != null && hero.base() == look.base() && hero != look) {
                ItemStack copy = stack.copy();
                SuperheroArmorItem.setHero(copy, look.getId());
                container.setItem(i, copy);
                changed = true;
            }
        }
        if (changed) {
            container.setChanged();
        }
        return changed;
    }
}
