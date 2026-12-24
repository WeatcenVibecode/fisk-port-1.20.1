package com.fiskmods.heroes.common.recipe;

import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.network.ModNetwork;
import com.fiskmods.heroes.common.network.SyncHeroDataPacket;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Manages player-unlocked Suit Fabricator nodes, prerequisite checks, cosmic requirements, and material/XP deductions.
 */
public final class FabricatorUnlockManager {
    public static final String DATA_KEY_UNLOCKED = "fiskheroes:fabricator/unlocked";
    public static final ResourceLocation ITEM_TUTRIDIUM_GEM = ResourceLocation.tryBuild("fiskheroes", "tutridium_gem");
    public static final ResourceLocation ITEM_IRIDESCENT_GOLD = ResourceLocation.tryBuild("fiskheroes", "iridescent_gold");
    private static final String NBT_FALLBACK_KEY = "fiskheroes_fabricator_unlocked";

    public record CheckResult(boolean ok, String messageKey, List<ResourceLocation> missingNodes, Map<ResourceLocation, Integer> missingItems, int missingXpLevels) {
        public static CheckResult success() {
            return new CheckResult(true, "", Collections.emptyList(), Collections.emptyMap(), 0);
        }

        public static CheckResult failure(String messageKey) {
            return new CheckResult(false, messageKey, Collections.emptyList(), Collections.emptyMap(), 0);
        }
    }

    private FabricatorUnlockManager() {}

    public static Set<ResourceLocation> getUnlockedNodes(@Nullable IHeroData data) {
        if (data == null) {
            return Collections.emptySet();
        }
        Object raw = data.getRaw(DATA_KEY_UNLOCKED);
        return parseNodeSet(raw != null ? String.valueOf(raw) : "");
    }

    public static Set<ResourceLocation> getUnlockedNodes(@Nullable Player player) {
        if (player == null) {
            return Collections.emptySet();
        }
        Set<ResourceLocation> result = new LinkedHashSet<>();
        HeroDataProvider.get(player).ifPresent(data -> result.addAll(getUnlockedNodes(data)));
        if (result.isEmpty() && player.getPersistentData().contains(NBT_FALLBACK_KEY)) {
            result.addAll(parseNodeSet(player.getPersistentData().getString(NBT_FALLBACK_KEY)));
        }
        // Nodes the original opens by itself
        FabricatorRecipeRegistry.getAllNodes().stream()
                .filter(node -> node.isAutoUnlock() && node.getRequirements().isEmpty())
                .forEach(node -> result.add(node.getId()));
        return Collections.unmodifiableSet(result);
    }

    public static void setUnlockedNodes(IHeroData data, Set<ResourceLocation> unlocked) {
        data.set(DATA_KEY_UNLOCKED, serializeNodeSet(unlocked), true);
    }

    public static void setUnlockedNodes(Player player, Set<ResourceLocation> unlocked) {
        String encoded = serializeNodeSet(unlocked);
        player.getPersistentData().putString(NBT_FALLBACK_KEY, encoded);
        HeroDataProvider.get(player).ifPresent(data -> {
            data.set(DATA_KEY_UNLOCKED, encoded, true);
            if (player instanceof ServerPlayer sp && data.isDirty()) {
                ModNetwork.sendToPlayer(sp, new SyncHeroDataPacket(sp.getId(), data.popDirtyTag()));
            }
        });
    }

    public static void grantNode(IHeroData data, ResourceLocation nodeId) {
        Set<ResourceLocation> set = new LinkedHashSet<>(getUnlockedNodes(data));
        if (set.add(nodeId)) {
            setUnlockedNodes(data, set);
        }
    }

    public static void grantNode(Player player, ResourceLocation nodeId) {
        Set<ResourceLocation> set = new LinkedHashSet<>(getUnlockedNodes(player));
        if (set.add(nodeId)) {
            setUnlockedNodes(player, set);
        }
    }

    public static boolean arePrerequisitesMet(FabricatorNodeInfo node, Set<ResourceLocation> unlocked) {
        for (ResourceLocation req : node.getRequirements()) {
            if (!unlocked.contains(req)) {
                return false;
            }
        }
        return true;
    }

    public static List<ResourceLocation> getMissingPrerequisites(FabricatorNodeInfo node, Set<ResourceLocation> unlocked) {
        List<ResourceLocation> missing = new ArrayList<>();
        for (ResourceLocation req : node.getRequirements()) {
            if (!unlocked.contains(req)) {
                missing.add(req);
            }
        }
        return missing;
    }

