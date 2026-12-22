package com.fiskmods.heroes.common.recipe;

import com.fiskmods.heroes.common.block.BlocksItemsModule;
import com.fiskmods.heroes.common.item.weapons.CompoundBowItem;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/** Original {@code RecipesBowRepair}: a broken compound bow and a string make it whole again, enchantments and all. */
public class BowRepairRecipe extends CustomRecipe {
    public BowRepairRecipe(ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    private static ItemStack brokenBow(CraftingContainer container) {
        ItemStack bow = ItemStack.EMPTY;
        int strings = 0;
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (bow.isEmpty() && stack.getItem() instanceof CompoundBowItem && CompoundBowItem.isBroken(stack)) {
                bow = stack;
            } else if (stack.is(Items.STRING)) {
                strings++;
            } else {
                return ItemStack.EMPTY;
            }
        }
        return strings == 1 ? bow : ItemStack.EMPTY;
    }

    @Override
    public boolean matches(CraftingContainer container, Level level) {
        return !brokenBow(container).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingContainer container, RegistryAccess access) {
        ItemStack bow = brokenBow(container).copy();
        if (!bow.isEmpty()) {
            CompoundBowItem.setBroken(bow, false);
        }
        return bow;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return BlocksItemsModule.BOW_REPAIR_SERIALIZER.get();
    }
}
