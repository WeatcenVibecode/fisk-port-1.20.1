package com.fiskmods.heroes.common.item.weapons;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.ToolAction;
import net.minecraftforge.common.ToolActions;

import javax.annotation.Nullable;
import java.util.List;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import java.util.function.Consumer;

/**
 * Tactical Tonfa supporting Dual mode, defensive baton block, and toggleable Electrified stun strikes.
 */
public class TacticalTonfaItem extends SwordItem {
    public static final String TAG_DUAL = "Dual";
    public static final String TAG_ELECTRIFIED = "Electrified";

    public TacticalTonfaItem(Tier tier, int attackDamageModifier, float attackSpeedModifier, Properties properties) {
        super(tier, attackDamageModifier, attackSpeedModifier, properties);
    }

    public static boolean isDual(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.getBoolean(TAG_DUAL);
    }

    public static void setDual(ItemStack stack, boolean dual) {
        stack.getOrCreateTag().putBoolean(TAG_DUAL, dual);
    }

    public static boolean isElectrified(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.getBoolean(TAG_ELECTRIFIED);
    }

    public static void setElectrified(ItemStack stack, boolean electrified) {
        stack.getOrCreateTag().putBoolean(TAG_ELECTRIFIED, electrified);
    }

    @Override
    public Component getName(ItemStack stack) {
        if (isDual(stack)) {
            return Component.translatable("item.tactical_tonfa.dual.name");
        }
        return super.getName(stack);
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BLOCK;
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 72000;
    }

    @Override
    public boolean canPerformAction(ItemStack stack, ToolAction toolAction) {
        return ToolActions.DEFAULT_SHIELD_ACTIONS.contains(toolAction) || super.canPerformAction(stack, toolAction);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide()) {
                boolean next = !isElectrified(stack);
                setElectrified(stack, next);
                player.displayClientMessage(Component.literal("Shock Baton: " + (next ? "ON" : "OFF")), true);
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.5f, next ? 1.6f : 0.8f);
            }
            return InteractionResultHolder.consume(stack);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (isElectrified(stack)) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1));
            target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 0));
            if (attacker.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                        target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(),
                        10, 0.25, 0.25, 0.25, 0.05);
            }
        }
        return super.hurtEnemy(stack, target, attacker);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("Dual Mode: " + (isDual(stack) ? "Enabled" : "Single")).withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.literal("Shock Mode: " + (isElectrified(stack) ? "Electrified" : "Standard"))
                .withStyle(isElectrified(stack) ? ChatFormatting.YELLOW : ChatFormatting.GRAY));
        tooltip.add(Component.literal("Right-Click: Guard | Shift+Right-Click: Toggle Shock").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(com.fiskmods.heroes.client.render.weapon.HeroWeaponClient.INSTANCE);
    }

    @Override
    public boolean onEntitySwing(ItemStack stack, LivingEntity entity) {
        if (entity.level().isClientSide()) {
            com.fiskmods.heroes.client.render.weapon.HeroWeaponClient.tonfaSwung(entity, entity.swingingArm);
        }
        return false;
    }
}
