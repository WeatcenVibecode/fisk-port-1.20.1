package com.fiskmods.heroes.common.item.weapons;

import net.minecraftforge.network.PacketDistributor;
import net.minecraft.world.phys.Vec3;
import com.fiskmods.heroes.common.network.ShotRayPacket;
import com.fiskmods.heroes.common.network.ModNetwork;
import com.fiskmods.heroes.common.hero.HeroAttribute;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import java.util.function.Consumer;

/**
 * Ballistic firearm supporting single/dual-wield NBT ("Dual"), magazine ammo, burst/single mode, and reload.
 */
public class BallisticGunItem extends Item {
    public static final String TAG_DUAL = "Dual";
    public static final String TAG_AMMO = "Ammo";
    public static final String TAG_BURST = "Burst";

    private final int magazineSize;
    private final float baseDamage;
    private final double range;
    private final int cooldownTicks;
    private final boolean supportsBurst;
    private final String dualTranslationKey;

    public BallisticGunItem(
            Properties properties,
            int magazineSize,
            float baseDamage,
            double range,
            int cooldownTicks,
            boolean supportsBurst,
            String dualTranslationKey
    ) {
        super(properties.stacksTo(1));
        this.magazineSize = magazineSize;
        this.baseDamage = baseDamage;
        this.range = range;
        this.cooldownTicks = cooldownTicks;
        this.supportsBurst = supportsBurst;
        this.dualTranslationKey = dualTranslationKey;
    }

    public static boolean isDual(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.getBoolean(TAG_DUAL);
    }

    public static void setDual(ItemStack stack, boolean dual) {
        stack.getOrCreateTag().putBoolean(TAG_DUAL, dual);
    }

    public int getEffectiveMaxAmmo(ItemStack stack) {
        return isDual(stack) ? magazineSize * 2 : magazineSize;
    }

    public int getAmmo(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        int max = getEffectiveMaxAmmo(stack);
        if (tag == null || !tag.contains(TAG_AMMO)) {
            return max;
        }
        return Math.max(0, Math.min(max, tag.getInt(TAG_AMMO)));
    }

    public void setAmmo(ItemStack stack, int ammo) {
        stack.getOrCreateTag().putInt(TAG_AMMO, Math.max(0, Math.min(getEffectiveMaxAmmo(stack), ammo)));
    }

    public static boolean isBurstMode(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.getBoolean(TAG_BURST);
    }

    public static void setBurstMode(ItemStack stack, boolean burst) {
        stack.getOrCreateTag().putBoolean(TAG_BURST, burst);
    }

    @Override
    public Component getName(ItemStack stack) {
        if (isDual(stack)) {
            return Component.translatable(dualTranslationKey);
        }
        return super.getName(stack);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide()) {
                int max = getEffectiveMaxAmmo(stack);
                if (getAmmo(stack) < max) {
                    setAmmo(stack, max);
                    player.getCooldowns().addCooldown(this, 20);
                    level.playSound(null, player.getX(), player.getY(), player.getZ(),
                            SoundEvents.IRON_DOOR_CLOSE, SoundSource.PLAYERS, 0.7f, 1.5f);
                } else if (supportsBurst) {
                    boolean next = !isBurstMode(stack);
                    setBurstMode(stack, next);
                    player.displayClientMessage(Component.translatable("tooltip.mode",
                            Component.translatable(next ? "tooltip.beretta_93r.mode.burst" : "tooltip.beretta_93r.mode.single")), true);
                }
            }
            return InteractionResultHolder.consume(stack);
        }

        if (!canShoot(player)) {
            return InteractionResultHolder.pass(stack);
        }

        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }

        int ammo = getAmmo(stack);
        int shots = (supportsBurst && isBurstMode(stack)) ? Math.min(3, Math.max(1, ammo)) : 1;
        if (ammo <= 0 && !player.getAbilities().instabuild) {
            if (!level.isClientSide()) {
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.6f, 1.5f);
            }
            return InteractionResultHolder.fail(stack);
        }

        if (level.isClientSide()) {
            com.fiskmods.heroes.client.render.weapon.HeroWeaponClient.shot(player, isDual(stack));
        }
        if (!level.isClientSide()) {
            float damage = baseDamage + WeaponRaycastHelper.getHeroAttributeBonus(player, HeroAttribute.WEAPON_DAMAGE);
            if (isDual(stack)) {
                damage *= 1.2f;
            }
            for (int i = 0; i < shots; i++) {
                WeaponRaycastHelper.RaycastTarget hit = WeaponRaycastHelper.raycast(level, player, range);
                if (level instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.SMOKE, hit.endPos().x, hit.endPos().y, hit.endPos().z, 3, 0.05, 0.05, 0.05, 0.01);
                    // The tracer: original bullets fly 25 blocks a tick with a two tick trail; radius -1 marks a bullet
                    Vec3 eye = player.getEyePosition();
                    ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                            new ShotRayPacket(player.getId(), eye, hit.endPos(),
                                    (float) (eye.distanceTo(hit.endPos()) / 25.0), -1.0f, 2));
                }
                if (hit.entityHit() != null && hit.entityHit().getEntity() instanceof LivingEntity target) {
                    target.hurt(player.damageSources().mobProjectile(player, player), damage);
                }
            }
            if (!player.getAbilities().instabuild) {
                setAmmo(stack, ammo - shots);
            }
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 0.8f, 1.6f);
        }

        player.getCooldowns().addCooldown(this, cooldownTicks);
        return InteractionResultHolder.consume(stack);
    }

    /** Original {@code ItemGun.canUseGun}: a suit that knows guns, taking aim. */
    private static boolean canShoot(Player player) {
        var hero = com.fiskmods.heroes.common.hero.HeroHelper.getHero(player);
        var data = com.fiskmods.heroes.common.data.HeroDataProvider.get(player).orElse(null);
        return hero != null && data != null && data.getBoolean("fiskheroes:aiming")
                && hero.getHasPermission() != null && hero.getHasPermission().test(
                        com.fiskmods.heroes.common.hero.HeroHelper.createProxy(player, data), "USE_GUN");
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        int max = getEffectiveMaxAmmo(stack);
        tooltip.add(Component.translatable("tooltip.gun.ammo", getAmmo(stack), max).withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("tooltip.gun.damage", baseDamage).withStyle(ChatFormatting.AQUA));
        if (supportsBurst) {
            tooltip.add(Component.translatable("tooltip.mode",
                    Component.translatable(isBurstMode(stack) ? "tooltip.beretta_93r.mode.burst" : "tooltip.beretta_93r.mode.single"))
                    .withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.literal("Shift + Right-Click: Reload / Mode").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(com.fiskmods.heroes.client.render.weapon.HeroWeaponClient.INSTANCE);
    }
}
