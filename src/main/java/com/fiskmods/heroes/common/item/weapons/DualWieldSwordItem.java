package com.fiskmods.heroes.common.item.weapons;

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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import java.util.function.Consumer;

/**
 * Melee weapon supporting optional Dual-Wield NBT ("Dual") and forward dash-cleave attack on right-click.
 */
public class DualWieldSwordItem extends SwordItem {
    public static final String TAG_DUAL = "Dual";

    private final boolean dualCapable;
    @Nullable
    private final String dualTranslationKey;

    public DualWieldSwordItem(
            Tier tier,
            int attackDamageModifier,
            float attackSpeedModifier,
            Properties properties,
            boolean dualCapable,
            @Nullable String dualTranslationKey
    ) {
        super(tier, attackDamageModifier, attackSpeedModifier, properties);
        this.dualCapable = dualCapable;
        this.dualTranslationKey = dualTranslationKey;
    }

    public static boolean isDual(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.getBoolean(TAG_DUAL);
    }

    public static void setDual(ItemStack stack, boolean dual) {
        stack.getOrCreateTag().putBoolean(TAG_DUAL, dual);
    }

    @Override
    public Component getName(ItemStack stack) {
        if (dualCapable && isDual(stack) && dualTranslationKey != null) {
            return Component.translatable(dualTranslationKey);
        }
        return super.getName(stack);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (dualCapable && player.isShiftKeyDown()) {
            if (!level.isClientSide()) {
                setDual(stack, !isDual(stack));
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.ARMOR_EQUIP_IRON, SoundSource.PLAYERS, 0.5f, 1.3f);
            }
            return InteractionResultHolder.consume(stack);
        }

        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }

        player.getCooldowns().addCooldown(this, 20);
        Vec3 forward = player.getLookAngle().multiply(1.0, 0.25, 1.0).normalize().scale(0.85);
        player.push(forward.x, 0.15, forward.z);
        player.hurtMarked = true;

        if (!level.isClientSide()) {
            float cleaveDmg = getDamage() + 1.5f + WeaponRaycastHelper.getHeroAttributeBonus(player, HeroAttribute.WEAPON_DAMAGE);
            if (isDual(stack)) {
                cleaveDmg *= 1.2f;
            }
            Vec3 center = player.position().add(player.getLookAngle().scale(2.0)).add(0, 1.0, 0);
            AABB area = new AABB(center, center).inflate(2.2);
            for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, area, e -> e != player)) {
                target.hurt(player.damageSources().playerAttack(player), cleaveDmg);
            }
            if (level instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.SWEEP_ATTACK, center.x, center.y, center.z, 2, 0.4, 0.2, 0.4, 0.0);
            }
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.8f, 1.15f);
        }

        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        if (dualCapable) {
            tooltip.add(Component.literal("Stance: " + (isDual(stack) ? "Dual Wield (+20% Cleave)" : "Single")).withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.literal("Right-Click: Dash Slash | Shift+Right-Click: Toggle Dual").withStyle(ChatFormatting.DARK_GRAY));
        } else {
            tooltip.add(Component.literal("Right-Click: Sweeping Dash Slash").withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(com.fiskmods.heroes.client.render.weapon.HeroWeaponClient.INSTANCE);
    }
}
