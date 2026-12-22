package com.fiskmods.heroes.common.world.moon;

import com.fiskmods.heroes.common.block.BlocksItemsModule;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Original {@code BlockMoonshroom}: five shapes of a small glowing mushroom that creeps over lunar ground, and with
 * bone meal may shoot up into a huge one.
 */
public class MoonshroomBlock extends BushBlock implements BonemealableBlock {
    public static final IntegerProperty SHAPE = IntegerProperty.create("shape", 0, 4);

    public MoonshroomBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(SHAPE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SHAPE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(SHAPE, context.getLevel().getRandom().nextInt(5));
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return isLunar(state);
    }

    static boolean isLunar(BlockState state) {
        return state.is(BlocksItemsModule.LUNAR_SOIL.get()) || state.is(BlocksItemsModule.COMPACTED_LUNAR_SOIL.get())
                || state.is(BlocksItemsModule.LUNAR_ROCK.get());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Block.box(4.0, 0.0, 4.0, 12.0, 5.0 + state.getValue(SHAPE), 12.0);
    }

    @Override
    public boolean isRandomlyTicking(BlockState state) {
        return true;
    }

    /** Spreads, unless five already grow close by. */
    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextInt(15) != 0) {
            return;
        }
        int room = 5;
        for (BlockPos near : BlockPos.betweenClosed(pos.offset(-4, -1, -4), pos.offset(4, 1, 4))) {
            if (level.getBlockState(near).is(this) && --room <= 0) {
                return;
            }
        }
        BlockPos from = pos;
        BlockPos next = from.offset(random.nextInt(3) - 1, random.nextInt(2) - random.nextInt(2), random.nextInt(3) - 1);
        for (int i = 0; i < 4; i++) {
            if (level.isEmptyBlock(next) && state.canSurvive(level, next)) {
                from = next;
            }
            next = from.offset(random.nextInt(3) - 1, random.nextInt(2) - random.nextInt(2), random.nextInt(3) - 1);
        }
        if (level.isEmptyBlock(next) && state.canSurvive(level, next)) {
            level.setBlock(next, defaultBlockState().setValue(SHAPE, random.nextInt(5)), 2);
        }
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, boolean client) {
        return true;
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return random.nextFloat() < 0.4f;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        growHuge(level, random, pos);
    }

    /** Original {@code WorldGenBigMoonshroom}: a stem of four to six under a two-layer cap. */
    private void growHuge(ServerLevel level, RandomSource random, BlockPos pos) {
        int height = random.nextInt(3) + 4;
        if (!isLunar(level.getBlockState(pos.below()))) {
            return;
        }
        for (int y = 0; y <= height + 1; y++) {
            int r = y <= 3 ? 0 : 3;
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z++) {
                    BlockPos at = pos.offset(x, y, z);
                    if (level.isOutsideBuildHeight(at) || !(at.equals(pos) || level.isEmptyBlock(at))) {
                        return;
                    }
                }
            }
        }
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        for (int y = height - 1; y <= height; y++) {
            int r = y < height ? 3 : 2;
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z++) {
                    if (Math.abs(x) != r || Math.abs(z) != r) {
                        level.setBlock(pos.offset(x, y, z), BlocksItemsModule.MOONSHROOM_CAP.get().defaultBlockState(), 3);
                    }
                }
            }
        }
        for (int y = 0; y < height; y++) {
            level.setBlock(pos.above(y), BlocksItemsModule.MOONSHROOM_STEM.get().defaultBlockState(), 3);
        }
    }
}
