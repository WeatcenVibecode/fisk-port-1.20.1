package com.fiskmods.heroes.common.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * Original {@code BlockHeartShapedHerb}: a slow glowing crop of five stages on farmland. Patches of it run wild on
 * the grass of the savanna; those give only a root now and then.
 */
public class HeartShapedHerbBlock extends CropBlock {
    public static final IntegerProperty AGE = IntegerProperty.create("age", 0, 4);
    /** The original's stage 6: grown in the world, not by a farmer. */
    public static final BooleanProperty WILD = BooleanProperty.create("wild");

    /** A farmed plant may turn out barren: grown, it gives a root and no herb. */
    public static final BooleanProperty IMPOTENT = BooleanProperty.create("impotent");

    /** Original {@code growthDelay}. */
    private static final float DELAY = 60.0f;

    public HeartShapedHerbBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AGE, 0).setValue(WILD, false).setValue(IMPOTENT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGE, WILD, IMPOTENT);
    }

    @Override
    public IntegerProperty getAgeProperty() {
        return AGE;
    }

    @Override
    public int getMaxAge() {
        return 4;
    }

    @Override
    protected ItemLike getBaseSeedId() {
        return BlocksItemsModule.HEART_SHAPED_HERB_ROOT.get();
    }

    @Override
    public BlockState getStateForAge(int age) {
        return defaultBlockState().setValue(AGE, age);
    }

    @Override
    public boolean isRandomlyTicking(BlockState state) {
        return !state.getValue(WILD) && !isMaxAge(state);
    }

    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(WILD) || isMaxAge(state) || level.getRawBrightness(pos, 0) < 9) {
            return;
        }
        float fertility = getGrowthSpeed(this, level, pos);
        if (random.nextInt((int) (DELAY / fertility) + 1) == 0) {
            grow(level, pos, state, random, 0.1f);
        }
    }

    private void grow(ServerLevel level, BlockPos pos, BlockState state, RandomSource random, float impotency) {
        int age = Math.min(getAge(state) + 1, getMaxAge());
        // Decided on the way up; the last step only shows it
        boolean barren = state.getValue(IMPOTENT) || age < getMaxAge() && random.nextFloat() < impotency;
        level.setBlock(pos, state.setValue(AGE, age).setValue(IMPOTENT, barren), 2);
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        grow(level, pos, state, random, 0.4f);
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (!state.getValue(WILD)) {
            return super.canSurvive(state, level, pos);
        }
        BlockState below = level.getBlockState(pos.below());
        return below.is(BlockTags.DIRT);
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, boolean client) {
        return !state.getValue(WILD) && !isMaxAge(state);
    }

    @Override
    public net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos,
                                                               net.minecraft.world.phys.shapes.CollisionContext context) {
        return Block.box(2.0, 0.0, 2.0, 14.0, 10.0, 14.0);
    }
}
