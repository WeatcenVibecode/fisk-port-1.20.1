package com.fiskmods.heroes.common.recipe;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.hero.FabricatorNodeDefinition;
import com.fiskmods.heroes.common.hero.FabricatorRegistry;
import com.fiskmods.heroes.pack.HeroPackLoader;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Central registry wiring all 102 FabricatorRegistry nodes and their 67 SuitFabricatorRecipe definitions.
 */
public final class FabricatorRecipeRegistry {
    private static volatile Map<ResourceLocation, FabricatorNodeInfo> NODES = Collections.emptyMap();
    private static volatile Map<ResourceLocation, SuitFabricatorRecipe> RECIPES_BY_SUIT = Collections.emptyMap();
    private static volatile boolean loaded = false;

    private FabricatorRecipeRegistry() {}

    public static synchronized void reload() {
        if (FabricatorRegistry.size() == 0) {
            HeroPackLoader.loadFromClasspath();
        }

        Map<ResourceLocation, SuitFabricatorRecipe> recipes = new LinkedHashMap<>();
        Map<ResourceLocation, FabricatorNodeInfo> nodes = new LinkedHashMap<>();

        for (FabricatorNodeDefinition def : FabricatorRegistry.getAll()) {
            ResourceLocation id = def.getId();
            boolean cosmicRecipe = false;

            if (def.getSuit() != null) {
                ResourceLocation suitId = def.getSuit();
                SuitFabricatorRecipe recipe = loadRecipeFromClasspath(id, suitId);
                if (recipe != null) {
                    recipes.put(suitId, recipe);
                    cosmicRecipe = recipe.isCosmic();
                }
            }
            nodes.put(id, FabricatorNodeInfo.fromDefinition(def, cosmicRecipe));
        }

        RECIPES_BY_SUIT = Collections.unmodifiableMap(recipes);
        NODES = Collections.unmodifiableMap(nodes);
        loaded = true;
        FiskHeroesMod.LOGGER.info("[FiskHeroes] Wired {} fabricator nodes and {} suit fabricator recipes",
                NODES.size(), RECIPES_BY_SUIT.size());
    }

    public static void ensureLoaded() {
        if (!loaded || NODES.isEmpty()) {
            reload();
        }
    }

    @Nullable
    private static SuitFabricatorRecipe loadRecipeFromClasspath(ResourceLocation nodeId, ResourceLocation suitId) {
        String path = "assets/" + nodeId.getNamespace() + "/data/fabricator/recipes/" + nodeId.getPath() + ".json";
        try {
            String raw = HeroPackLoader.readClasspathResource(path);
            if (raw == null && !nodeId.equals(suitId)) {
                String altPath = "assets/" + suitId.getNamespace() + "/data/fabricator/recipes/" + suitId.getPath() + ".json";
                raw = HeroPackLoader.readClasspathResource(altPath);
            }
            if (raw == null) {
                return null;
            }
            JsonObject obj = JsonParser.parseString(raw).getAsJsonObject();
            return SuitFabricatorRecipe.fromJson(nodeId, suitId, obj);
        } catch (IOException e) {
            FiskHeroesMod.LOGGER.error("[FiskHeroes] Failed loading fabricator recipe {}: {}", path, e.getMessage());
            return null;
        }
    }

    @Nullable
    public static FabricatorNodeInfo getNode(ResourceLocation id) {
        ensureLoaded();
        return id == null ? null : NODES.get(id);
    }

    public static Collection<FabricatorNodeInfo> getAllNodes() {
        ensureLoaded();
        return NODES.values();
    }

    public static List<FabricatorNodeInfo> getSortedNodes() {
        ensureLoaded();
        List<FabricatorNodeInfo> list = new ArrayList<>(NODES.values());
        list.sort(Comparator.comparing((FabricatorNodeInfo n) -> n.isSuitNode() ? 1 : 0)
                .thenComparing(n -> n.getId().toString()));
        return list;
    }

    @Nullable
    public static SuitFabricatorRecipe getRecipeForSuit(ResourceLocation suitId) {
        ensureLoaded();
        return suitId == null ? null : RECIPES_BY_SUIT.get(suitId);
    }

    public static Collection<SuitFabricatorRecipe> getAllRecipes() {
        ensureLoaded();
        return RECIPES_BY_SUIT.values();
    }

    public static int nodeCount() {
        ensureLoaded();
        return NODES.size();
    }

    public static int recipeCount() {
        ensureLoaded();
        return RECIPES_BY_SUIT.size();
    }
}
