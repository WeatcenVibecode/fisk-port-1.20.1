package com.fiskmods.heroes.common.pizza;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;

/** Original {@code BlockPizza}: eaten a slice at a time where it lies, and not to be picked up again. */
public class PizzaBlock extends BaseEntityBlock {
    public static final IntegerProperty BITES = IntegerProperty.create("bites", 0, 7);

    public PizzaBlock(Properties properties) {
        super(properties);
        if (stateDefinition.getProperties().contains(BITES)) {
            registerDefaultState(stateDefinition.any().setValue(BITES, 0));
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BITES);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Block.box(1.5, 0, 1.5, 14.5, 1, 14.5);
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isSolid();
    }

    @Override
    public BlockState updateShape(BlockState state, net.minecraft.core.Direction side, BlockState other,
                                  net.minecraft.world.level.LevelAccessor level, BlockPos pos, BlockPos otherPos) {
        return state.canSurvive(level, pos) ? state : Blocks.AIR.defaultBlockState();
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PizzaBlockEntity(pos, state);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if (level.getBlockEntity(pos) instanceof PizzaBlockEntity pizza) {
            pizza.setToppings(Pizza.toppings(stack));
        }
    }

    /** Takes a bite of what lies at {@code pos}; false if nothing does. */
    protected static void bite(Level level, BlockPos pos, Player player) {
        if (level.getBlockEntity(pos) instanceof PizzaBlockEntity pizza && !level.isClientSide()) {
            Pizza.read(pizza.toppings()).eat(player);
        }
        level.playSound(player, pos, PizzaSounds.STEP,
                net.minecraft.sounds.SoundSource.BLOCKS, 1.0f, 1.5f);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                 BlockHitResult hit) {
        bite(level, pos, player);
        int bites = state.getValue(BITES);
        if (bites >= 7) {
            level.removeBlock(pos, false);
        } else {
            level.setBlock(pos, state.setValue(BITES, bites + 1), 3);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
