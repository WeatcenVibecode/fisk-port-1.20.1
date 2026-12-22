package com.fiskmods.heroes.common.block.alloy;

import com.fiskmods.heroes.common.block.BlocksItemsModule;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Original {@code TileEntityAlloySmeltery}: two inputs, an output, and blaze powder good for eight alloys. */
public class AlloySmelteryBlockEntity extends BaseContainerBlockEntity implements WorldlyContainer {
    public static final int OUTPUT = 2;
    public static final int FUEL = 3;
    public static final int MAX_FUEL = 8;
    public static final int MAX_BURN = 200;

    private final NonNullList<ItemStack> items = NonNullList.withSize(4, ItemStack.EMPTY);
    private int fuel;
    private int burn;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return index == 0 ? fuel : burn;
        }

        @Override
        public void set(int index, int value) {
            if (index == 0) {
                fuel = value;
            } else {
                burn = value;
            }
        }

        @Override
        public int getCount() {
            return 2;
        }
    };

    public AlloySmelteryBlockEntity(BlockPos pos, BlockState state) {
        super(BlocksItemsModule.ALLOY_SMELTERY_BE.get(), pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, AlloySmelteryBlockEntity tile) {
        ItemStack powder = tile.items.get(FUEL);
        if (tile.fuel == 0 && powder.is(Items.BLAZE_POWDER)) {
            powder.shrink(1);
            tile.fuel = MAX_FUEL;
            tile.setChanged();
        }

        ItemStack a = tile.items.get(0);
        ItemStack b = tile.items.get(1);
        AlloyRecipes.Alloy alloy = tile.fuel > 0 ? AlloyRecipes.find(a, b) : null;
        ItemStack out = tile.items.get(OUTPUT);
        boolean room = alloy != null && (out.isEmpty() || out.is(alloy.result().get())
                && out.getCount() + alloy.resultCount() <= out.getMaxStackSize());
        if (!room) {
            tile.burn = 0;
        } else if (++tile.burn >= MAX_BURN) {
            tile.burn = 0;
            boolean inOrder = alloy.matches(a, b);
            (inOrder ? a : b).shrink(alloy.firstCount());
            (inOrder ? b : a).shrink(alloy.secondCount());
            if (out.isEmpty()) {
                tile.items.set(OUTPUT, alloy.output());
            } else {
                out.grow(alloy.resultCount());
            }
            tile.fuel--;
            tile.setChanged();
        }

        boolean lit = tile.burn > 0;
        if (state.getValue(AlloySmelteryBlock.LIT) != lit) {
            level.setBlock(pos, state.setValue(AlloySmelteryBlock.LIT, lit), 3);
        }
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("block.fiskheroes.alloy_smeltery");
    }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        return new AlloySmelteryMenu(id, inventory, this, data);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        items.clear();
        ContainerHelper.loadAllItems(tag, items);
        fuel = tag.getInt("FuelAmount");
        burn = tag.getInt("BurnTime");
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        ContainerHelper.saveAllItems(tag, items);
        tag.putInt("FuelAmount", fuel);
        tag.putInt("BurnTime", burn);
    }

    @Override
    public int getContainerSize() {
        return items.size();
    }

    @Override
    public boolean isEmpty() {
        return items.stream().allMatch(ItemStack::isEmpty);
    }

    @Override
    public ItemStack getItem(int slot) {
        return items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack taken = ContainerHelper.removeItem(items, slot, amount);
        if (!taken.isEmpty()) {
            setChanged();
        }
        return taken;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        items.set(slot, stack);
        setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        return net.minecraft.world.Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        items.clear();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot != OUTPUT && (slot != FUEL || stack.is(Items.BLAZE_POWDER));
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return side == Direction.DOWN ? new int[] {OUTPUT, FUEL}
                : side == Direction.UP ? new int[] {FUEL} : new int[] {0, 1};
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
        return canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return side != Direction.DOWN || slot != FUEL;
    }
}
