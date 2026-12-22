package com.fiskmods.heroes.common.container;

import com.fiskmods.heroes.common.block.BlocksItemsModule;
import com.fiskmods.heroes.common.tileentity.SuitFabricatorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

import javax.annotation.Nullable;

/**
 * Container menu for the Suit Fabricator and Cosmic Suit Fabricator.
 */
public class SuitFabricatorMenu extends AbstractContainerMenu {
    public static final int INPUT_COUNT = SuitFabricatorBlockEntity.INPUT_SLOTS;
    public static final int OUTPUT_COUNT = SuitFabricatorBlockEntity.OUTPUT_SLOTS;
    public static final int MACHINE_SLOTS = SuitFabricatorBlockEntity.TOTAL_SLOTS;

    private final Container container;
    private final ContainerData data;
    private final BlockPos blockPos;
    @Nullable
    private final SuitFabricatorBlockEntity blockEntity;

    public SuitFabricatorMenu(int containerId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(containerId, playerInv, resolveBlockEntity(playerInv, extraData.readBlockPos()), extraData);
    }

    private SuitFabricatorMenu(int containerId, Inventory playerInv, @Nullable SuitFabricatorBlockEntity be, FriendlyByteBuf ignored) {
        this(containerId, playerInv,
                be != null ? be : new SimpleContainer(MACHINE_SLOTS),
                be != null ? be.getDataAccess() : new SimpleContainerData(2),
                be != null ? be.getBlockPos() : BlockPos.ZERO,
                be);
    }

    public SuitFabricatorMenu(int containerId, Inventory playerInv, SuitFabricatorBlockEntity blockEntity) {
        this(containerId, playerInv, blockEntity, blockEntity.getDataAccess(), blockEntity.getBlockPos(), blockEntity);
    }

    private SuitFabricatorMenu(
            int containerId,
            Inventory playerInv,
            Container container,
            ContainerData data,
            BlockPos blockPos,
            @Nullable SuitFabricatorBlockEntity blockEntity
    ) {
        super(BlocksItemsModule.SUIT_FABRICATOR_MENU.get(), containerId);
        checkContainerSize(container, MACHINE_SLOTS);
        checkContainerDataCount(data, 2);

        this.container = container;
        this.data = data;
        this.blockPos = blockPos;
        this.blockEntity = blockEntity;

        container.startOpen(playerInv.player);

        // Input slots (0..5)
        for (int i = 0; i < INPUT_COUNT; i++) {
            addSlot(new Slot(container, i, 108 + i * 18, 100));
        }

        // Output slots (6..9) — take only
        for (int i = 0; i < OUTPUT_COUNT; i++) {
            addSlot(new Slot(container, INPUT_COUNT + i, 108 + i * 18, 124) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
        }

        addSlot(new Slot(container, SuitFabricatorBlockEntity.DRIVE_SLOT, 238, 100) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof com.fiskmods.heroes.common.suitdata.SuitDriveItem;
            }
        });

        // Player inventory (3 rows x 9)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInv, col + row * 9 + 9, 108 + col * 18, 150 + row * 18));
            }
        }

        // Player hotbar
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInv, col, 108 + col * 18, 208));
        }

        addDataSlots(data);
    }

    @Nullable
    private static SuitFabricatorBlockEntity resolveBlockEntity(Inventory playerInv, BlockPos pos) {
        if (playerInv.player != null && playerInv.player.level() != null) {
            BlockEntity be = playerInv.player.level().getBlockEntity(pos);
            if (be instanceof SuitFabricatorBlockEntity fab) {
                return fab;
            }
        }
        return null;
    }

    public BlockPos getBlockPos() {
        return blockEntity != null ? blockEntity.getBlockPos() : blockPos;
    }

    public boolean isCosmic() {
        return data.get(0) != 0;
    }

    @Nullable
    public SuitFabricatorBlockEntity getBlockEntity() {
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

            int playerStart = MACHINE_SLOTS;
            int playerEnd = playerStart + 36;

            if (index < MACHINE_SLOTS) {
                if (!moveItemStackTo(stack, playerStart, playerEnd, true)) {
                    return ItemStack.EMPTY;
                }
            } else {
                boolean drive = stack.getItem() instanceof com.fiskmods.heroes.common.suitdata.SuitDriveItem;
                if (!(drive ? moveItemStackTo(stack, SuitFabricatorBlockEntity.DRIVE_SLOT, MACHINE_SLOTS, false)
                        : moveItemStackTo(stack, 0, INPUT_COUNT, false))) {
                    if (index < playerStart + 27) {
                        if (!moveItemStackTo(stack, playerStart + 27, playerEnd, false)) {
                            return ItemStack.EMPTY;
                        }
                    } else if (!moveItemStackTo(stack, playerStart, playerStart + 27, false)) {
                        return ItemStack.EMPTY;
                    }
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
