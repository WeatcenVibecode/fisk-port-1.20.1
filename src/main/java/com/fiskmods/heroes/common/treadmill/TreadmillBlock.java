package com.fiskmods.heroes.common.treadmill;

import com.fiskmods.heroes.common.block.BlocksItemsModule;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;

/** Original {@code BlockTreadmill}: two blocks long; the runner faces from the near one to the far one. */
public class TreadmillBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty FRONT = BooleanProperty.create("front");

    public TreadmillBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(FRONT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FRONT);
    }

    /** The half that carries the block entity and the model. */
    public static BlockPos base(BlockState state, BlockPos pos) {
        return state.getValue(FRONT) ? pos.relative(state.getValue(FACING).getOpposite()) : pos;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Block.box(0, 0, 0, 16, 5.12, 16);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection();
        BlockPos pos = context.getClickedPos(), front = pos.relative(facing);
        Level level = context.getLevel();
        if (!level.getBlockState(front).canBeReplaced(context) || !level.getWorldBorder().isWithinBounds(front)
                || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                || !level.getBlockState(front.below()).isFaceSturdy(level, front.below(), Direction.UP)) {
            return null;
        }
        return defaultBlockState().setValue(FACING, facing);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.LivingEntity placer,
                            net.minecraft.world.item.ItemStack stack) {
        level.setBlock(pos.relative(state.getValue(FACING)), state.setValue(FRONT, true), 3);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction side, BlockState other, LevelAccessor level, BlockPos pos,
                                  BlockPos otherPos) {
        Direction partner = state.getValue(FRONT) ? state.getValue(FACING).getOpposite() : state.getValue(FACING);
        return side == partner && !other.is(this) ? Blocks.AIR.defaultBlockState() : state;
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        // In creative, breaking the far half must not leave the near one to drop an item
        if (!level.isClientSide() && player.isCreative() && state.getValue(FRONT)) {
            BlockPos base = base(state, pos);
            if (level.getBlockState(base).is(this)) {
                level.setBlock(base, Blocks.AIR.defaultBlockState(), 35);
            }
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(FRONT) ? null : new TreadmillBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, BlocksItemsModule.TREADMILL_BE.get(), TreadmillBlockEntity::tick);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                 BlockHitResult hit) {
        if (level.getBlockEntity(base(state, pos)) instanceof TreadmillBlockEntity treadmill && treadmill.runner() == null
                && TreadmillBlockEntity.canUse(player) && !player.isShiftKeyDown()) {
            if (level.isClientSide()) {
                player.displayClientMessage(Component.translatable("mount.onboard",
                        Component.keybind("key.sneak")), true);
            } else {
                treadmill.setRunner(player);
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        return InteractionResult.PASS;
    }
}
