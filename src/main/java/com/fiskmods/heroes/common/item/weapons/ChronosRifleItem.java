package com.fiskmods.heroes.common.item.weapons;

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
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * Temporal/Energy Rifle used for Chronos' Rifle and Rip Hunter's Gun.
 */
public class ChronosRifleItem extends AbstractEnergyGunItem {
    public static final String MODE_PULSE = "PULSE";
    public static final String MODE_STASIS = "STASIS";

    private final boolean temporalStasis;

    public ChronosRifleItem(Properties properties, double range, float baseDamage, boolean temporalStasis) {
        super(properties, 120, range, baseDamage,
                temporalStasis ? List.of(MODE_PULSE, MODE_STASIS) : List.of(MODE_PULSE),
                false);
        this.temporalStasis = temporalStasis;
    }

    @Override
    protected Component getModeLabel(String mode) {
        if (MODE_STASIS.equals(mode)) {
            return Component.literal("Temporal Stasis");
        }
        return Component.literal(temporalStasis ? "Temporal Pulse" : "Laser Bolt");
    }

    @Override
    protected int getBurstCost(String mode) {
        return MODE_STASIS.equals(mode) ? 24 : 10;
    }

    @Override
    protected int getBurstCooldownTicks(String mode) {
        return MODE_STASIS.equals(mode) ? 26 : 10;
    }

    @Override
    protected void fireBeamTick(Level level, Player player, ItemStack stack, String mode, int tick) {
        // Burst-mode weapon
    }

    @Override
    protected void fireBurst(Level level, Player player, ItemStack stack, String mode) {
        WeaponRaycastHelper.RaycastTarget hit = WeaponRaycastHelper.raycast(level, player, range);
        if (level instanceof ServerLevel sl) {
            spawnBeamParticles(sl, player, hit.endPos(),
                    MODE_STASIS.equals(mode) ? ParticleTypes.PORTAL : new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.45f, 0.85f, 1.0f), 0.45f));
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                MODE_STASIS.equals(mode) ? SoundEvents.ENDERMAN_TELEPORT : SoundEvents.BEACON_ACTIVATE,
                SoundSource.PLAYERS, 0.7f, MODE_STASIS.equals(mode) ? 0.8f : 1.7f);

        if (MODE_STASIS.equals(mode)) {
            AABB area = new AABB(hit.endPos(), hit.endPos()).inflate(3.5);
            for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, area, e -> e != player)) {
                target.hurt(player.damageSources().magic(), effectiveDamage(player, 0.75f));
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 4));
                target.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 100, 3));
                target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 1));
            }
        } else if (hit.entityHit() != null && hit.entityHit().getEntity() instanceof LivingEntity target) {
            target.hurt(player.damageSources().indirectMagic(player, player), effectiveDamage(player, 1.0f));
        }
    }
}
