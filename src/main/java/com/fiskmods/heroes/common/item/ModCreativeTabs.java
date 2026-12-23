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
                        addMiscItems(output::accept);
                    })
                    .build()
    );

    /**
     * Builds the 9-column creative tab layout with two suits per row separated by an empty center column:
     * {@code [HEAD, CHEST, LEGS, FEET] | EMPTY | [HEAD, CHEST, LEGS, FEET]}.
     * Missing suit pieces stay blank so armor columns remain aligned.
     */
    public static List<ItemStack> buildSpacedDisplayItems() {
        List<ItemStack> items = new ArrayList<>();
        List<Hero> heroes = sortedVisibleHeroes();
        for (int i = 0; i < heroes.size(); i++) {
            Hero hero = heroes.get(i);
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
        addMiscItems(items::add);
        return items;
    }

    /** Everything after the suits, with each variant of the items that have them. */
    private static void addMiscItems(java.util.function.Consumer<ItemStack> output) {
        for (Item item : BlocksItemsModule.getAllItems()) {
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
            // Original ItemCapsShield.getSubItems: the returning, electromagnetic shield is listed too
            if (item instanceof com.fiskmods.heroes.common.item.weapons.CapsShieldItem) {
                ItemStack returning = new ItemStack(item);
                com.fiskmods.heroes.common.item.weapons.CapsShieldItem.setElectromagnetic(returning, true);
                output.accept(returning);
            }
        }
        // The FiskTag weapons of hero packs are all the one item, told apart by their tag
        for (var weapon : com.fiskmods.fisktag.FiskTagConfigRegistry.getAllWeapons()) {
            if (weapon.id().indexOf(':') >= 0) {
                ItemStack stack = new ItemStack(com.fiskmods.fisktag.FiskTagItems.WEAPON.get());
                stack.getOrCreateTag().putString(com.fiskmods.fisktag.FiskTagWeaponItem.TAG_TYPE, weapon.id());
                output.accept(stack);
            }
        }
        for (Item item : SideModulesBootstrap.getAllItems()) {
            output.accept(new ItemStack(item));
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
