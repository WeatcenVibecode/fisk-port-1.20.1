package com.fiskmods.heroes.common.item.weapons;

import com.fiskmods.heroes.common.hero.HeroAttribute;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import java.util.function.Consumer;

/**
 * Shared base class for charge-based energy weapons (Cold Gun, Heat Gun, Chronos Rifle, Rip Hunter's Gun).
 */
public abstract class AbstractEnergyGunItem extends Item {
    public static final String TAG_CHARGE = "Charge";
    public static final String TAG_MODE = "Mode";

    protected final int maxCharge;
    protected final double range;
    protected final float baseDamage;
    protected final List<String> modes;
    protected final boolean continuousModeZero;

    protected AbstractEnergyGunItem(Properties properties, int maxCharge, double range, float baseDamage, List<String> modes, boolean continuousModeZero) {
        super(properties.stacksTo(1));
        this.maxCharge = maxCharge;
        this.range = range;
        this.baseDamage = baseDamage;
        this.modes = modes;
        this.continuousModeZero = continuousModeZero;
    }

    public int getMaxCharge() {
        return maxCharge;
    }

    public static int getCharge(ItemStack stack, int defaultMax) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.contains(TAG_CHARGE) ? tag.getInt(TAG_CHARGE) : defaultMax;
    }

    public static void setCharge(ItemStack stack, int charge, int max) {
        stack.getOrCreateTag().putInt(TAG_CHARGE, Math.max(0, Math.min(max, charge)));
    }

    public String getMode(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains(TAG_MODE)) {
            String m = tag.getString(TAG_MODE);
            if (modes.contains(m)) {
                return m;
            }
        }
        return modes.get(0);
    }

    public void setMode(ItemStack stack, String mode) {
        if (modes.contains(mode)) {
            stack.getOrCreateTag().putString(TAG_MODE, mode);
        }
    }

    public String cycleMode(ItemStack stack) {
        String current = getMode(stack);
        int idx = modes.indexOf(current);
        String next = modes.get((idx + 1) % modes.size());
        setMode(stack, next);
        return next;
    }

    protected Component getModeLabel(String mode) {
        return Component.literal(mode);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return getCharge(stack, maxCharge) < maxCharge;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0f * getCharge(stack, maxCharge) / Math.max(1, maxCharge));
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 72000;
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
        if (!level.isClientSide() && level.getGameTime() % 10 == 0) {
            if (!(entity instanceof LivingEntity living) || !living.isUsingItem() || living.getUseItem() != stack) {
                int current = getCharge(stack, maxCharge);
                if (current < maxCharge) {
                    setCharge(stack, current + 2, maxCharge);
                }
            }
        }
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown() && modes.size() > 1) {
            if (!level.isClientSide()) {
                String next = cycleMode(stack);
                player.displayClientMessage(Component.translatable("tooltip.mode", getModeLabel(next)), true);
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.UI_BUTTON_CLICK.get(), SoundSource.PLAYERS, 0.5f, 1.4f);
            }
            return InteractionResultHolder.consume(stack);
        }

        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }

        String mode = getMode(stack);
        boolean continuous = continuousModeZero && mode.equals(modes.get(0));
        if (continuous) {
            if (getCharge(stack, maxCharge) <= 0 && !player.getAbilities().instabuild) {
                return InteractionResultHolder.fail(stack);
            }
            player.startUsingItem(hand);
            return InteractionResultHolder.consume(stack);
        } else {
            int cost = getBurstCost(mode);
            if (getCharge(stack, maxCharge) < cost && !player.getAbilities().instabuild) {
                return InteractionResultHolder.fail(stack);
            }
            if (!level.isClientSide()) {
                if (!player.getAbilities().instabuild) {
                    setCharge(stack, getCharge(stack, maxCharge) - cost, maxCharge);
                }
                fireBurst(level, player, stack, mode);
            }
            player.getCooldowns().addCooldown(this, getBurstCooldownTicks(mode));
            return InteractionResultHolder.consume(stack);
        }
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remainingUseDuration) {
        if (level.isClientSide() || !(entity instanceof Player player)) return;
        int tick = getUseDuration(stack) - remainingUseDuration;
        if (tick % 2 != 0) return;

        int charge = getCharge(stack, maxCharge);
        if (charge <= 0 && !player.getAbilities().instabuild) {
            player.stopUsingItem();
            return;
        }
        if (!player.getAbilities().instabuild) {
            setCharge(stack, charge - 1, maxCharge);
        }
        fireBeamTick(level, player, stack, getMode(stack), tick);
    }

    protected float effectiveDamage(Player player, float multiplier) {
        return baseDamage * multiplier + WeaponRaycastHelper.getHeroAttributeBonus(player, HeroAttribute.WEAPON_DAMAGE);
    }

    protected void spawnBeamParticles(ServerLevel level, Player player, Vec3 endPos, ParticleOptions particle) {
        Vec3 start = player.getEyePosition().add(0, -0.15, 0);
        Vec3 delta = endPos.subtract(start);
        int steps = Math.max(4, Math.min(24, (int) (delta.length() * 1.5)));
        for (int i = 1; i <= steps; i++) {
            double t = (double) i / steps;
            Vec3 p = start.lerp(endPos, t);
            level.sendParticles(particle, p.x, p.y, p.z, 1, 0.02, 0.02, 0.02, 0.0);
        }
    }

    protected int getBurstCost(String mode) {
        return 15;
    }

    protected int getBurstCooldownTicks(String mode) {
        return 18;
    }

    protected abstract void fireBeamTick(Level level, Player player, ItemStack stack, String mode, int tick);

    protected abstract void fireBurst(Level level, Player player, ItemStack stack, String mode);

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.mode", getModeLabel(getMode(stack))).withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.gun.damage", baseDamage).withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("tooltip.gun.range", (int) range).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("Charge: " + getCharge(stack, maxCharge) + "/" + maxCharge).withStyle(ChatFormatting.GREEN));
        if (modes.size() > 1) {
            tooltip.add(Component.literal("Shift + Right-Click: Switch Mode").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(com.fiskmods.heroes.client.render.weapon.HeroWeaponClient.INSTANCE);
    }
}
