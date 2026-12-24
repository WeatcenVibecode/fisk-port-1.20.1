package com.fiskmods.heroes.common.item.weapons;

import com.fiskmods.heroes.common.hero.HeroAttribute;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import java.util.function.Consumer;

/**
 * Compound Bow with enhanced arrow velocity, Quiver integration, and hero bow-drawback attribute support.
 */
public class CompoundBowItem extends BowItem {
    public static final String TAG_BROKEN = "Broken";
    public static final String TAG_HORIZONTAL = "Horizontal";

    public CompoundBowItem(Properties properties) {
        super(properties.durability(512));
    }

    public static boolean isBroken(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.getBoolean(TAG_BROKEN);
    }

    public static void setBroken(ItemStack stack, boolean broken) {
        stack.getOrCreateTag().putBoolean(TAG_BROKEN, broken);
    }

    public static boolean isHorizontal(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.getBoolean(TAG_HORIZONTAL);
    }

    public static void setHorizontal(ItemStack stack, boolean horizontal) {
        stack.getOrCreateTag().putBoolean(TAG_HORIZONTAL, horizontal);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack bow = player.getItemInHand(hand);
        if (isBroken(bow)) {
            if (!level.isClientSide()) {
                player.displayClientMessage(Component.translatable("tooltip.bow.broken").withStyle(ChatFormatting.RED), true);
            }
            return InteractionResultHolder.fail(bow);
        }
        if (player.isShiftKeyDown() && findAmmo(player, bow).isEmpty()) {
            if (!level.isClientSide()) {
                setHorizontal(bow, !isHorizontal(bow));
            }
            return InteractionResultHolder.consume(bow);
        }
        boolean hasAmmo = !findAmmo(player, bow).isEmpty();
        if (!player.getAbilities().instabuild && !hasAmmo) {
            return InteractionResultHolder.fail(bow);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(bow);
    }

    private ItemStack findAmmo(Player player, ItemStack bow) {
        ItemStack quiver = QuiverItem.findQuiverWithArrows(player);
        if (quiver != null) {
            ItemStack selected = QuiverItem.getSelectedArrow(quiver);
            if (!selected.isEmpty()) {
                return selected;
            }
        }
        ItemStack vanilla = player.getProjectile(bow);
        return vanilla.isEmpty() && player.getAbilities().instabuild ? new ItemStack(Items.ARROW) : vanilla;
    }

    /**
     * As the original {@code EntityTrickArrow.shootFrom}: the arrow flies where the archer looks, without taking over
     * their motion, which would throw it off course in flight.
     */
    private static void loose(AbstractArrow arrow, Player player, float turn, float speed) {
        var way = net.minecraft.world.phys.Vec3.directionFromRotation(player.getXRot(), player.getYRot() + turn);
        arrow.shoot(way.x, way.y, way.z, speed, 0.5f);
    }

    /** Trick arrows are not in the vanilla arrow tag, so that only this bow looses them. */
    @Override
    public java.util.function.Predicate<ItemStack> getAllSupportedProjectiles() {
        return stack -> stack.getItem() instanceof ArrowItem;
    }

    @Override
    public void releaseUsing(ItemStack bow, Level level, LivingEntity entity, int timeLeft) {
        if (!(entity instanceof Player player) || isBroken(bow)) {
            return;
        }

        boolean creativeOrInfinity = player.getAbilities().instabuild
                || EnchantmentHelper.getItemEnchantmentLevel(Enchantments.INFINITY_ARROWS, bow) > 0;
        ItemStack quiver = QuiverItem.findQuiverWithArrows(player);
        ItemStack ammo = quiver != null ? QuiverItem.getSelectedArrow(quiver) : player.getProjectile(bow);
        if (ammo.isEmpty() && creativeOrInfinity) {
            ammo = new ItemStack(Items.ARROW);
        }
        if (ammo.isEmpty()) {
            return;
        }

        int drawTicks = this.getUseDuration(bow) - timeLeft;
        // Original ItemCompoundBow: a 30 tick draw, shortened by the suit's bow drawback attribute
        float drawTime = (float) Math.max(1.0, WeaponRaycastHelper.getHeroReducedAttribute(player, HeroAttribute.BOW_DRAWBACK, 30.0));
        float f = drawTicks / drawTime;
        float power = Math.min((f * f + f * 2.0f) / 3.0f, 1.0f);
        if (power < 0.1f) {
            return;
        }

        if (!level.isClientSide()) {
            ArrowItem arrowItem = ammo.getItem() instanceof ArrowItem a ? a : (ArrowItem) Items.ARROW;
            AbstractArrow arrow = arrowItem.createArrow(level, ammo, player);
            if (ammo.is(Items.ARROW)) {
                // The mod's arrow in flight; picked up it is the vanilla one that was loosed
                var plain = new com.fiskmods.heroes.common.projectile.TrickArrowEntity(level, player,
                        com.fiskmods.heroes.common.projectile.TrickArrowType.NORMAL);
                plain.setVanillaPickup();
                plain.pickup = AbstractArrow.Pickup.ALLOWED;
                arrow = plain;
            }
            loose(arrow, player, 0.0f, power * 3.8f);
            if (power >= 1.0f) {
                arrow.setCritArrow(true);
            }

            float arrowBonus = WeaponRaycastHelper.getHeroAttributeBonus(player, HeroAttribute.WEAPON_DAMAGE);
            arrow.setBaseDamage(arrow.getBaseDamage() * 1.3 + arrowBonus * 0.5);

            int powerEnch = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.POWER_ARROWS, bow);
            if (powerEnch > 0) {
                arrow.setBaseDamage(arrow.getBaseDamage() + powerEnch * 0.5 + 0.5);
            }
            int punchEnch = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.PUNCH_ARROWS, bow);
            if (punchEnch > 0) {
                arrow.setKnockback(punchEnch);
            }
            if (EnchantmentHelper.getItemEnchantmentLevel(Enchantments.FLAMING_ARROWS, bow) > 0) {
                arrow.setSecondsOnFire(100);
            }

            bow.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(player.getUsedItemHand()));
            boolean infinite = creativeOrInfinity && ammo.is(Items.ARROW);
            if (infinite) {
                arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
            }
            level.addFreshEntity(arrow);
            if (arrowItem instanceof TrickArrowItem trick && trick.type().isTripleVolley()) {
                var payload = trick.type() == com.fiskmods.heroes.common.projectile.TrickArrowType.TRIPLE_EXPLOSIVE
                        ? com.fiskmods.heroes.common.projectile.TrickArrowType.EXPLOSIVE
                        : com.fiskmods.heroes.common.projectile.TrickArrowType.NORMAL;
                for (float turn : new float[]{-7.5f, 7.5f}) {
                    var side = new com.fiskmods.heroes.common.projectile.TrickArrowEntity(level, player, payload);
                    loose(side, player, turn, power * 3.8f);
                    side.pickup = AbstractArrow.Pickup.DISALLOWED;
                    level.addFreshEntity(side);
                }
            }

            if (!infinite) {
                if (quiver != null) {
                    QuiverItem.consumeOneArrow(quiver, false);
                } else {
                    ammo.shrink(1);
                    if (ammo.isEmpty()) {
                        player.getInventory().removeItem(ammo);
                    }
                }
            }
        }

        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 1.0f,
                1.0f / (level.getRandom().nextFloat() * 0.4f + 1.2f) + power * 0.5f);
        player.awardStat(Stats.ITEM_USED.get(this));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        if (isBroken(stack)) {
            tooltip.add(Component.translatable("tooltip.bow.broken").withStyle(ChatFormatting.RED));
        }
        tooltip.add(Component.literal("High-Velocity Compound Bow (+30% Damage)").withStyle(ChatFormatting.AQUA));
        if (isHorizontal(stack)) {
            tooltip.add(Component.literal("Stance: Horizontal").withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(com.fiskmods.heroes.client.render.weapon.HeroWeaponClient.INSTANCE);
    }
}
