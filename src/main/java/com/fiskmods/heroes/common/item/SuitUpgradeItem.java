package com.fiskmods.heroes.common.item;

import net.minecraft.world.item.Item;

/** One of the five Suit Upgrades; {@code tier} 0..4 raises an augment from that level to the next. */
public class SuitUpgradeItem extends Item {
    public final int tier;

    public SuitUpgradeItem(int tier, Properties properties) {
        super(properties);
        this.tier = tier;
    }
}
