package com.fiskmods.heroes.mixin;

import com.fiskmods.heroes.common.data.HeroDataProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Original {@code SpeedsterPerms.WATER_RUN}: still water carries a speedster sprinting at four bars or more, its
 * surface solid under them.
 */
@Mixin(LiquidBlock.class)
public abstract class WaterRunMixin {
    private static final VoxelShape fiskheroes$SURFACE = Block.box(0.0, 0.0, 0.0, 16.0, 16.0 * 8.0 / 9.0, 16.0);

    @Inject(method = "getCollisionShape", at = @At("HEAD"), cancellable = true)
    private void fiskheroes$runOnWater(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context,
            CallbackInfoReturnable<VoxelShape> cir) {
        if (!(context instanceof EntityCollisionContext entities) || !(entities.getEntity() instanceof LivingEntity runner)
                || !runner.isSprinting() || state.getValue(LiquidBlock.LEVEL) != 0
                || !state.getFluidState().is(FluidTags.WATER) || !level.getFluidState(pos.above()).isEmpty()
                // Feet a little wet still counts, as the original's smaller box for "in water" did
                || runner.getFluidHeight(FluidTags.WATER) > 0.4
                || !context.isAbove(fiskheroes$SURFACE, pos, true)) {
            return;
        }
        if (HeroDataProvider.get(runner).map(data -> data.getBoolean("fiskheroes:speeding")
                && data.getInt("fiskheroes:speed") >= 4).orElse(false)) {
            cir.setReturnValue(fiskheroes$SURFACE);
        }
    }
}
