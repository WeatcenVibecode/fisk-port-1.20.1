package com.fiskmods.heroes.common.pizza;

import com.fiskmods.heroes.common.block.BlocksItemsModule;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/** Original {@code BlockPizzaBox}: opens and shuts, takes a pizza when empty and lets it be eaten out of it. */
public class PizzaBoxBlock extends PizzaBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final BooleanProperty EMPTY = BooleanProperty.create("empty");

    public PizzaBoxBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(BITES, 0).setValue(FACING, Direction.SOUTH)
                .setValue(OPEN, false).setValue(EMPTY, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FACING, OPEN, EMPTY);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Block.box(1, 0, 1, 15, 2, 15);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        int bites = PizzaItem.bites(context.getItemInHand());
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection())
                .setValue(EMPTY, bites > 7).setValue(BITES, bites > 7 ? 0 : bites);
    }

    private static void toggle(Level level, BlockPos pos, BlockState state) {
        boolean open = !state.getValue(OPEN);
        level.setBlock(pos, state.setValue(OPEN, open), 3);
        SoundEvent sound = open ? PizzaSounds.OPEN : PizzaSounds.CLOSE;
        level.playSound(null, pos, sound, SoundSource.BLOCKS, 0.5f, level.getRandom().nextFloat() * 0.1f + 0.9f);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                 BlockHitResult hit) {
        if (state.getValue(OPEN)) {
            ItemStack held = player.getItemInHand(hand);
            if (state.getValue(EMPTY)) {
                if (held.is(BlocksItemsModule.PIZZA_ITEM.get())) {
                    if (level.getBlockEntity(pos) instanceof PizzaBlockEntity pizza) {
                        pizza.setToppings(Pizza.toppings(held));
                    }
                    level.setBlock(pos, state.setValue(EMPTY, false).setValue(BITES, 0), 3);
                    level.playSound(player, pos, PizzaSounds.STEP,
                            SoundSource.BLOCKS, 1.0f, 0.5f);
                    if (!player.getAbilities().instabuild) {
                        held.shrink(1);
                    }
                    return InteractionResult.sidedSuccess(level.isClientSide());
                }
            } else if (!player.isShiftKeyDown()) {
                bite(level, pos, player);
                int bites = state.getValue(BITES);
                level.setBlock(pos, bites >= 7 ? state.setValue(EMPTY, true).setValue(BITES, 0)
                        : state.setValue(BITES, bites + 1), 3);
                return InteractionResult.sidedSuccess(level.isClientSide());
            }
        }
        if (!level.isClientSide()) {
            toggle(level, pos, state);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    private ItemStack stack(BlockState state, BlockEntity entity) {
        ItemStack stack = new ItemStack(this);
        if (state.getValue(EMPTY)) {
            stack.getOrCreateTag().putInt("Bites", 8);
        } else {
            if (state.getValue(BITES) > 0) {
                stack.getOrCreateTag().putInt("Bites", state.getValue(BITES));
            }
            if (entity instanceof PizzaBlockEntity pizza) {
                stack.getOrCreateTag().put("Pizza", pizza.toppings().copy());
            }
        }
        return stack;
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of(stack(state, params.getOptionalParameter(
                net.minecraft.world.level.storage.loot.parameters.LootContextParams.BLOCK_ENTITY)));
    }

    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        return stack(state, level.getBlockEntity(pos));
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? createTickerHelper(type, BlocksItemsModule.PIZZA_BE.get(), PizzaBlockEntity::swing)
                : null;
    }
}
