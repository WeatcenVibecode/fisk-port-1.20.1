package com.fiskmods.heroes.common.recipe;

import com.fiskmods.heroes.common.block.BlocksItemsModule;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroRegistry;
import com.fiskmods.heroes.common.item.SuperheroArmorItem;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Custom 1.20.1 recipe representing Suit Fabrication in the Suit Fabricator / Cosmic Suit Fabricator.
 */
public class SuitFabricatorRecipe implements Recipe<Container> {
    private final ResourceLocation id;
    private final ResourceLocation suitId;
    private final boolean cosmic;
    private final Map<ResourceLocation, Integer> itemCosts;

    public SuitFabricatorRecipe(ResourceLocation id, ResourceLocation suitId, boolean cosmic, Map<ResourceLocation, Integer> itemCosts) {
        this.id = id;
        this.suitId = suitId;
        this.cosmic = cosmic;
        this.itemCosts = Collections.unmodifiableMap(new LinkedHashMap<>(itemCosts));
    }

    public ResourceLocation getSuitId() {
        return suitId;
    }

    public boolean isCosmic() {
        return cosmic;
    }

    public Map<ResourceLocation, Integer> getItemCosts() {
        return itemCosts;
    }

    public int getTotalMaterialCount() {
        int sum = 0;
        for (int count : itemCosts.values()) {
            sum += count;
        }
        return sum;
    }

    public List<ItemStack> createOutputPieces() {
        Hero hero = HeroRegistry.get(suitId);
        if (hero == null) {
            return Collections.emptyList();
        }
        List<ItemStack> pieces = new ArrayList<>();
        for (EquipmentSlot slot : hero.getRequiredSlots()) {
            ItemStack piece = SuperheroArmorItem.createSuitPiece(hero, slot);
            if (!piece.isEmpty()) {
                pieces.add(piece);
            }
        }
        return pieces;
    }

    @Override
    public boolean matches(Container container, Level level) {
        for (Map.Entry<ResourceLocation, Integer> entry : itemCosts.entrySet()) {
            ResourceLocation reqId = entry.getKey();
            int needed = entry.getValue();
            int found = 0;
            for (int i = 0; i < container.getContainerSize(); i++) {
                ItemStack stack = container.getItem(i);
                if (!stack.isEmpty()) {
                    ResourceLocation stackId = BuiltInRegistries.ITEM.getKey(stack.getItem());
                    if (reqId.equals(stackId)) {
                        found += stack.getCount();
                    }
                }
            }
            if (found < needed) {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack assemble(Container container, RegistryAccess registryAccess) {
        return getResultItem(registryAccess).copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(RegistryAccess registryAccess) {
        List<ItemStack> pieces = createOutputPieces();
        return pieces.isEmpty() ? ItemStack.EMPTY : pieces.get(0);
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> list = NonNullList.create();
        for (ResourceLocation itemId : itemCosts.keySet()) {
            Item item = BuiltInRegistries.ITEM.get(itemId);
            if (item != Items.AIR) {
                list.add(Ingredient.of(item));
            }
        }
        return list;
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return BlocksItemsModule.SUIT_FABRICATOR_RECIPE_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return BlocksItemsModule.SUIT_FABRICATOR_RECIPE_TYPE.get();
    }

    public static SuitFabricatorRecipe fromJson(ResourceLocation id, ResourceLocation suitId, JsonObject json) {
        boolean cosmic = GsonHelper.getAsBoolean(json, "isCosmic", false);
        Map<ResourceLocation, Integer> costs = new LinkedHashMap<>();
        if (json.has("items") && json.get("items").isJsonObject()) {
            JsonObject itemsObj = json.getAsJsonObject("items");
            for (Map.Entry<String, JsonElement> entry : itemsObj.entrySet()) {
                ResourceLocation itemId = entry.getKey().contains(":")
                        ? ResourceLocation.tryParse(entry.getKey())
                        : ResourceLocation.tryBuild("fiskheroes", entry.getKey());
                int count = entry.getValue().getAsInt();
                if (itemId != null && count > 0) {
                    costs.put(itemId, count);
                }
            }
        }
        return new SuitFabricatorRecipe(id, suitId, cosmic, costs);
    }

    public static final class Type implements RecipeType<SuitFabricatorRecipe> {
        public static final Type INSTANCE = new Type();
        private Type() {}
    }

    public static final class Serializer implements RecipeSerializer<SuitFabricatorRecipe> {
        public static final Serializer INSTANCE = new Serializer();
        private Serializer() {}

        @Override
        public SuitFabricatorRecipe fromJson(ResourceLocation recipeId, JsonObject json) {
            ResourceLocation suitId = json.has("suit")
                    ? ResourceLocation.tryParse(GsonHelper.getAsString(json, "suit"))
                    : recipeId;
            if (suitId == null) {
                suitId = recipeId;
            }
            return SuitFabricatorRecipe.fromJson(recipeId, suitId, json);
        }

        @Override
        @Nullable
        public SuitFabricatorRecipe fromNetwork(ResourceLocation recipeId, FriendlyByteBuf buf) {
            ResourceLocation suitId = buf.readResourceLocation();
            boolean cosmic = buf.readBoolean();
            int size = buf.readVarInt();
            Map<ResourceLocation, Integer> costs = new LinkedHashMap<>();
            for (int i = 0; i < size; i++) {
                costs.put(buf.readResourceLocation(), buf.readVarInt());
            }
            return new SuitFabricatorRecipe(recipeId, suitId, cosmic, costs);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, SuitFabricatorRecipe recipe) {
            buf.writeResourceLocation(recipe.suitId);
            buf.writeBoolean(recipe.cosmic);
            buf.writeVarInt(recipe.itemCosts.size());
            for (Map.Entry<ResourceLocation, Integer> entry : recipe.itemCosts.entrySet()) {
                buf.writeResourceLocation(entry.getKey());
                buf.writeVarInt(entry.getValue());
            }
        }
    }
}
