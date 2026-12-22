package com.fiskmods.heroes.common.bullet;

import com.fiskmods.heroes.common.block.BlocksItemsModule;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Original {@code TileEntityBulletPress}: only the stamp's movement, and what it does to whatever is under it. */
public class BulletPressBlockEntity extends BlockEntity {
    public float press;
    public float previousPress;

    public BulletPressBlockEntity(BlockPos pos, BlockState state) {
        super(BlocksItemsModule.BULLET_PRESS_BE.get(), pos, state);
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).expandTowards(0.0, 1.0, 0.0);
    }

    public void stamp() {
        if (level == null || level.isClientSide()) {
            return;
        }
        level.blockEvent(worldPosition, getBlockState().getBlock(), 1, 0);
        level.playSound(null, worldPosition, net.minecraft.sounds.SoundEvent.createVariableRangeEvent(
                        new net.minecraft.resources.ResourceLocation("fiskheroes", "block.bulletpress.press")),
                SoundSource.BLOCKS, 0.5f, level.random.nextFloat() * 0.1f + 0.9f);
        AABB gap = new AABB(worldPosition.getX() + 0.1875, worldPosition.getY() + 1.25, worldPosition.getZ() + 0.1875,
                worldPosition.getX() + 0.8125, worldPosition.getY() + 1.5, worldPosition.getZ() + 0.8125);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, gap)) {
            if (entity.getBoundingBox().minY >= gap.minY && entity.getBoundingBox().maxY <= gap.maxY) {
                entity.hurt(level.damageSources().generic(), 1.0f + entity.getHealth() + entity.getAbsorptionAmount());
            }
        }
    }

    @Override
    public boolean triggerEvent(int id, int value) {
        if (id != 1) {
            return super.triggerEvent(id, value);
        }
        if (level != null && level.isClientSide()) {
            press = 1.0f;
            for (int i = 0; i < 3; i++) {
                level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ANVIL.defaultBlockState()),
                        worldPosition.getX() + 0.5, worldPosition.getY() + 1.26, worldPosition.getZ() + 0.5,
                        (level.random.nextFloat() * 2 - 1) * 0.4, 0, (level.random.nextFloat() * 2 - 1) * 0.4);
            }
        }
        return true;
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, BulletPressBlockEntity press) {
        press.previousPress = press.press;
        press.press -= press.press / 3.0f;
        if (press.press < 0.01f) {
            press.press = 0.0f;
        }
    }
}
