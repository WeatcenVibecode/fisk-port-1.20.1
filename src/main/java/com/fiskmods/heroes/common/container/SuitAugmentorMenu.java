package com.fiskmods.heroes.common.container;

import com.fiskmods.heroes.common.augment.Augments;
import com.fiskmods.heroes.common.block.BlocksItemsModule;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.item.SuitUpgradeItem;
import com.fiskmods.heroes.common.item.SuperheroArmorItem;
import com.mojang.datafixers.util.Pair;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Original {@code ContainerSuitAugmentor}: the core piece of a suit and a stack of Suit Upgrades. A button spends one
 * upgrade of the next level on its attribute.
 */
public class SuitAugmentorMenu extends AbstractContainerMenu {
    public static final int SUIT = 0;
    public static final int UPGRADE = 1;

    private final Container input = new SimpleContainer(2);
    private final ContainerLevelAccess access;

    /** Client side. */
    public SuitAugmentorMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, ContainerLevelAccess.NULL);
    }

    public SuitAugmentorMenu(int containerId, Inventory inventory, ContainerLevelAccess access) {
        super(BlocksItemsModule.SUIT_AUGMENTOR_MENU.get(), containerId);
        this.access = access;
        addSlot(new Slot(input, SUIT, 148, 72) {
            @Override
            public int getMaxStackSize() {
                return 1;
            }

            @Override
            public boolean mayPlace(ItemStack stack) {
                return Augments.isCore(stack);
            }

            @Override
            public Pair<ResourceLocation, ResourceLocation> getNoItemIcon() {
                return Pair.of(InventoryMenu.BLOCK_ATLAS, InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE);
            }
        });
        addSlot(new Slot(input, UPGRADE, 148, 98) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof SuitUpgradeItem;
            }

            @Override
            public Pair<ResourceLocation, ResourceLocation> getNoItemIcon() {
                return Pair.of(InventoryMenu.BLOCK_ATLAS, new ResourceLocation("fiskheroes", "item/suit_upgrade_outline"));
            }
        });
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 133 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, 8 + col * 18, 191));
        }
    }

    public ItemStack suit() {
        return input.getItem(SUIT);
    }

    public ItemStack upgrade() {
        return input.getItem(UPGRADE);
    }

    /** {@code id} is the augment's index. */
    @Override
    public boolean clickMenuButton(Player player, int id) {
        ItemStack suit = suit();
        ItemStack upgrade = upgrade();
        Hero hero = SuperheroArmorItem.getHero(suit);
        List<Augments.Augment> set = Augments.of(hero);
        if (id < 0 || id >= set.size() || !(upgrade.getItem() instanceof SuitUpgradeItem item)) {
            return false;
        }
        Augments.Augment augment = set.get(id);
        int level = Augments.level(Augments.upgrades(suit), id);
        if (level != item.tier - augment.min() || level + augment.min() >= augment.max()) {
            return false;
        }
        Augments.setLevel(suit, id, level + 1);
        input.removeItem(UPGRADE, 1);
        input.setChanged();
        broadcastChanges();
        return true;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, BlocksItemsModule.SUIT_AUGMENTOR.get());
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        access.execute((level, pos) -> clearContainer(player, input));
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        int end = slots.size();
        int hotbar = end - 9;
        if (index < 2) {
            if (!moveItemStackTo(stack, 2, end, true)) {
                return ItemStack.EMPTY;
            }
        } else if (Augments.isCore(stack)) {
            if (!moveItemStackTo(stack, SUIT, SUIT + 1, false)) {
                return ItemStack.EMPTY;
            }
        } else if (stack.getItem() instanceof SuitUpgradeItem) {
            if (!moveItemStackTo(stack, UPGRADE, UPGRADE + 1, false)) {
                return ItemStack.EMPTY;
            }
        } else if (index >= hotbar ? !moveItemStackTo(stack, 2, hotbar, false) : !moveItemStackTo(stack, hotbar, end, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (stack.getCount() == copy.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, stack);
        return copy;
    }
}
