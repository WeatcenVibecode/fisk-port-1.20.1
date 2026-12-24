package com.fiskmods.heroes.common.block.alloy;

import com.fiskmods.heroes.common.block.BlocksItemsModule;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.function.Supplier;

/** Original {@code SHRecipes} alloys: two ingredients, in either slot, and blaze powder to melt them. */
public final class AlloyRecipes {
    public record Alloy(Supplier<Item> first, int firstCount, Supplier<Item> second, int secondCount,
                        Supplier<Item> result, int resultCount) {
        public ItemStack output() {
            return new ItemStack(result.get(), resultCount);
        }

        /** Whether the first ingredient lies in {@code a} and the second in {@code b}. */
        public boolean matches(ItemStack a, ItemStack b) {
            return a.is(first.get()) && a.getCount() >= firstCount && b.is(second.get()) && b.getCount() >= secondCount;
        }
    }

    private static final List<Alloy> ALLOYS = List.of(
            new Alloy(() -> Items.GOLD_INGOT, 1, BlocksItemsModule.TITANIUM_INGOT, 1,
                    BlocksItemsModule.GOLD_TITANIUM_INGOT, 1),
            new Alloy(BlocksItemsModule.RAW_VIBRANIUM, 1, () -> Items.IRON_INGOT, 1, BlocksItemsModule.VIBRANIUM_INGOT, 1),
            new Alloy(BlocksItemsModule.RAW_DWARF_STAR, 2, () -> Items.GOLD_INGOT, 1,
                    BlocksItemsModule.DWARF_STAR_ALLOY, 2),
            new Alloy(BlocksItemsModule.RAW_TUTRIDIUM, 2, () -> Items.EMERALD, 1, BlocksItemsModule.CRYSTALLINE_TUTRITE, 1),
            new Alloy(BlocksItemsModule.RAW_TUTRIDIUM, 2, BlocksItemsModule.OLIVINE, 1,
                    BlocksItemsModule.CRYSTALLINE_TUTRITE, 1),
            new Alloy(BlocksItemsModule.OLIVINE_DUST, 4, () -> Items.QUARTZ, 1, BlocksItemsModule.OLIVINE, 1));

    private AlloyRecipes() {}

    public static List<Alloy> all() {
        return ALLOYS;
    }

    public static Alloy find(ItemStack a, ItemStack b) {
        for (Alloy alloy : ALLOYS) {
            if (alloy.matches(a, b) || alloy.matches(b, a)) {
                return alloy;
            }
        }
        return null;
    }
}
