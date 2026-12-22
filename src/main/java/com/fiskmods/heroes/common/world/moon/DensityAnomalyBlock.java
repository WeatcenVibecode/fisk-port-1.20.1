package com.fiskmods.heroes.common.world.moon;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Original positive {@code BlockDensityAnomaly}: walking into it leaves the quantum realm, or falls into it. */
public class DensityAnomalyBlock extends Block {
    public DensityAnomalyBlock(Properties properties) {
        super(properties);
    }

    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (entity instanceof ServerPlayer player && !player.isOnPortalCooldown()) {
            if (level.dimension() != QuantumRealm.LEVEL) {
                level.removeBlock(pos, false);
            }
            QuantumRealm.cross(player);
        }
    }
}
