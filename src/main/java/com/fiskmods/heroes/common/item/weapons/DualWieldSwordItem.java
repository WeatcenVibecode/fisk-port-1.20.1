package com.fiskmods.heroes.common.item.weapons;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import java.util.function.Consumer;

/**
 * Melee weapon supporting optional Dual-Wield NBT ("Dual") and the 1.7.10 right click.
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

        // Original: the scythe and the bo staff have no use; a dual pair swings the other hand; one sword blocks
        if (isPlain()) {
            return InteractionResultHolder.pass(stack);
        }
        if (isDual(stack)) {
            player.swing(InteractionHand.OFF_HAND, true);
            return InteractionResultHolder.consume(stack);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    private boolean isPlain() {
        return !dualCapable && (this == com.fiskmods.heroes.common.block.BlocksItemsModule.BO_STAFF.get()
                || this == com.fiskmods.heroes.common.block.BlocksItemsModule.RUPTURES_SCYTHE.get());
    }

    @Override
    public net.minecraft.world.item.UseAnim getUseAnimation(ItemStack stack) {
        return isPlain() || isDual(stack) ? net.minecraft.world.item.UseAnim.NONE : net.minecraft.world.item.UseAnim.BLOCK;
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return isPlain() || isDual(stack) ? 0 : 72000;
    }

    @Override
    public boolean canPerformAction(ItemStack stack, net.minecraftforge.common.ToolAction toolAction) {
        return !isPlain() && !isDual(stack) && net.minecraftforge.common.ToolActions.DEFAULT_SHIELD_ACTIONS.contains(toolAction)
                || super.canPerformAction(stack, toolAction);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        if (dualCapable) {
            tooltip.add(Component.literal("Stance: " + (isDual(stack) ? "Dual Wield" : "Single")).withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.literal("Right-Click: Block / Off-hand | Shift+Right-Click: Toggle Dual").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(com.fiskmods.heroes.client.render.weapon.HeroWeaponClient.INSTANCE);
    }
}
