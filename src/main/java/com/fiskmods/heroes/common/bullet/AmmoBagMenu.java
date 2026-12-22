package com.fiskmods.heroes.common.bullet;

import com.fiskmods.heroes.common.block.BlocksItemsModule;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class AmmoBagMenu extends AbstractContainerMenu {
    private final ItemStack bag;

    public AmmoBagMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainer(AmmoBagItem.SIZE), ItemStack.EMPTY);
    }

    public AmmoBagMenu(int id, Inventory inventory, Container contents, ItemStack bag) {
        super(BlocksItemsModule.AMMO_BAG_MENU.get(), id);
        this.bag = bag;
        for (int i = 0; i < AmmoBagItem.SIZE; i++) {
            addSlot(new Slot(contents, i, 44 + i * 18, 20) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return stack.getItem() instanceof BulletItem;
                }
            });
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(locked(inventory, col + row * 9 + 9, 8 + col * 18, 51 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(locked(inventory, col, 8 + col * 18, 109));
        }
    }

    /** The open bag itself stays where it is. */
    private Slot locked(Inventory inventory, int index, int x, int y) {
        return new Slot(inventory, index, x, y) {
            @Override
            public boolean mayPickup(Player player) {
                return bag.isEmpty() || getItem() != bag;
            }
        };
    }

    @Override
    public boolean stillValid(Player player) {
        return bag.isEmpty() || player.getInventory().contains(bag);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        boolean moved = index < AmmoBagItem.SIZE ? moveItemStackTo(stack, AmmoBagItem.SIZE, slots.size(), true)
                : stack.getItem() instanceof BulletItem && moveItemStackTo(stack, 0, AmmoBagItem.SIZE, false);
        if (!moved) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return before;
    }
}