    public static CheckResult canUnlock(
            FabricatorNodeInfo node,
            Set<ResourceLocation> unlocked,
            Map<ResourceLocation, Integer> availableItems,
            int playerXpLevels,
            boolean cosmicMachine,
            boolean creative
    ) {
        if (unlocked.contains(node.getId())) {
            return CheckResult.failure("gui.suit_database.unlocked");
        }
        if (creative) {
            return CheckResult.success();
        }
        if (node.isCosmicRequired() && !cosmicMachine) {
            return CheckResult.failure("gui.suit_database.cosmic");
        }
        List<ResourceLocation> missingReqs = getMissingPrerequisites(node, unlocked);
        if (!missingReqs.isEmpty()) {
            return new CheckResult(false, "gui.suit_database.missing.nodes", missingReqs, Collections.emptyMap(), 0);
        }

        Map<ResourceLocation, Integer> missingItems = new LinkedHashMap<>();
        if (node.getTutridiumCost() > 0) {
            int have = availableItems.getOrDefault(ITEM_TUTRIDIUM_GEM, 0);
            if (have < node.getTutridiumCost()) {
                missingItems.put(ITEM_TUTRIDIUM_GEM, node.getTutridiumCost() - have);
            }
        }
        if (node.getIridGoldCost() > 0) {
            int have = availableItems.getOrDefault(ITEM_IRIDESCENT_GOLD, 0);
            if (have < node.getIridGoldCost()) {
                missingItems.put(ITEM_IRIDESCENT_GOLD, node.getIridGoldCost() - have);
            }
        }
        int missingXp = Math.max(0, node.getXpLevelsCost() - playerXpLevels);
        if (!missingItems.isEmpty() || missingXp > 0) {
            return new CheckResult(false, "gui.suit_database.missing", Collections.emptyList(), missingItems, missingXp);
        }
        return CheckResult.success();
    }

    public static CheckResult canFabricate(
            SuitFabricatorRecipe recipe,
            @Nullable FabricatorNodeInfo node,
            Set<ResourceLocation> unlocked,
            Map<ResourceLocation, Integer> availableItems,
            boolean cosmicMachine,
            boolean creative
    ) {
        if (recipe.isCosmic() && !cosmicMachine) {
            return CheckResult.failure("gui.suit_fabricator.not_cosmic");
        }
        if (creative) {
            return CheckResult.success();
        }
        if (node != null && !unlocked.contains(node.getId())) {
            List<ResourceLocation> missing = new ArrayList<>();
            missing.add(node.getId());
            return new CheckResult(false, "gui.suit_database.missing.nodes", missing, Collections.emptyMap(), 0);
        }

        Map<ResourceLocation, Integer> missingItems = new LinkedHashMap<>();
        for (Map.Entry<ResourceLocation, Integer> cost : recipe.getItemCosts().entrySet()) {
            int have = availableItems.getOrDefault(cost.getKey(), 0);
            if (have < cost.getValue()) {
                missingItems.put(cost.getKey(), cost.getValue() - have);
            }
        }
        if (!missingItems.isEmpty()) {
            return new CheckResult(false, "gui.suit_fabricator.missing", Collections.emptyList(), missingItems, 0);
        }
        return CheckResult.success();
    }

    public static Map<ResourceLocation, Integer> countItems(Container... containers) {
        Map<ResourceLocation, Integer> counts = new LinkedHashMap<>();
        for (Container container : containers) {
            if (container == null) continue;
            for (int i = 0; i < container.getContainerSize(); i++) {
                ItemStack stack = container.getItem(i);
                if (!stack.isEmpty()) {
                    ResourceLocation key = BuiltInRegistries.ITEM.getKey(stack.getItem());
                    counts.merge(key, stack.getCount(), Integer::sum);
                }
            }
        }
        return counts;
    }

    public static boolean consumeItems(Map<ResourceLocation, Integer> costs, Container... containers) {
        Map<ResourceLocation, Integer> available = countItems(containers);
        for (Map.Entry<ResourceLocation, Integer> entry : costs.entrySet()) {
            if (available.getOrDefault(entry.getKey(), 0) < entry.getValue()) {
                return false;
            }
        }
        for (Map.Entry<ResourceLocation, Integer> entry : costs.entrySet()) {
            ResourceLocation targetId = entry.getKey();
            int remaining = entry.getValue();
            for (Container container : containers) {
                if (container == null || remaining <= 0) continue;
                for (int i = 0; i < container.getContainerSize() && remaining > 0; i++) {
                    ItemStack stack = container.getItem(i);
                    if (!stack.isEmpty() && targetId.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()))) {
                        int take = Math.min(remaining, stack.getCount());
                        stack.shrink(take);
                        if (stack.isEmpty()) {
                            container.setItem(i, ItemStack.EMPTY);
                        }
                        remaining -= take;
                    }
                }
                container.setChanged();
            }
        }
        return true;
    }

    private static Set<ResourceLocation> parseNodeSet(String raw) {
        if (raw == null || raw.isBlank()) {
            return Collections.emptySet();
        }
        Set<ResourceLocation> set = new LinkedHashSet<>();
        for (String part : raw.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                ResourceLocation rl = ResourceLocation.tryParse(trimmed);
                if (rl != null) {
                    set.add(rl);
                }
            }
        }
        return set;
    }

    private static String serializeNodeSet(Set<ResourceLocation> nodes) {
        if (nodes == null || nodes.isEmpty()) {
            return "";
        }
        List<String> sorted = new ArrayList<>(nodes.size());
        for (ResourceLocation id : nodes) {
            sorted.add(id.toString());
        }
        Collections.sort(sorted);
        return String.join(",", sorted);
    }
}
