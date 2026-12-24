package com.fiskmods.heroes.common.block;

import com.fiskmods.heroes.common.tileentity.SuitFabricatorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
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
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;

/**
 * The original {@code BlockSuitFabricator}: two blocks, lying on the floor or standing up against a wall. The back one
 * holds the machine; {@link #FACING} points from it to the front one.
 */
public class SuitFabricatorBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty FRONT = BooleanProperty.create("front");
    public static final BooleanProperty VERTICAL = BooleanProperty.create("vertical");

    public SuitFabricatorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(FRONT, false)
                .setValue(VERTICAL, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FRONT, VERTICAL);
    }

    private static BlockPos partner(BlockState state, BlockPos pos) {
        int step = state.getValue(FRONT) ? -1 : 1;
        return state.getValue(VERTICAL) ? pos.above(step) : pos.relative(state.getValue(FACING), step);
    }

    public static BlockPos back(BlockState state, BlockPos pos) {
        return state.getValue(FRONT) ? partner(state, pos) : pos;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Player player = context.getPlayer();
        BlockPos pos = context.getClickedPos();
        boolean upright = player != null && Math.abs(player.getX() - pos.getX()) < 2
                && Math.abs(player.getZ() - pos.getZ()) < 2
                && (player.getEyeY() - pos.getY() > 2 || pos.getY() - player.getEyeY() > 0);
        BlockState state = defaultBlockState().setValue(FACING, context.getHorizontalDirection());
        // Standing up where the player is close and well above or below; either way if the other does not fit
        for (boolean vertical : new boolean[]{upright, true}) {
            BlockState placed = state.setValue(VERTICAL, vertical);
            BlockPos other = partner(placed, pos);
            if (!context.getLevel().isOutsideBuildHeight(other)
                    && context.getLevel().getBlockState(other).canBeReplaced(context)) {
                return placed;
            }
        }
        return null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        level.setBlock(partner(state, pos), state.setValue(FRONT, true), 3);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (!state.getValue(VERTICAL)) {
            return Block.box(0, 0, 0, 16, 14, 16);
        }
        return switch (state.getValue(FACING)) {
            case SOUTH -> Block.box(0, 0, 2, 16, 16, 16);
            case WEST -> Block.box(0, 0, 0, 14, 16, 16);
            case NORTH -> Block.box(0, 0, 0, 16, 16, 14);
            default -> Block.box(2, 0, 0, 16, 16, 16);
        };
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(FRONT) ? null : new SuitFabricatorBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, BlocksItemsModule.SUIT_FABRICATOR_BE.get(), level.isClientSide()
                ? SuitFabricatorBlockEntity::clientTick : SuitFabricatorBlockEntity::serverTick);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                 BlockHitResult hit) {
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            BlockPos base = back(state, pos);
            if (level.getBlockEntity(base) instanceof SuitFabricatorBlockEntity fab && !fab.takeOutput(player)) {
                NetworkHooks.openScreen(serverPlayer, fab, base);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        // In creative the back half must not drop an item when its front is broken
        if (!level.isClientSide() && player.isCreative() && state.getValue(FRONT)) {
            BlockPos base = partner(state, pos);
            if (level.getBlockState(base).is(this)) {
                level.setBlock(base, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 35);
            }
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighbour,
                                  net.minecraft.world.level.LevelAccessor level, BlockPos pos, BlockPos from) {
        // Half a machine does not stand: losing the other half breaks this one, and only the back one drops
        if (from.equals(partner(state, pos)) && !neighbour.is(this)) {
            return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, direction, neighbour, level, pos, from);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        if (!level.isClientSide() && !state.getValue(FRONT)
                && level.getBlockEntity(pos) instanceof SuitFabricatorBlockEntity fab) {
            fab.redstone(level.getBestNeighborSignal(pos));
        }
    }

    @Override
    public boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    /** The back reads how full it is, the front how far the printing has come. */
    @Override
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        if (!(level.getBlockEntity(back(state, pos)) instanceof SuitFabricatorBlockEntity fab)) {
            return 0;
        }
        return state.getValue(FRONT) ? fab.progressSignal()
                : AbstractContainerMenu.getRedstoneSignalFromContainer(fab);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())) {
            if (level.getBlockEntity(pos) instanceof SuitFabricatorBlockEntity fab) {
                Containers.dropContents(level, pos, fab);
                level.updateNeighbourForOutputSignal(pos, this);
            }
            super.onRemove(state, level, pos, newState, isMoving);
        }
    }
}
