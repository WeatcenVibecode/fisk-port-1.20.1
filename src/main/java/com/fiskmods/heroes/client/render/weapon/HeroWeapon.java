package com.fiskmods.heroes.client.render.weapon;

import com.fiskmods.heroes.common.block.BlocksItemsModule;
import com.fiskmods.heroes.common.item.weapons.BallisticGunItem;
import com.fiskmods.heroes.common.item.weapons.DualWieldSwordItem;
import com.fiskmods.heroes.common.item.weapons.TacticalTonfaItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.RegistryObject;

import javax.annotation.Nullable;

/** The hero weapons with a 3D model, one for each original {@code client/render/item/weapon} renderer. */
enum HeroWeapon {
    SHIELD(BlocksItemsModule.CAPTAIN_AMERICAS_SHIELD, "SHIELD", Hold.NORMAL),
    KATANA(BlocksItemsModule.KATANA, "KATANA", Hold.FULL_3D),
    CHOKUTO(BlocksItemsModule.CHOKUTO, "CHOKUTO", Hold.FULL_3D),
    SCIMITAR(BlocksItemsModule.SCIMITAR, "SCIMITAR", Hold.FULL_3D),
    TONFA(BlocksItemsModule.TACTICAL_TONFA, "TONFA", Hold.FULL_3D),
    BO_STAFF(BlocksItemsModule.BO_STAFF, "BO_STAFF", Hold.BLOCK),
    SCYTHE(BlocksItemsModule.RUPTURES_SCYTHE, "RUPTURES_SCYTHE", Hold.BLOCK),
    COLD_GUN(BlocksItemsModule.COLD_GUN, "COLD_GUN", Hold.NORMAL),
    HEAT_GUN(BlocksItemsModule.HEAT_GUN, "HEAT_GUN", Hold.NORMAL),
    RIPS_GUN(BlocksItemsModule.RIP_HUNTERS_GUN, "RIPS_GUN", Hold.NORMAL),
    CHRONOS_RIFLE(BlocksItemsModule.CHRONOS_RIFLE, "CHRONOS_RIFLE", Hold.NORMAL),
    GRAPPLING_GUN(BlocksItemsModule.GRAPPLING_GUN, "GRAPPLING_GUN", Hold.NORMAL),
    DESERT_EAGLE(BlocksItemsModule.DESERT_EAGLE, "DESERT_EAGLE", Hold.NORMAL),
    BERETTA(BlocksItemsModule.BERETTA_93R, "BERETTA_93R", Hold.NORMAL),
    COMPOUND_BOW(BlocksItemsModule.COMPOUND_BOW, "COMPOUND_BOW", Hold.FULL_3D);

    /** How 1.7.10's {@code RenderPlayer} put the item into the hand. */
    enum Hold {
        /** A plain item. */
        NORMAL,
        /** {@code Item.isFull3D}: swords, staves and bows. */
        FULL_3D,
        /** Renderers that ask for the block helper: the bo staff and the scythe. */
        BLOCK
    }

    private final RegistryObject<Item> item;
    final String livery;
    final Hold hold;

    HeroWeapon(RegistryObject<Item> item, String livery, Hold hold) {
        this.item = item;
        this.livery = livery;
        this.hold = hold;
    }

    @Nullable
    static HeroWeapon of(ItemStack stack) {
        for (HeroWeapon weapon : values()) {
            if (weapon.item.isPresent() && stack.is(weapon.item.get())) {
                return weapon;
            }
        }
        return null;
    }

    /** The original {@code IDualItem.test}: the stack stands for a pair, one in each hand. */
    boolean isDual(ItemStack stack) {
        return switch (this) {
            case KATANA, CHOKUTO -> DualWieldSwordItem.isDual(stack);
            case TONFA -> TacticalTonfaItem.isDual(stack);
            case DESERT_EAGLE, BERETTA -> BallisticGunItem.isDual(stack);
            default -> false;
        };
    }
}
