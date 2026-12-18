package com.fiskmods.heroes.common.container;

import com.fiskmods.heroes.common.block.BlocksItemsModule;
import com.fiskmods.heroes.common.tileentity.DisplayStandBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

import javax.annotation.Nullable;

/**
 * Container menu for Suit Display Stand and Display Case blocks.
 */
public class DisplayStandMenu extends AbstractContainerMenu {
    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    private final Container container;
    private final BlockPos blockPos;
    @Nullable
    private final DisplayStandBlockEntity blockEntity;

    public DisplayStandMenu(int containerId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(containerId, playerInv, resolveBlockEntity(playerInv, extraData.readBlockPos()), extraData);
    }

    private DisplayStandMenu(int containerId, Inventory playerInv, @Nullable DisplayStandBlockEntity be, FriendlyByteBuf ignored) {
        this(containerId, playerInv,
                be != null ? be : new SimpleContainer(DisplayStandBlockEntity.TOTAL_SLOTS),
                be != null ? be.getBlockPos() : BlockPos.ZERO,
                be);
    }

    public DisplayStandMenu(int containerId, Inventory playerInv, DisplayStandBlockEntity blockEntity) {
        this(containerId, playerInv, blockEntity, blockEntity.getBlockPos(), blockEntity);
    }

    private DisplayStandMenu(
            int containerId,
            Inventory playerInv,
            Container container,
            BlockPos blockPos,
            @Nullable DisplayStandBlockEntity blockEntity
    ) {
        super(BlocksItemsModule.DISPLAY_STAND_MENU.get(), containerId);
        checkContainerSize(container, DisplayStandBlockEntity.TOTAL_SLOTS);
        this.container = container;
        this.blockPos = blockPos;
        this.blockEntity = blockEntity;

        container.startOpen(playerInv.player);

        // Armor display slots (0..3)
        for (int i = 0; i < 4; i++) {
            final EquipmentSlot expected = ARMOR_SLOTS[i];
            addSlot(new Slot(container, i, 36 + i * 18, 20) {
                @Override
                public int getMaxStackSize() {
                    return 1;
                }

                @Override
                public boolean mayPlace(ItemStack stack) {
                    return stack.getItem() instanceof ArmorItem armor && armor.getEquipmentSlot() == expected;
                }
            });
        }

        // Mainhand & Offhand weapon display slots (4..5)
        addSlot(new Slot(container, DisplayStandBlockEntity.SLOT_MAINHAND, 36, 46));
        addSlot(new Slot(container, DisplayStandBlockEntity.SLOT_OFFHAND, 54, 46));

        // Player inventory
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInv, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }

        // Hotbar
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInv, col, 8 + col * 18, 142));
        }
    }

    @Nullable
    private static DisplayStandBlockEntity resolveBlockEntity(Inventory playerInv, BlockPos pos) {
        if (playerInv.player != null && playerInv.player.level() != null) {
            BlockEntity be = playerInv.player.level().getBlockEntity(pos);
            if (be instanceof DisplayStandBlockEntity stand) {
                return stand;
            }
        }
        return null;
    }

    public BlockPos getBlockPos() {
        return blockEntity != null ? blockEntity.getBlockPos() : blockPos;
    }

    @Nullable
    public DisplayStandBlockEntity getBlockEntity() {
        return blockEntity;
    }

    @Override
    public boolean stillValid(Player player) {
        return container.stillValid(player);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        container.stopOpen(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack copy = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack stack = slot.getItem();
            copy = stack.copy();

            int standSlots = DisplayStandBlockEntity.TOTAL_SLOTS;
            int playerEnd = standSlots + 36;

            if (index < standSlots) {
                if (!moveItemStackTo(stack, standSlots, playerEnd, true)) {
                    return ItemStack.EMPTY;
                }
            } else {
                if (stack.getItem() instanceof ArmorItem) {
                    if (!moveItemStackTo(stack, 0, 4, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (!moveItemStackTo(stack, 4, standSlots, false)) {
                    return ItemStack.EMPTY;
                }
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
        }
        return copy;
    }
}
