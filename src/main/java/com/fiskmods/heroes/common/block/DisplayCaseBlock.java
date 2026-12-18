package com.fiskmods.heroes.common.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Enclosed Display Case block sharing DisplayStandBlockEntity storage and suit quick-swap behavior.
 */
public class DisplayCaseBlock extends DisplayStandBlock {
    private static final VoxelShape CASE_SHAPE = Block.box(1, 0, 1, 15, 16, 15);

    public DisplayCaseBlock(Properties properties) {
        super(properties, false);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return CASE_SHAPE;
    }
}
