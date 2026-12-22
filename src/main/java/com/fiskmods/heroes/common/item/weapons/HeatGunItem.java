package com.fiskmods.heroes.common.item.weapons;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * Heatwave's Heat Gun with continuous Flame Stream and AoE Fire Blast modes.
 */
public class HeatGunItem extends AbstractEnergyGunItem {
    public static final String MODE_STREAM = "STREAM";
    public static final String MODE_BLAST = "BLAST";

    public HeatGunItem(Properties properties) {
        super(properties, 100, 20.0, 4.5f, List.of(MODE_STREAM, MODE_BLAST), true);
    }

    @Override
    protected Component getModeLabel(String mode) {
        return Component.literal(MODE_BLAST.equals(mode) ? "Fire Blast" : "Flame Stream");
    }

    @Override
    protected void fireBeamTick(Level level, Player player, ItemStack stack, String mode, int tick) {
        WeaponRaycastHelper.RaycastTarget hit = WeaponRaycastHelper.raycast(level, player, range);
        if (level instanceof ServerLevel sl) {
            spawnBeamParticles(sl, player, hit.endPos(), ParticleTypes.FLAME);
        }
        if (tick % 6 == 0) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.5f, 1.2f);
        }
        if (hit.entityHit() != null && hit.entityHit().getEntity() instanceof LivingEntity target) {
            target.hurt(player.damageSources().inFire(), effectiveDamage(player, 0.65f));
            target.setSecondsOnFire(5);
            // Original HeatSource.HEAT_GUN: 170 ticks of the stream overheat a metal skin
            com.fiskmods.heroes.common.hero.modifier.MetalSkinModifier.applyHeatTransfer(target, 170.0);
        } else if (hit.blockHit() != null) {
            BlockPos pos = hit.blockHit().getBlockPos();
            if (level.getBlockState(pos).is(Blocks.ICE) || level.getBlockState(pos).is(Blocks.FROSTED_ICE)) {
                level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
            }
        }
    }

    @Override
    protected void fireBurst(Level level, Player player, ItemStack stack, String mode) {
        WeaponRaycastHelper.RaycastTarget hit = WeaponRaycastHelper.raycast(level, player, range);
        if (level instanceof ServerLevel sl) {
            spawnBeamParticles(sl, player, hit.endPos(), ParticleTypes.FLAME);
            sl.sendParticles(ParticleTypes.LAVA, hit.endPos().x, hit.endPos().y, hit.endPos().z, 16, 1.2, 0.8, 1.2, 0.1);
        }
        level.playSound(null, hit.endPos().x, hit.endPos().y, hit.endPos().z,
                SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.9f, 1.0f);

        AABB area = new AABB(hit.endPos(), hit.endPos()).inflate(3.0);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, area, e -> e != player)) {
            target.hurt(player.damageSources().onFire(), effectiveDamage(player, 1.6f));
            target.setSecondsOnFire(7);
        }
    }
}
