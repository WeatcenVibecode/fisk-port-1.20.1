package com.fiskmods.heroes.common.suitdata;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

/** Original {@code BlockSuitDatabase}: used with a drive in hand, it downloads unlocked suits onto it. */
public class SuitDatabaseBlock extends Block {
    public SuitDatabaseBlock(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                 BlockHitResult hit) {
        if (!level.isClientSide()) {
            com.fiskmods.heroes.common.recipe.FabricatorCriteria.sync(player);
        }
        if (!(player.getMainHandItem().getItem() instanceof SuitDriveItem)) {
            // Original BlockSuitDatabase: empty handed it opens the tree of suits to unlock
            if (level.isClientSide()) {
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                        () -> () -> com.fiskmods.heroes.client.suitdata.SuitTreeScreen.open(pos));
            }
        } else if (level.isClientSide()) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> com.fiskmods.heroes.client.suitdata.SuitDownloadScreen.open(pos));
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
