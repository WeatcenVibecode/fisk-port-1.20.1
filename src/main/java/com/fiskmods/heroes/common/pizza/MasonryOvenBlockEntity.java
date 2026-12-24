package com.fiskmods.heroes.common.pizza;

import com.fiskmods.heroes.common.block.BlocksItemsModule;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;

/**
 * Original {@code TileEntityPizzaOven}: a base, up to four toppings and coal. The pizza is done after 400 ticks and
 * turns to charcoal at 600.
 */
public class MasonryOvenBlockEntity extends BlockEntity implements WorldlyContainer {
    public static final int INPUT = 0, FUEL = 1, TOPPING = 2, SIZE = 6;
    public static final int COOKED = 400, BURNT = 600;
    private static final int[] ALL = {0, 1, 2, 3, 4, 5}, BELOW = {0};

    private final NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
    private int burnTime;
    public int cookTime;

    public MasonryOvenBlockEntity(BlockPos pos, BlockState state) {
        super(BlocksItemsModule.MASONRY_OVEN_BE.get(), pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, MasonryOvenBlockEntity oven) {
        ItemStack input = oven.items.get(INPUT);
        boolean cooking = state.getValue(MasonryOvenBlock.LIT) && oven.cookTime < BURNT && !input.isEmpty()
                && !input.is(Items.CHARCOAL);
        if (level.isClientSide()) {
            oven.cookTime = cooking ? oven.cookTime + 1 : 0; // only for the dough browning on screen
            return;
        }
        if (oven.burnTime > 0) {
            oven.burnTime--;
            AABB inside = new AABB(pos).deflate(1.0 / 16);
            for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, inside)) {
                entity.hurt(level.damageSources().inFire(), 4.0f);
            }
        }
        ItemStack fuel = oven.items.get(FUEL);
        if (oven.burnTime == 0 && fuel.is(Items.COAL)) {
            fuel.shrink(1);
            oven.burnTime = 1600;
            oven.sync();
        }
        if (oven.burnTime > 0 && oven.cookTime < BURNT && !input.isEmpty() && !input.is(Items.CHARCOAL)) {
            oven.cookTime++;
            if (oven.cookTime == COOKED && input.is(BlocksItemsModule.PIZZA_BOTTOM.get())) {
                List<ItemStack> toppings = new ArrayList<>();
                for (int i = TOPPING; i < SIZE; i++) {
                    toppings.add(oven.items.get(i));
                }
                oven.items.set(INPUT, Pizza.of(new ItemStack(BlocksItemsModule.PIZZA_ITEM.get()), toppings));
                for (int i = TOPPING; i < SIZE; i++) {
                    oven.items.set(i, ItemStack.EMPTY);
                }
                oven.sync();
            }
            if (oven.cookTime == BURNT) {
                oven.items.set(INPUT, new ItemStack(Items.CHARCOAL));
                oven.sync();
            }
        } else {
            oven.cookTime = 0;
        }
        boolean lit = oven.burnTime > 0;
        if (lit != state.getValue(MasonryOvenBlock.LIT)) {
            level.setBlock(pos, state.setValue(MasonryOvenBlock.LIT, lit), 3);
        }
    }

    /** By hand: an empty hand or a shovel takes out the last thing laid in; anything else goes where it belongs. */
    public boolean use(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        int last = -1;
        for (int i = SIZE - 1; i >= TOPPING && last < 0; i--) {
            last = items.get(i).isEmpty() ? -1 : i;
        }
        ItemStack input = items.get(INPUT);
        if (last < 0 || !input.isEmpty() && !input.is(BlocksItemsModule.PIZZA_BOTTOM.get())) {
            last = input.isEmpty() ? -1 : INPUT;
        }
        boolean shovel = held.getItem() instanceof ShovelItem;
        if (last >= 0 && (held.isEmpty() || shovel)) {
            if (!level.isClientSide()) {
                ItemStack result = items.get(last).copy();
                if (result.is(BlocksItemsModule.PIZZA_ITEM.get()) && Pizza.read(Pizza.toppings(result)).bad()) {
                    com.fiskmods.heroes.common.event.Achievements.grant(player, "bad_pizza");
                }
                if (!player.getInventory().add(result)) {
                    player.drop(result, false);
                }
                if (shovel) {
                    held.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
                } else if (getBlockState().getValue(MasonryOvenBlock.LIT)) {
                    player.hurt(level.damageSources().inFire(), 2.0f);
                }
                items.set(last, ItemStack.EMPTY);
                sync();
            }
            return true;
        }
        int slot = -1;
        if (held.is(Items.COAL) || held.is(Items.CHARCOAL)) {
            ItemStack fuel = items.get(FUEL);
            slot = held.is(Items.COAL) && (fuel.isEmpty() || fuel.getCount() < 8) ? FUEL : -1;
        } else if (held.is(BlocksItemsModule.PIZZA_BOTTOM.get())) {
            slot = input.isEmpty() ? INPUT : -1;
        } else if (Pizza.isTopping(held) && input.is(BlocksItemsModule.PIZZA_BOTTOM.get()) && cookTime < COOKED) {
            for (int i = TOPPING; i < SIZE && slot < 0; i++) {
                slot = items.get(i).isEmpty() ? i : -1;
            }
        }
        if (slot < 0) {
            return false;
        }
        if (!level.isClientSide()) {
            if (items.get(slot).isEmpty()) {
                items.set(slot, held.copyWithCount(1));
            } else {
                items.get(slot).grow(1);
            }
            if (!player.getAbilities().instabuild) {
                held.shrink(1);
            }
            sync();
        }
        return true;
    }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        ContainerHelper.saveAllItems(tag, items, true);
        tag.putInt("BurnTime", burnTime);
        tag.putInt("CookTime", cookTime);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        items.clear();
        ContainerHelper.loadAllItems(tag, items);
        burnTime = tag.getInt("BurnTime");
        cookTime = tag.getInt("CookTime");
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public int getContainerSize() {
        return SIZE;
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
        sync();
        return taken;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        items.set(slot, stack);
        sync();
    }

    @Override
    public boolean stillValid(Player player) {
        return false;
    }

    @Override
    public void clearContent() {
        items.clear();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot == INPUT) {
            return stack.is(BlocksItemsModule.PIZZA_BOTTOM.get()) && items.get(INPUT).isEmpty();
        }
        if (slot == FUEL) {
            return stack.is(Items.COAL) && items.get(FUEL).getCount() < 8;
        }
        return Pizza.isTopping(stack) && cookTime < COOKED && items.get(slot).isEmpty();
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return side == Direction.DOWN ? BELOW : ALL;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
        return canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot != FUEL && (slot != INPUT || !stack.is(BlocksItemsModule.PIZZA_BOTTOM.get()));
    }
}
