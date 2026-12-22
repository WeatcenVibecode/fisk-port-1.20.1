package com.fiskmods.heroes.common.pizza;

import com.fiskmods.heroes.common.block.BlocksItemsModule;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** The toppings of a pizza lying in the world, and how far a box lid has swung. */
public class PizzaBlockEntity extends BlockEntity {
    private ListTag toppings = new ListTag();
    public float lid, prevLid;
    private boolean settled;

    public PizzaBlockEntity(BlockPos pos, BlockState state) {
        super(BlocksItemsModule.PIZZA_BE.get(), pos, state);
    }

    public ListTag toppings() {
        return toppings;
    }

    public void setToppings(ListTag list) {
        toppings = list;
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public static void swing(Level level, BlockPos pos, BlockState state, PizzaBlockEntity pizza) {
        float target = state.getValue(PizzaBoxBlock.OPEN) ? 1.0f : 0.0f;
        if (!pizza.settled) {
            pizza.settled = true;
            pizza.lid = target; // a box loaded open is open already
        }
        pizza.prevLid = pizza.lid;
        pizza.lid = target > pizza.lid ? Math.min(pizza.lid + 0.1f, 1.0f) : Math.max(pizza.lid - 0.1f, target);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Pizza", toppings);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        toppings = tag.getList("Pizza", 8);
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
