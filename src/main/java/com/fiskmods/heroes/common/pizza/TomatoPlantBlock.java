package com.fiskmods.heroes.common.pizza;

import com.fiskmods.heroes.common.block.BlocksItemsModule;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

/** Original {@code BlockTomatoPlant}: two blocks tall from its fourth stage, picked when ripe without uprooting it. */
public class TomatoPlantBlock extends Block implements BonemealableBlock {
    public static final IntegerProperty AGE = BlockStateProperties.AGE_7;
    public static final BooleanProperty UPPER = BooleanProperty.create("upper");

    public TomatoPlantBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AGE, 0).setValue(UPPER, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGE, UPPER);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int age = state.getValue(AGE);
        double top = state.getValue(UPPER) ? 12 : age == 0 ? 4 : age == 1 ? 8 : 16;
        double edge = age == 0 ? 4 : age == 1 ? 3 : 1;
        return Block.box(edge, 0, edge, 16 - edge, top, 16 - edge);
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        return state.getValue(UPPER) ? below.is(this) && !below.getValue(UPPER) : below.is(Blocks.FARMLAND);
    }

    @Override
    public BlockState updateShape(BlockState state, net.minecraft.core.Direction side, BlockState other,
                                  net.minecraft.world.level.LevelAccessor level, BlockPos pos, BlockPos otherPos) {
        boolean lost = !state.canSurvive(level, pos)
                || !state.getValue(UPPER) && state.getValue(AGE) > 2 && !level.getBlockState(pos.above()).is(this);
        return lost ? Blocks.AIR.defaultBlockState() : state;
    }

    private void growTo(Level level, BlockPos pos, int age) {
        age = Math.min(age, 7);
        if (age > 2) {
            BlockState above = level.getBlockState(pos.above());
            if (above.is(this) || above.isAir()) {
                // The lower half first, or the upper one would find a short plant under it
                level.setBlock(pos, defaultBlockState().setValue(AGE, age), 2 | 16);
                level.setBlock(pos.above(), defaultBlockState().setValue(AGE, age).setValue(UPPER, true), 2 | 16);
                return;
            }
            age = 2;
        }
        level.setBlock(pos, defaultBlockState().setValue(AGE, age), 2);
    }

    @Override
    public boolean isRandomlyTicking(BlockState state) {
        return !state.getValue(UPPER) && state.getValue(AGE) < 7;
    }

    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getRawBrightness(pos.above(), 0) >= 9 && random.nextInt(8) == 0) {
            growTo(level, pos, state.getValue(AGE) + 1);
        }
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                 BlockHitResult hit) {
        BlockPos base = state.getValue(UPPER) ? pos.below() : pos;
        BlockState plant = level.getBlockState(base);
        if (!plant.is(this) || plant.getValue(AGE) < 7) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            harvest(level.getRandom()).forEach(stack -> popResource(level, base, stack));
            growTo(level, base, 3);
            level.playSound(null, base, SoundEvents.CROP_BREAK, SoundSource.BLOCKS, 1.0f, 1.0f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    private static List<ItemStack> harvest(RandomSource random) {
        List<ItemStack> drops = new ArrayList<>();
        int count = 1 + random.nextInt(3);
        for (int i = 0; i < count; i++) {
            drops.add(new ItemStack(random.nextInt(20) == 0 ? BlocksItemsModule.ROTTEN_TOMATO.get()
                    : BlocksItemsModule.TOMATO.get()));
        }
        return drops;
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        if (state.getValue(UPPER)) {
            return List.of();
        }
        return state.getValue(AGE) < 7 ? List.of(new ItemStack(BlocksItemsModule.TOMATO_SEEDS.get()))
                : harvest(params.getLevel().getRandom());
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        // Breaking the upper half takes the whole plant with it, drops and all
        if (!level.isClientSide() && state.getValue(UPPER) && level.getBlockState(pos.below()).is(this)) {
            level.destroyBlock(pos.below(), !player.isCreative());
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        return new ItemStack(BlocksItemsModule.TOMATO_SEEDS.get());
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, boolean client) {
        return state.getValue(AGE) < 7;
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        BlockPos base = state.getValue(UPPER) ? pos.below() : pos;
        BlockState plant = level.getBlockState(base);
        if (plant.is(this)) {
            int age = plant.getValue(AGE);
            growTo(level, base, age < 2 ? 2 : age + Mth.nextInt(random, 1, 3));
        }
    }
}
