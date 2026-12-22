package com.fiskmods.heroes.common.item.weapons;

import com.fiskmods.heroes.common.projectile.EnergyProjectileEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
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
        if (!MODE_STASIS.equals(mode)) {
            fireBolt(level, player);
            return;
        }
        WeaponRaycastHelper.RaycastTarget hit = WeaponRaycastHelper.raycast(level, player, range);
        if (level instanceof ServerLevel sl) {
            spawnBeamParticles(sl, player, hit.endPos(), ParticleTypes.PORTAL);
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.7f, 0.8f);
        AABB area = new AABB(hit.endPos(), hit.endPos()).inflate(3.5);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, area, e -> e != player)) {
            target.hurt(player.damageSources().magic(), effectiveDamage(player, 0.75f));
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 4));
            target.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 100, 3));
            target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 1));
        }
    }

    /** Original {@code ItemChronosRifle} and {@code ItemRipHuntersGun}: an energy bolt, explosive from the rifle. */
    private void fireBolt(Level level, Player player) {
        EnergyProjectileEntity bolt = new EnergyProjectileEntity(level, player, EnergyProjectileEntity.Kind.BOLT);
        double yaw = Math.toRadians(player.getYRot());
        bolt.setPos(player.getX() - Math.cos(yaw) * 0.16, player.getEyeY() - 0.1, player.getZ() - Math.sin(yaw) * 0.16);
        bolt.setDamage(effectiveDamage(player, 1.0f));
        bolt.setExplosive(temporalStasis);
        bolt.launch(player.getLookAngle(), 1.0f);
        level.addFreshEntity(bolt);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvent.createVariableRangeEvent(new ResourceLocation("fiskheroes",
                        temporalStasis ? "item.chronosrifle.shoot" : "item.ripsgun.shoot")),
                SoundSource.PLAYERS, 1.0f, 1.0f / (level.random.nextFloat() * 0.3f + 0.7f));
    }
}
