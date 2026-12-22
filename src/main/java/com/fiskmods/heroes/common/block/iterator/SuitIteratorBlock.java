package com.fiskmods.heroes.common.block.iterator;

import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.tileentity.DisplayStandBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Original {@code BlockSuitIterator}: a menu to pick the variant of a suit; a redstone pulse turns the suit on a display
 * stand above it to the next variant.
 */
public class SuitIteratorBlock extends Block {
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    public SuitIteratorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(POWERED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(POWERED);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                 BlockHitResult hit) {
        if (player instanceof ServerPlayer server) {
            server.openMenu(new SimpleMenuProvider((id, inventory, who) -> {
                Container stand = level.getBlockEntity(pos.above()) instanceof DisplayStandBlockEntity entity
                        && entity.canModify(who) ? entity : null;
                return new SuitIteratorMenu(id, inventory, stand, level, pos);
            }, Component.translatable("gui.suit_iterator")));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        if (level.isClientSide) {
            return;
        }
        boolean powered = level.hasNeighborSignal(pos) || level.hasNeighborSignal(pos.above());
        if (powered == state.getValue(POWERED)) {
            return;
        }
        level.setBlock(pos, state.setValue(POWERED, powered), UPDATE_CLIENTS);
        if (powered && level.getBlockEntity(pos.above()) instanceof DisplayStandBlockEntity stand) {
            Hero worn = Looks.of(stand);
            Hero next = Looks.next(worn);
            if (next != null && Looks.apply(stand, next)) {
                level.levelEvent(1000, pos, 0);
            }
        }
    }
}
