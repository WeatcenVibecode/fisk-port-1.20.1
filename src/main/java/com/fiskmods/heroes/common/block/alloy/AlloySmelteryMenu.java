package com.fiskmods.heroes.common.block.alloy;

import com.fiskmods.heroes.common.block.BlocksItemsModule;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.ForgeEventFactory;

/** Original {@code ContainerAlloySmeltery}. */
public class AlloySmelteryMenu extends AbstractContainerMenu {
    private final Container container;
    private final ContainerData data;

    public AlloySmelteryMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainer(4), new SimpleContainerData(2));
    }

    public AlloySmelteryMenu(int id, Inventory inventory, Container container, ContainerData data) {
        super(BlocksItemsModule.ALLOY_SMELTERY_MENU.get(), id);
        this.container = container;
        this.data = data;
        addSlot(new Slot(container, 0, 67, 19));
        addSlot(new Slot(container, 1, 85, 19));
        addSlot(new Slot(container, AlloySmelteryBlockEntity.OUTPUT, 116, 34) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public void onTake(Player player, ItemStack stack) {
                ForgeEventFactory.firePlayerSmeltedEvent(player, stack);
                super.onTake(player, stack);
            }
        });
        addSlot(new Slot(container, AlloySmelteryBlockEntity.FUEL, 39, 39) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(Items.BLAZE_POWDER);
            }
        });
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 79 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, 8 + col * 18, 137));
        }
        addDataSlots(data);
    }

    public int fuel() {
        return data.get(0);
    }

    public int burn() {
        return data.get(1);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        boolean moved;
        if (index < 4) {
            moved = moveItemStackTo(stack, 4, 40, index == AlloySmelteryBlockEntity.OUTPUT);
        } else if (stack.is(Items.BLAZE_POWDER)) {
            moved = moveItemStackTo(stack, 3, 4, false);
        } else {
            moved = moveItemStackTo(stack, 0, 2, false);
        }
        if (!moved) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (stack.getCount() == before.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, index == AlloySmelteryBlockEntity.OUTPUT ? before : stack);
        return before;
    }

    @Override
    public boolean stillValid(Player player) {
        return container.stillValid(player);
    }
}
