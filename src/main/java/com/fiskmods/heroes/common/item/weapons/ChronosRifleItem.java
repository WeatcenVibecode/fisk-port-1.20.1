package com.fiskmods.heroes.common.item.weapons;

import com.fiskmods.heroes.common.projectile.EnergyProjectileEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Temporal/Energy Rifle used for Chronos' Rifle and Rip Hunter's Gun.
 */
public class ChronosRifleItem extends AbstractEnergyGunItem {
    public static final String MODE_PULSE = "PULSE";

    private final boolean explosive;

    public ChronosRifleItem(Properties properties, double range, float baseDamage, boolean explosive) {
        super(properties, 120, range, baseDamage,
                List.of(MODE_PULSE),
                false);
        this.explosive = explosive;
    }

    /** Original {@code ItemChronosRifle}: it only fires while aimed. */
    @Override
    public net.minecraft.world.InteractionResultHolder<ItemStack> use(Level level, Player player,
                                                                   net.minecraft.world.InteractionHand hand) {
        boolean aiming = com.fiskmods.heroes.common.data.HeroDataProvider.get(player)
                .map(data -> data.getBoolean("fiskheroes:aiming")).orElse(false);
        return aiming ? super.use(level, player, hand)
                : net.minecraft.world.InteractionResultHolder.pass(player.getItemInHand(hand));
    }

    @Override
    protected Component getModeLabel(String mode) {
        return Component.literal(explosive ? "Temporal Pulse" : "Laser Bolt");
    }

    @Override
    protected int getBurstCost(String mode) {
        return 10;
    }

    @Override
    protected int getBurstCooldownTicks(String mode) {
        return 10;
    }

    @Override
    protected void fireBeamTick(Level level, Player player, ItemStack stack, String mode, int tick) {
        // Burst-mode weapon
    }

    @Override
    protected void fireBurst(Level level, Player player, ItemStack stack, String mode) {
        fireBolt(level, player);
    }

    /** Original {@code ItemChronosRifle} and {@code ItemRipHuntersGun}: an energy bolt, explosive from the rifle. */
    private void fireBolt(Level level, Player player) {
        EnergyProjectileEntity bolt = new EnergyProjectileEntity(level, player, EnergyProjectileEntity.Kind.BOLT);
        double yaw = Math.toRadians(player.getYRot());
        bolt.setPos(player.getX() - Math.cos(yaw) * 0.16, player.getEyeY() - 0.1, player.getZ() - Math.sin(yaw) * 0.16);
        bolt.setDamage(effectiveDamage(player, 1.0f));
        bolt.setExplosive(explosive);
        bolt.launch(player.getLookAngle(), 1.0f);
        level.addFreshEntity(bolt);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvent.createVariableRangeEvent(new ResourceLocation("fiskheroes",
                        explosive ? "item.chronosrifle.shoot" : "item.ripsgun.shoot")),
                SoundSource.PLAYERS, 1.0f, 1.0f / (level.random.nextFloat() * 0.3f + 0.7f));
    }
}
