package com.fiskmods.heroes.common.item.weapons;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * Captain Cold's Cold Gun with continuous Cold Beam and AoE Cryo Grenade modes.
 */
public class ColdGunItem extends AbstractEnergyGunItem {
    public static final String MODE_BEAM = "BEAM";
    public static final String MODE_GRENADE = "GRENADE";

    public ColdGunItem(Properties properties) {
        super(properties, 100, 24.0, 4.0f, List.of(MODE_BEAM, MODE_GRENADE), true);
    }

    @Override
    protected Component getModeLabel(String mode) {
        return MODE_GRENADE.equals(mode)
                ? Component.translatable("tooltip.cold_gun.mode.grenade")
                : Component.translatable("tooltip.cold_gun.mode.beam");
    }

    @Override
    protected void fireBeamTick(Level level, Player player, ItemStack stack, String mode, int tick) {
        WeaponRaycastHelper.RaycastTarget hit = WeaponRaycastHelper.raycast(level, player, range);
        if (level instanceof ServerLevel sl) {
            spawnBeamParticles(sl, player, hit.endPos(), ParticleTypes.SNOWFLAKE);
        }
        if (tick % 6 == 0) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.POWDER_SNOW_STEP, SoundSource.PLAYERS, 0.5f, 1.6f);
        }
        if (hit.entityHit() != null && hit.entityHit().getEntity() instanceof LivingEntity target) {
            target.hurt(player.damageSources().freeze(), effectiveDamage(player, 0.6f));
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 2));
            target.setTicksFrozen(Math.min(target.getTicksRequiredToFreeze() + 40, target.getTicksFrozen() + 60));
        } else if (hit.blockHit() != null) {
            BlockPos above = hit.blockHit().getBlockPos().relative(hit.blockHit().getDirection());
            if (level.getBlockState(above).is(Blocks.WATER)) {
                level.setBlockAndUpdate(above, Blocks.FROSTED_ICE.defaultBlockState());
            }
        }
    }

    @Override
    protected void fireBurst(Level level, Player player, ItemStack stack, String mode) {
        WeaponRaycastHelper.RaycastTarget hit = WeaponRaycastHelper.raycast(level, player, range);
        if (level instanceof ServerLevel sl) {
            spawnBeamParticles(sl, player, hit.endPos(), ParticleTypes.SNOWFLAKE);
            sl.sendParticles(ParticleTypes.ITEM_SNOWBALL, hit.endPos().x, hit.endPos().y, hit.endPos().z, 24, 1.4, 1.0, 1.4, 0.1);
        }
        level.playSound(null, hit.endPos().x, hit.endPos().y, hit.endPos().z,
                SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.9f, 1.4f);

        AABB area = new AABB(hit.endPos(), hit.endPos()).inflate(3.5);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, area, e -> e != player)) {
            target.hurt(player.damageSources().freeze(), effectiveDamage(player, 1.5f));
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 120, 3));
            target.setTicksFrozen(target.getTicksRequiredToFreeze() + 80);
        }
    }
}
