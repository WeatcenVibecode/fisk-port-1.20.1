package com.fiskmods.heroes.common.event;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.block.BlocksItemsModule;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.HeroRegistry;
import com.fiskmods.heroes.common.item.weapons.TrickArrowItem;
import com.fiskmods.heroes.common.recipe.FabricatorNodeInfo;
import com.fiskmods.heroes.common.recipe.FabricatorRecipeRegistry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Set;

/** The original {@code SHAchievements}, as advancements with the same conditions. */
@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID)
public final class Achievements {
    private static final String ARROWS = "fiskheroesArrows";

    private Achievements() {}

    public static void grant(Player player, String name) {
        if (!(player instanceof ServerPlayer server)) {
            return;
        }
        var advancement = server.server.getAdvancements()
                .getAdvancement(new ResourceLocation(FiskHeroesMod.MOD_ID, name));
        if (advancement != null && !server.getAdvancements().getOrStartProgress(advancement).isDone()) {
            server.getAdvancements().award(advancement, "done");
        }
    }

    private static boolean holds(net.minecraft.world.Container grid, net.minecraft.world.item.Item item) {
        for (int i = 0; i < grid.getContainerSize(); i++) {
            if (grid.getItem(i).is(item)) {
                return true;
            }
        }
        return false;
    }

    @SubscribeEvent
    public static void onCrafted(PlayerEvent.ItemCraftedEvent event) {
        Player player = event.getEntity();
        ItemStack made = event.getCrafting();
        net.minecraft.world.Container grid = event.getInventory();
        if (made.is(BlocksItemsModule.SUIT_FABRICATOR.get().asItem())) {
            grant(player, "suit_fabricator");
        } else if (made.is(BlocksItemsModule.SUIT_ITERATOR.get().asItem())) {
            grant(player, "suit_iterator");
        } else if (made.is(BlocksItemsModule.COSMIC_SUIT_FABRICATOR.get().asItem())) {
            grant(player, "cosmic_fabricator");
        } else if (made.is(BlocksItemsModule.MASONRY_OVEN.get().asItem())) {
            grant(player, "masonry_oven");
        } else if (made.is(item("gameboii"))) {
            if (!holds(grid, item("gameboii")) && !holds(grid, item("gameboii_cartridge"))) {
                grant(player, "gameboii");
            }
        } else if (made.is(BlocksItemsModule.TACHYON_DEVICE.get()) || made.is(BlocksItemsModule.TACHYON_PROTOTYPE.get())) {
            // A recharge is not a construction
            if (!holds(grid, BlocksItemsModule.UNSTABLE_QUANTUM_MATTER.get().asItem())) {
                grant(player, "tachyons");
            }
        } else if (made.is(BlocksItemsModule.DISPLAY_CASE.get().asItem())) {
            if (holds(grid, BlocksItemsModule.DISPLAY_CASE.get().asItem())) {
                grant(player, "display_case");
            }
        } else if (made.getItem() instanceof TrickArrowItem arrow && player instanceof ServerPlayer) {
            CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
            CompoundTag counts = persisted.getCompound(ARROWS);
            String type = arrow.type().getId();
            counts.putInt(type, Math.min(32, counts.getInt(type) + Math.max(1, made.getCount())));
            persisted.put(ARROWS, counts);
            player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
            if (java.util.Arrays.stream(com.fiskmods.heroes.common.projectile.TrickArrowType.values())
                    .filter(t -> BlocksItemsModule.arrow(t) != null).allMatch(t -> counts.getInt(t.getId()) >= 32)) {
                grant(player, "all_arrows");
            }
        }
    }

    private static net.minecraft.world.item.Item item(String id) {
        return ForgeRegistries.ITEMS.getValue(new ResourceLocation(FiskHeroesMod.MOD_ID, id));
    }

