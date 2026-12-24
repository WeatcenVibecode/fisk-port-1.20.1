package com.fiskmods.heroes.common.recipe;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.block.BlocksItemsModule;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroRegistry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The deeds some nodes of the fabricator ask for before they can be bought (original {@code criteria} of the node
 * files).
 */
@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID)
public final class FabricatorCriteria {
    private static final String TAG = "fiskheroesCriteria";

    private static final Map<String, List<String>> DEEDS = Map.of(
            "wakanda", List.of("heart_shaped_herb"),
            "archery", List.of("bow", "quiver"),
            "vibranium", List.of("ore", "alloy"),
            "marksmanship", List.of("sniper"),
            "cosmic", List.of("nexus"));

    /** Original {@code max>=N} of the tier nodes: the highest suit tier that has to be unlocked already. */
    private static final Map<String, Integer> TIERS = Map.of(
            "tier2_3", 1, "tier4_5", 3, "tier6_7", 5, "tier8_9", 7, "tier10", 9);

    private FabricatorCriteria() {}

    /** The language key of the first thing still to be done for {@code node}, or null when nothing is. */
    public static String missing(Player player, ResourceLocation node, Set<ResourceLocation> unlocked) {
        String name = node.getPath();
        Integer tier = TIERS.get(name);
        if (tier != null && highestTier(unlocked) < tier) {
            return "node.fiskheroes." + name + ".tier.desc";
        }
        CompoundTag done = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(TAG);
        for (String deed : DEEDS.getOrDefault(name, List.of())) {
            if (!done.getBoolean(name + "." + deed)) {
                return "node.fiskheroes." + name + "." + deed + ".desc";
            }
        }
        return null;
    }

    /** The deeds done, as the database screen reads them on the client. */
    public static final String KEY_DONE = "fiskheroes:deeds";

    /** One thing a node asks for besides its price: a deed, or for a tier node the tier before it. */
    public record Condition(String key, String text, int tier) {}

    public static List<Condition> conditions(ResourceLocation node) {
        String name = node.getPath();
        List<Condition> list = new java.util.ArrayList<>();
        Integer tier = TIERS.get(name);
        if (tier != null) {
            list.add(new Condition(name + ".tier", "node.fiskheroes." + name + ".tier.desc", tier));
        }
        for (String deed : DEEDS.getOrDefault(name, List.of())) {
            list.add(new Condition(name + "." + deed, "node.fiskheroes." + name + "." + deed + ".desc", 0));
        }
        return list;
    }

    public static boolean isDone(Condition condition, String done, Set<ResourceLocation> unlocked) {
        return condition.tier() > 0 ? highestTier(unlocked) >= condition.tier()
                : ("," + done + ",").contains("," + condition.key() + ",");
    }

    /** Puts what the player has done into their synced data. */
    public static void sync(Player player) {
        String done = String.join(",", player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG)
                .getCompound(TAG).getAllKeys());
        com.fiskmods.heroes.common.data.HeroDataProvider.get(player).ifPresent(data -> data.set(KEY_DONE, done, true));
    }

    private static int highestTier(Set<ResourceLocation> unlocked) {
        int highest = 0;
        for (ResourceLocation id : unlocked) {
            FabricatorNodeInfo node = FabricatorRecipeRegistry.getNode(id);
            Hero hero = node != null && node.getSuitId() != null ? HeroRegistry.get(node.getSuitId()) : null;
            if (hero != null) {
                highest = Math.max(highest, hero.getTier());
            }
        }
        return highest;
    }

    private static void complete(Player player, String deed) {
        CompoundTag data = player.getPersistentData();
        CompoundTag persisted = data.getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag done = persisted.getCompound(TAG);
        done.putBoolean(deed, true);
        persisted.put(TAG, done);
        data.put(Player.PERSISTED_NBT_TAG, persisted);
        sync(player);
    }

    @SubscribeEvent
    public static void onCrafted(PlayerEvent.ItemCraftedEvent event) {
        if (event.getCrafting().is(BlocksItemsModule.COMPOUND_BOW.get())) {
            complete(event.getEntity(), "archery.bow");
        } else if (event.getCrafting().is(BlocksItemsModule.QUIVER.get())) {
            complete(event.getEntity(), "archery.quiver");
        }
    }

    @SubscribeEvent
    public static void onSmelted(PlayerEvent.ItemSmeltedEvent event) {
        if (event.getSmelting().is(BlocksItemsModule.VIBRANIUM_INGOT.get())) {
            complete(event.getEntity(), "vibranium.alloy");
        }
    }

    @SubscribeEvent
    public static void onBroken(BlockEvent.BreakEvent event) {
        if (event.getState().is(BlocksItemsModule.VIBRANIUM_ORE.get())
                || event.getState().is(BlocksItemsModule.DEEPSLATE_VIBRANIUM_ORE.get())) {
            complete(event.getPlayer(), "vibranium.ore");
        }
        // Only a herb a farmer has brought to its last stage counts
        if (event.getState().is(BlocksItemsModule.HEART_SHAPED_HERB_PLANT.get())
                && !event.getState().getValue(com.fiskmods.heroes.common.block.HeartShapedHerbBlock.WILD)
                && event.getState().getValue(com.fiskmods.heroes.common.block.HeartShapedHerbBlock.AGE) == 4
                && !event.getState().getValue(com.fiskmods.heroes.common.block.HeartShapedHerbBlock.IMPOTENT)) {
            complete(event.getPlayer(), "wakanda.heart_shaped_herb");
        }
    }

    /** Standing inside the Eternity Nexus. */
    @SubscribeEvent
    public static void onTick(net.minecraftforge.event.TickEvent.PlayerTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END || event.player.tickCount % 20 != 0
                || !(event.player instanceof net.minecraft.server.level.ServerPlayer player)) {
            return;
        }
        if (player.serverLevel().structureManager().getStructureWithPieceAt(player.blockPosition(),
                com.fiskmods.heroes.common.world.nexus.EternityNexus.KEY).isValid()) {
            complete(player, "cosmic.nexus");
        }
    }

    /** An arrow hit from 70 blocks away or more. */
    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        if (event.getSource().getDirectEntity() instanceof AbstractArrow
                && event.getSource().getEntity() instanceof Player player
                && player.distanceTo(event.getEntity()) >= 70.0f) {
            complete(player, "marksmanship.sniper");
        }
    }
}
