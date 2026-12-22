package com.fiskmods.heroes.common.bullet;

import com.fiskmods.heroes.common.block.BlocksItemsModule;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Original {@code ContainerBulletPress}: tip, casing and propellant make eight bullets. */
public class BulletPressMenu extends AbstractContainerMenu {
    private final ContainerLevelAccess access;
    private final ResultContainer result = new ResultContainer();
    private final SimpleContainer parts = new SimpleContainer(3) {
        @Override
        public void setChanged() {
            super.setChanged();
            slotsChanged(this);
        }
    };

    public BulletPressMenu(int id, Inventory inventory) {
        this(id, inventory, ContainerLevelAccess.NULL);
    }

    public BulletPressMenu(int id, Inventory inventory, ContainerLevelAccess access) {
        super(BlocksItemsModule.BULLET_PRESS_MENU.get(), id);
        this.access = access;
        addSlot(new Slot(result, 0, 112, 22) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public void onTake(Player player, ItemStack stack) {
                stack.onCraftedBy(player.level(), player, stack.getCount());
                access.execute((level, pos) -> {
                    if (level.getBlockEntity(pos) instanceof BulletPressBlockEntity press) {
                        press.stamp();
                    }
                });
                for (int i = 0; i < 3; i++) {
                    parts.removeItem(i, 1);
                }
                BulletPressMenu.this.slotsChanged(parts);
            }
        });
        for (int i = 0; i < 3; i++) {
            addSlot(new Slot(parts, i, 52, 18 + i * 18));
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 86 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, 8 + col * 18, 144));
        }
    }

    public ItemStack part(int index) {
        return parts.getItem(index);
    }

    @Override
    public void slotsChanged(Container container) {
        Bullet.Tip tip = Bullet.tipOf(parts.getItem(0));
        Bullet.Casing casing = Bullet.casingOf(parts.getItem(1));
        Bullet.Propellant propellant = Bullet.propellantOf(parts.getItem(2));
        ItemStack stack = ItemStack.EMPTY;
        if (tip != null && casing != null && propellant != null) {
            Bullet bullet = Bullet.of(tip, casing, propellant);
            if (bullet.isStable()) {
                stack = bullet.create(BlocksItemsModule.BULLET.get(), 8);
            }
        }
        result.setItem(0, stack);
        broadcastChanges();
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (!player.level().isClientSide()) {
            clearContainer(player, parts);
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, BlocksItemsModule.BULLET_PRESS.get());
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
            moved = moveItemStackTo(stack, 4, slots.size(), index == 0);
        } else {
            moved = Bullet.tipOf(stack) != null && moveItemStackTo(stack, 1, 2, false)
                    || Bullet.casingOf(stack) != null && moveItemStackTo(stack, 2, 3, false)
                    || Bullet.propellantOf(stack) != null && moveItemStackTo(stack, 3, 4, false);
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
        slot.onTake(player, before);
        return before;
    }
}
