package com.fiskmods.heroes.common.block;

import com.fiskmods.heroes.common.tileentity.DisplayStandBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;

/**
 * Suit Display Stand block for storing, displaying, and quick-swapping superhero suits.
 */
public class DisplayStandBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    private static final VoxelShape STAND_SHAPE = Shapes.or(
            Block.box(1, 0, 1, 15, 3, 15),
            Block.box(6, 3, 6, 10, 15, 10)
    );

    /** Original metadata: the wool or clay colour, or the wood; 16 is the plain mannequin. */
    public static final net.minecraft.world.level.block.state.properties.IntegerProperty VARIANT =
            net.minecraft.world.level.block.state.properties.IntegerProperty.create("variant", 0, 16);
    private static final String[] COLORS = {"white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
            "silver", "cyan", "purple", "blue", "brown", "green", "red", "black"};
    private static final String[] WOODS = {"oak", "spruce", "birch", "jungle", "acacia", "big_oak"};

    private final boolean holographic;

    /** {@code wool}, {@code clay}, {@code wood} or {@code glass}. */
    private String material() {
        String path = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(this).getPath();
        return path.startsWith("clay_") ? "clay" : path.startsWith("wood_") ? "wood"
                : path.startsWith("glass_") ? "glass" : "wool";
    }

    public int defaultVariant() {
        return material().equals("wood") || material().equals("glass") ? 0 : 16;
    }

    public int variants() {
        return switch (material()) {
            case "wood" -> WOODS.length;
            case "glass" -> 1;
            default -> 17;
        };
    }

    public static int variant(ItemStack stack, DisplayStandBlock block) {
        var tag = stack.getTagElement("BlockStateTag");
        String value = tag == null ? "" : tag.getString("variant");
        int variant = value.matches("\\d{1,2}") ? Integer.parseInt(value) : block.defaultVariant();
        return variant <= 16 ? variant : block.defaultVariant();
    }

    public BlockState withVariant(BlockState state, int variant) {
        return state.setValue(VARIANT, variant);
    }

    public ItemStack stack(int variant) {
        ItemStack stack = new ItemStack(this);
        if (variant != defaultVariant()) {
            stack.getOrCreateTagElement("BlockStateTag").putString("variant", Integer.toString(variant));
        }
        return stack;
    }

    /** The mannequin's texture name under {@code models/tiles/display_stand}. */
    public String texture(BlockState state) {
        int variant = state.getValue(VARIANT);
        return switch (material()) {
            case "wood" -> "display_mannequin_" + WOODS[Math.min(variant, WOODS.length - 1)];
            case "glass" -> "glass_display_mannequin";
            case "clay" -> "clay_display_mannequin" + (variant < 16 ? "_" + COLORS[variant] : "");
            default -> "display_mannequin" + (variant < 16 ? "_" + COLORS[variant] : "");
        };
    }

    public String nameKey(int variant) {
        String base = switch (material()) {
            case "wood" -> "tile.wood_display_stand." + WOODS[Math.min(variant, WOODS.length - 1)];
            case "glass" -> "tile.glass_display_stand";
            case "clay" -> "tile.clay_display_stand" + (variant < 16 ? "." + COLORS[variant].replace("light_blue", "lightBlue") : "");
            default -> "tile.display_stand" + (variant < 16 ? "." + COLORS[variant].replace("light_blue", "lightBlue") : "");
        };
        return holographic ? getDescriptionId() : base + ".name";
    }

    @Override
    public ItemStack getCloneItemStack(BlockGetter level, net.minecraft.core.BlockPos pos, BlockState state) {
        return stack(state.getValue(VARIANT));
    }

    public DisplayStandBlock(Properties properties, boolean holographic) {
        super(properties);
        this.holographic = holographic;
        registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(VARIANT, 16));
    }

    public boolean isHolographic() {
        return holographic;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, VARIANT);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(VARIANT, defaultVariant());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return holographic ? RenderShape.MODEL : RenderShape.ENTITYBLOCK_ANIMATED; // drawn by StandRenderer
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return STAND_SHAPE;
    }

    @Override
    public <T extends BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(
            net.minecraft.world.level.Level level, BlockState state,
            net.minecraft.world.level.block.entity.BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, BlocksItemsModule.DISPLAY_STAND_BE.get(),
                com.fiskmods.heroes.common.tileentity.DisplayStandBlockEntity::serverTick);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DisplayStandBlockEntity(pos, state);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && placer instanceof Player player) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof DisplayStandBlockEntity stand) {
                stand.setOwner(player);
            }
        }
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof DisplayStandBlockEntity stand) {
            if (player.isShiftKeyDown() && player.getItemInHand(hand).isEmpty()) {
                stand.swapSuitWithPlayer(player);
                return InteractionResult.CONSUME;
            }
            if (stand.handleDirectItemInteraction(player, hand)) {
                return InteractionResult.CONSUME;
            }
            if (player instanceof ServerPlayer serverPlayer) {
                NetworkHooks.openScreen(serverPlayer, stand, pos);
            }
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof DisplayStandBlockEntity stand) {
                Containers.dropContents(level, pos, stand);
                level.updateNeighbourForOutputSignal(pos, this);
            }
            super.onRemove(state, level, pos, newState, isMoving);
        }
    }
}
