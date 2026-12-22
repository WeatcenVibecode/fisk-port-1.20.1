package com.fiskmods.heroes.common.item.weapons;

import com.fiskmods.heroes.common.hero.HeroAttribute;
import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ToolAction;
import net.minecraftforge.common.ToolActions;

import javax.annotation.Nullable;
import java.util.List;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import java.util.function.Consumer;

/**
 * Captain America's Vibranium Shield supporting blocking, stealth variant toggle, and boomerang throw strike.
 */
public class CapsShieldItem extends Item {
    public static final String TAG_STEALTH = "Stealth";
    public static final String TAG_ELECTROMAGNETIC = "Electromagnetic";
    private static final double THROW_RANGE = 22.0;

    private final Multimap<Attribute, AttributeModifier> defaultModifiers;

    public CapsShieldItem(Properties properties) {
        super(properties.stacksTo(1));
        ImmutableMultimap.Builder<Attribute, AttributeModifier> builder = ImmutableMultimap.builder();
        builder.put(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_UUID, "Shield damage", 6.5, AttributeModifier.Operation.ADDITION));
        builder.put(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_UUID, "Shield speed", -2.2, AttributeModifier.Operation.ADDITION));
        this.defaultModifiers = builder.build();
    }

    public static boolean isStealth(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.getBoolean(TAG_STEALTH);
    }

    public static void setStealth(ItemStack stack, boolean stealth) {
        stack.getOrCreateTag().putBoolean(TAG_STEALTH, stealth);
    }

    public static boolean isElectromagnetic(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.getBoolean(TAG_ELECTROMAGNETIC);
    }

    public static void setElectromagnetic(ItemStack stack, boolean em) {
        stack.getOrCreateTag().putBoolean(TAG_ELECTROMAGNETIC, em);
    }

    @Override
    public Component getName(ItemStack stack) {
        if (isStealth(stack)) {
            return Component.translatable(getDescriptionId(stack))
                    .append(" (")
                    .append(Component.translatable("item.captain_americas_shield.stealth"))
                    .append(")");
        }
        return super.getName(stack);
    }

    @Override
    public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
        return slot == EquipmentSlot.MAINHAND ? defaultModifiers : super.getDefaultAttributeModifiers(slot);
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
        return ToolActions.DEFAULT_SHIELD_ACTIONS.contains(toolAction);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide()) {
                boolean next = !isStealth(stack);
                setStealth(stack, next);
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.35f, next ? 1.4f : 1.0f);
            }
            return InteractionResultHolder.consume(stack);
        }

        if (player.isSprinting() && !player.getCooldowns().isOnCooldown(this)) {
            performShieldThrow(level, player, stack);
            return InteractionResultHolder.consume(stack);
        }

        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    public boolean performShieldThrow(Level level, Player player, ItemStack stack) {
        if (player.getCooldowns().isOnCooldown(this)) {
            return false;
        }
        player.getCooldowns().addCooldown(this, 24);
        if (!level.isClientSide()) {
            float damage = 8.0f + WeaponRaycastHelper.getHeroAttributeBonus(player, HeroAttribute.WEAPON_DAMAGE);
            List<LivingEntity> targets = WeaponRaycastHelper.raycastPiercingEntities(level, player, THROW_RANGE, 0.65);
            int maxRicochets = 3;
            Vec3 knock = player.getLookAngle().scale(0.6);

            for (int i = 0; i < Math.min(maxRicochets, targets.size()); i++) {
                LivingEntity target = targets.get(i);
                target.hurt(player.damageSources().playerAttack(player), damage);
                target.push(knock.x, 0.2, knock.z);
                if (level instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ(), 8, 0.2, 0.2, 0.2, 0.1);
                }
                damage *= 0.85f;
            }
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 0.9f, 1.2f);
        }
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        if (isStealth(stack)) {
            tooltip.add(Component.translatable("item.captain_americas_shield.stealth").withStyle(ChatFormatting.DARK_AQUA));
        }
        if (isElectromagnetic(stack)) {
            tooltip.add(Component.translatable("tooltip.shield.electromagnetic").withStyle(ChatFormatting.BLUE));
        }
        tooltip.add(Component.literal("Right-Click: Block | Sprint + Right-Click: Throw").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("Shift + Right-Click: Toggle Stealth Paint").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(com.fiskmods.heroes.client.render.weapon.HeroWeaponClient.INSTANCE);
    }
}
