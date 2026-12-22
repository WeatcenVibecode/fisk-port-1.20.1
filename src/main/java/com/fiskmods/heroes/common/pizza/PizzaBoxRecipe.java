package com.fiskmods.heroes.common.pizza;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.block.BlocksItemsModule;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.level.Level;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Original {@code RecipesPizzaBox}: eight paper round a pizza, which keeps its toppings. */
public class PizzaBoxRecipe extends CustomRecipe {
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, FiskHeroesMod.MOD_ID);
    private static final RegistryObject<RecipeSerializer<PizzaBoxRecipe>> SERIALIZER =
            SERIALIZERS.register("pizza_boxing", () -> new SimpleCraftingRecipeSerializer<>(PizzaBoxRecipe::new));

    public PizzaBoxRecipe(ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    public static void register(IEventBus modBus) {
        SERIALIZERS.register(modBus);
    }

    @Override
    public boolean matches(CraftingContainer grid, Level level) {
        if (grid.getWidth() != 3 || grid.getHeight() != 3) {
            return false;
        }
        for (int i = 0; i < 9; i++) {
            if (!grid.getItem(i).is(i == 4 ? BlocksItemsModule.PIZZA_ITEM.get() : Items.PAPER)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack assemble(CraftingContainer grid, RegistryAccess access) {
        ItemStack box = new ItemStack(BlocksItemsModule.BOXED_PIZZA_ITEM.get());
        box.getOrCreateTag().put("Pizza", Pizza.toppings(grid.getItem(4)));
        return box;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width >= 3 && height >= 3;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return SERIALIZER.get();
    }
}
