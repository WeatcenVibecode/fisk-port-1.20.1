package com.fiskmods.heroes.common.recipe;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.block.BlocksItemsModule;
import com.fiskmods.heroes.common.item.weapons.TrickArrowItem;
import com.fiskmods.heroes.common.projectile.TrickArrowType;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.Item;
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

/** The original's crafting that keeps what went in: vial and firework arrows. */
public final class CargoRecipes {
    private static final DeferredRegister<RecipeSerializer<?>> RECIPES =
            DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, FiskHeroesMod.MOD_ID);
    private static final RegistryObject<RecipeSerializer<Vial>> VIAL =
            RECIPES.register("vial_arrow", () -> new SimpleCraftingRecipeSerializer<>(Vial::new));
    private static final RegistryObject<RecipeSerializer<Firework>> FIREWORK =
            RECIPES.register("firework_arrow", () -> new SimpleCraftingRecipeSerializer<>(Firework::new));

    private CargoRecipes() {}

    public static void register(IEventBus modBus) {
        RECIPES.register(modBus);
    }

    /** A plain trick arrow and one other thing, which the arrow then carries. */
    private abstract static class Loading extends CustomRecipe {
        Loading(ResourceLocation id, CraftingBookCategory category) {
            super(id, category);
        }

        abstract boolean carries(ItemStack stack);

        abstract TrickArrowType makes();

        private ItemStack cargo(CraftingContainer inventory) {
            Item plain = BlocksItemsModule.arrow(TrickArrowType.NORMAL);
            ItemStack cargo = ItemStack.EMPTY;
            boolean arrow = false;
            for (int i = 0; i < inventory.getContainerSize(); i++) {
                ItemStack stack = inventory.getItem(i);
                if (stack.isEmpty()) {
                    continue;
                }
                if (stack.is(plain) && !arrow) {
                    arrow = true;
                } else if (carries(stack) && cargo.isEmpty()) {
                    cargo = stack;
                } else {
                    return ItemStack.EMPTY;
                }
            }
            return arrow ? cargo : ItemStack.EMPTY;
        }

        @Override
        public boolean matches(CraftingContainer inventory, Level level) {
            return !cargo(inventory).isEmpty();
        }

        @Override
        public ItemStack assemble(CraftingContainer inventory, RegistryAccess access) {
            ItemStack result = new ItemStack(BlocksItemsModule.arrow(makes()));
            TrickArrowItem.setCargo(result, cargo(inventory));
            return result;
        }

        @Override
        public boolean canCraftInDimensions(int width, int height) {
            return width * height >= 2;
        }
    }

    public static class Vial extends Loading {
        public Vial(ResourceLocation id, CraftingBookCategory category) {
            super(id, category);
        }

        @Override
        boolean carries(ItemStack stack) {
            return stack.is(Items.POTION) || stack.is(Items.SPLASH_POTION);
        }

        @Override
        TrickArrowType makes() {
            return TrickArrowType.VIAL;
        }

        @Override
        public RecipeSerializer<?> getSerializer() {
            return CargoRecipes.VIAL.get();
        }
    }

    public static class Firework extends Loading {
        public Firework(ResourceLocation id, CraftingBookCategory category) {
            super(id, category);
        }

        @Override
        boolean carries(ItemStack stack) {
            return stack.is(Items.FIREWORK_ROCKET);
        }

        @Override
        TrickArrowType makes() {
            return TrickArrowType.FIREWORK;
        }

        @Override
        public RecipeSerializer<?> getSerializer() {
            return CargoRecipes.FIREWORK.get();
        }
    }
}
