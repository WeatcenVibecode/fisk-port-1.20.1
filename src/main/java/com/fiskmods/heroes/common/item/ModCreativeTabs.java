package com.fiskmods.heroes.common.item;

import com.fiskmods.fisktag.SideModulesBootstrap;
import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.block.BlocksItemsModule;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class ModCreativeTabs {
    private static final EquipmentSlot[] ARMOR_ORDER = {
            EquipmentSlot.HEAD,
            EquipmentSlot.CHEST,
            EquipmentSlot.LEGS,
            EquipmentSlot.FEET
    };

    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, FiskHeroesMod.MOD_ID);

    public static final RegistryObject<CreativeModeTab> FISK_HEROES_TAB = TABS.register("fiskheroes", () ->
            CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.fiskheroes"))
                    .icon(() -> {
                        Hero cap = HeroRegistry.get(new ResourceLocation(FiskHeroesMod.MOD_ID, "captain_america"));
                        return cap != null
                                ? SuperheroArmorItem.createSuitPiece(cap, EquipmentSlot.CHEST)
                                : new ItemStack(ModItems.SUPERHERO_CHESTPLATE.get());
                    })
                    .displayItems((params, output) -> {
                        for (Hero hero : sortedVisibleHeroes()) {
                            for (EquipmentSlot slot : ARMOR_ORDER) {
                                if (hero.getRequiredSlots().contains(slot)) {
                                    output.accept(SuperheroArmorItem.createSuitPiece(hero, slot));
                                }
                            }
                        }
                    })
                    .build()
    );

    /** The original's other tabs, in its order. */
    public enum Tab {
        ITEMS("items", "tutridium_gem"), BLOCKS("blocks", "tutridium_block"), EQUIPMENT("equipment", "captain_americas_shield"),
        ARCHERY("archery", "compound_bow"), FIREARMS("firearms", "bullet"), DISPLAY("display", "display_stand");

        final String id, icon;

        Tab(String id, String icon) {
            this.id = id;
            this.icon = icon;
        }
    }

    private static final java.util.Set<String> EQUIPMENT = java.util.Set.of("flash_ring", "mini_suit", "velocity_nine",
            "tachyon_prototype", "tachyon_device", "tutridium_pickaxe", "tutridium_shovel", "tachyon_battery",
            "subatomic_battery", "electromagnet_attachment", "captain_americas_shield", "katana", "chokuto", "scimitar",
            "tactical_tonfa", "bo_staff", "ruptures_scythe", "cold_gun", "heat_gun", "rip_hunters_gun", "chronos_rifle",
            "grappling_gun", "gameboii");
    private static final java.util.Set<String> FIREARMS = java.util.Set.of("desert_eagle", "beretta_93r", "ammo_bag", "bullet");

    static {
        String before = "fiskheroes";
        for (Tab tab : Tab.values()) {
            String after = before;
            TABS.register(tab.id, () -> CreativeModeTab.builder()
                    .withTabsBefore(new ResourceLocation(FiskHeroesMod.MOD_ID, after))
                    .title(Component.translatable("itemGroup.fiskheroes." + tab.id))
                    .icon(() -> new ItemStack(net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(
                            new ResourceLocation(FiskHeroesMod.MOD_ID, tab.icon))))
                    .displayItems((params, output) -> addMiscItems(tab, output::accept))
                    .build());
            before = tab.id;
        }
    }

    static Tab tabOf(Item item) {
        var key = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(item);
        String id = key == null ? "" : key.getPath();
        if (id.equals("compound_bow") || id.equals("quiver") || id.startsWith("arrow_")) {
            return Tab.ARCHERY;
        }
        if (FIREARMS.contains(id)) {
            return Tab.FIREARMS;
        }
        if (EQUIPMENT.contains(id)) {
            return Tab.EQUIPMENT;
        }
        if (item instanceof com.fiskmods.heroes.common.block.DisplayStandItem || id.contains("display")) {
            return Tab.DISPLAY;
        }
        return item instanceof net.minecraft.world.item.BlockItem
                && !(item instanceof net.minecraft.world.item.ItemNameBlockItem) ? Tab.BLOCKS : Tab.ITEMS;
    }

    /**
     * Builds the 9-column creative tab layout with two suits per row separated by an empty center column:
     * {@code [HEAD, CHEST, LEGS, FEET] | EMPTY | [HEAD, CHEST, LEGS, FEET]}.
     * Missing suit pieces stay blank so armor columns remain aligned.
     */
    /** Which look of a suit the suits tab shows, by the suit's id (original {@code CREATIVE_TAB_ALT}). */
    private static final java.util.Map<net.minecraft.resources.ResourceLocation, Integer> LOOKS = new java.util.HashMap<>();

    private static boolean suitsTabOpen;

    /** Told by the creative screen as tabs are picked. */
    public static void setSuitsTabOpen(boolean open) {
        suitsTabOpen = open;
    }

    public static boolean isSuitsTabOpen() {
        return suitsTabOpen;
    }

    public static Hero shownLook(Hero hero) {
        List<Hero> looks = com.fiskmods.heroes.common.hero.HeroRegistry.looks(hero);
        return looks.get(Math.floorMod(LOOKS.getOrDefault(hero.base().getId(), 0), looks.size()));
    }

    /** The next (or the previous) look of the suit. */
    public static Hero cycleLook(Hero hero, int step) {
        LOOKS.merge(hero.base().getId(), step, Integer::sum);
        return shownLook(hero.base());
    }

    public static List<ItemStack> buildSpacedDisplayItems() {
        List<ItemStack> items = new ArrayList<>();
        List<Hero> heroes = sortedVisibleHeroes();
        for (int i = 0; i < heroes.size(); i++) {
            Hero hero = heroes.get(i);
            hero = shownLook(hero);
            List<EquipmentSlot> required = hero.getRequiredSlots();
            for (EquipmentSlot slot : ARMOR_ORDER) {
                items.add(required.contains(slot)
                        ? SuperheroArmorItem.createSuitPiece(hero, slot)
                        : ItemStack.EMPTY);
            }
            if ((i & 1) == 0) {
                // Center separator column between left and right suits
                items.add(ItemStack.EMPTY);
            }
        }
        // Pad the rest of the row if there is an odd number of heroes so misc items start on a fresh row
        int rem = items.size() % 9;
        if (rem != 0) {
            for (int i = rem; i < 9; i++) {
                items.add(ItemStack.EMPTY);
            }
        }
        return items;
    }

    /** A tab's items, with each variant of those that have them. */
    private static void addMiscItems(Tab tab, java.util.function.Consumer<ItemStack> output) {
        List<Item> all = new ArrayList<>(BlocksItemsModule.getAllItems());
        all.addAll(SideModulesBootstrap.getAllItems());
        for (Item item : all) {
            if (tabOf(item) != tab) {
                continue;
            }
            if (item instanceof com.fiskmods.heroes.common.bullet.BulletItem bullet) {
                bullet.variants().forEach(output);
                continue;
            }
            if (item instanceof com.fiskmods.heroes.common.block.DisplayStandItem standItem
                    && standItem.getBlock() instanceof com.fiskmods.heroes.common.block.DisplayStandBlock stand) {
                for (int i = 0; i < stand.variants(); i++) {
                    output.accept(stand.stack(i));
                }
                continue;
            }
            if (item instanceof MiniSuitItem) {
                sortedVisibleHeroes().stream().filter(hero -> hero.getKeyBinds().stream()
                                .anyMatch(def -> "MINIATURIZE_SUIT".equals(def.id())))
                        .forEach(hero -> output.accept(MiniSuitItem.of(hero)));
                continue;
            }
            output.accept(new ItemStack(item));
            // Original ItemQuiver.getSubItems: the automatic one beside the plain
            if (item instanceof com.fiskmods.heroes.common.item.weapons.QuiverItem) {
                ItemStack auto = new ItemStack(item);
                com.fiskmods.heroes.common.item.weapons.QuiverItem.setAuto(auto, true);
                output.accept(auto);
            }
            // Original ItemCapsShield.getSubItems: the returning, electromagnetic shield is listed too
            if (item instanceof com.fiskmods.heroes.common.item.weapons.CapsShieldItem) {
                ItemStack returning = new ItemStack(item);
                com.fiskmods.heroes.common.item.weapons.CapsShieldItem.setElectromagnetic(returning, true);
                output.accept(returning);
            }
        }
        if (tab != Tab.FIREARMS) {
            return;
        }
        // The FiskTag weapons of hero packs are all the one item, told apart by their tag
        for (var weapon : com.fiskmods.fisktag.FiskTagConfigRegistry.getAllWeapons()) {
            if (weapon.id().indexOf(':') >= 0) {
                ItemStack stack = new ItemStack(com.fiskmods.fisktag.FiskTagItems.WEAPON.get());
                stack.getOrCreateTag().putString(com.fiskmods.fisktag.FiskTagWeaponItem.TAG_TYPE, weapon.id());
                output.accept(stack);
            }
        }
    }

    private static List<Hero> sortedVisibleHeroes() {
        List<Hero> heroes = new ArrayList<>();
        for (Hero hero : HeroRegistry.getAll()) {
            if (!hero.isHidden()) {
                heroes.add(hero);
            }
        }
        heroes.sort(Comparator.comparing(h -> h.getId().getPath()));
        return heroes;
    }

    private ModCreativeTabs() {}

    public static void register(IEventBus modBus) {
        TABS.register(modBus);
    }
}