    /** After an unlock at the database: the first suit, the first of tier 10, the lot of them. */
    public static void unlocked(Player player, Set<ResourceLocation> nodes) {
        int highest = 0;
        boolean any = false;
        boolean all = true;
        for (FabricatorNodeInfo node : FabricatorRecipeRegistry.getAllNodes()) {
            Hero hero = node.isSuitNode() ? HeroRegistry.get(node.getSuitId()) : null;
            if (hero == null || hero.isHidden()) {
                continue;
            }
            if (nodes.contains(node.getId())) {
                any = true;
                highest = Math.max(highest, hero.getTier());
            } else if (hero.getId().getNamespace().equals(FiskHeroesMod.MOD_ID)) {
                all = false;
            }
        }
        if (any) {
            grant(player, "tier1");
        }
        if (highest >= 10) {
            grant(player, "tier10");
        }
        if (any && all) {
            grant(player, "all_suits");
        }
    }

    private static boolean wears(LivingEntity entity, String... suits) {
        Hero hero = HeroHelper.getHero(entity);
        if (hero == null) {
            return false;
        }
        String path = hero.base().getId().getPath();
        return java.util.Arrays.asList(suits).contains(path);
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (event.getSource().getEntity() instanceof ServerPlayer killer) {
            if (dead.getType() == com.fiskmods.heroes.common.entity.EntitiesWorldModule.CREETLE.get()) {
                grant(killer, "kill_creetle");
            }
            if (wears(killer, "captain_america") && wears(dead, "deadpool_xmen")) {
                grant(killer, "language");
            }
        }
        if (dead instanceof ServerPlayer player && wears(player, "falcon", "captain_america_sam")
                && (event.getSource().is(DamageTypeTags.IS_FALL) || event.getSource().is(DamageTypes.FLY_INTO_WALL))
                && HeroDataProvider.get(player)
                        .map(d -> d.getFloat("fiskheroes:flight_boost_timer") > 0).orElse(false)) {
            grant(player, "glide_faceplant");
        }
    }

    @SubscribeEvent
    public static void onDamage(LivingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getSource().is(DamageTypeTags.IS_FALL)) {
            float left = player.getHealth() - event.getAmount();
            if (left > 0 && left <= 1 && wears(player, "deadpool_xmen")) {
                grant(player, "landing");
            }
        }
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        String to = event.getTo().location().toString();
        if (to.equals("fiskheroes:moon")) {
            grant(event.getEntity(), "moon");
        } else if (to.equals("fiskheroes:quantum_realm")) {
            grant(event.getEntity(), "quantum_realm");
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || player.tickCount % 20 != 0) {
            return;
        }
        if (com.fiskmods.heroes.common.speed.SpeedBars.max(player) >= 20) {
            grant(player, "kmph1000");
        }
        if (com.fiskmods.heroes.common.speed.SpeedExperience.level(player) >= 30) {
            grant(player, "max_speed");
        }
        // Every harmful effect the mod has, at once
        var harmful = ForgeRegistries.MOB_EFFECTS.getEntries().stream()
                .filter(e -> e.getKey().location().getNamespace().equals(FiskHeroesMod.MOD_ID))
                .map(java.util.Map.Entry::getValue)
                .filter(e -> e.getCategory() == MobEffectCategory.HARMFUL).toList();
        if (!harmful.isEmpty() && harmful.stream().allMatch((MobEffect e) -> player.hasEffect(e))) {
            grant(player, "all_debuffs");
        }
    }

    /** A sign that says bAtFiSh. */
    @SubscribeEvent
    public static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer player
                && event.getLevel().getBlockEntity(event.getPos()) instanceof SignBlockEntity sign) {
            for (var side : new boolean[]{true, false}) {
                for (var line : (side ? sign.getFrontText() : sign.getBackText()).getMessages(false)) {
                    if (line.getString().matches("bAtFiSh|BaTfIsH")) {
                        grant(player, "secret");
                    }
                }
            }
        }
    }
}
