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
 * Grappling Gun firing a high-tensile tether up to 48 blocks to pull the user toward blocks or targets.
 */
public class GrapplingGunItem extends Item {
    public static final double MAX_RANGE = 48.0;
    public static final String TAG_HOOKED = "Hooked";
    public static final String TAG_HOOK_X = "HookX";
    public static final String TAG_HOOK_Y = "HookY";
    public static final String TAG_HOOK_Z = "HookZ";

    public GrapplingGunItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static boolean isHooked(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.getBoolean(TAG_HOOKED);
    }

    public static void clearHook(ItemStack stack) {
        CompoundTag tag = stack.getOrCreateTag();
        tag.putBoolean(TAG_HOOKED, false);
    }

    public static void setHookPos(ItemStack stack, Vec3 pos) {
        CompoundTag tag = stack.getOrCreateTag();
        tag.putBoolean(TAG_HOOKED, true);
        tag.putDouble(TAG_HOOK_X, pos.x);
        tag.putDouble(TAG_HOOK_Y, pos.y);
        tag.putDouble(TAG_HOOK_Z, pos.z);
    }

    @Nullable
    public static Vec3 getHookPos(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.getBoolean(TAG_HOOKED)) {
            return null;
        }
        return new Vec3(tag.getDouble(TAG_HOOK_X), tag.getDouble(TAG_HOOK_Y), tag.getDouble(TAG_HOOK_Z));
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 200;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (isHooked(stack)) {
            clearHook(stack);
            return InteractionResultHolder.consume(stack);
        }

        WeaponRaycastHelper.RaycastTarget hit = WeaponRaycastHelper.raycast(level, player, MAX_RANGE);
        if (hit.blockHit() == null && hit.entityHit() == null) {
            return InteractionResultHolder.fail(stack);
        }

        setHookPos(stack, hit.endPos());
        if (!level.isClientSide()) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.FISHING_BOBBER_THROW, SoundSource.PLAYERS, 0.9f, 1.4f);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remainingUseDuration) {
        if (!(entity instanceof Player player)) return;
        Vec3 anchor = getHookPos(stack);
        if (anchor == null) return;

        Vec3 delta = anchor.subtract(player.getEyePosition());
        double dist = delta.length();
        if (dist < 1.6) {
            clearHook(stack);
            player.stopUsingItem();
            return;
        }

        Vec3 pull = delta.normalize().scale(1.15);
        player.setDeltaMovement(pull.x, Math.max(pull.y, 0.12), pull.z);
        player.fallDistance = 0.0f;
        player.hurtMarked = true;

        if (level instanceof ServerLevel sl && remainingUseDuration % 2 == 0) {
            Vec3 mid = player.getEyePosition().lerp(anchor, 0.5);
            sl.sendParticles(ParticleTypes.CRIT, mid.x, mid.y, mid.z, 2, 0.05, 0.05, 0.05, 0.0);
        }
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeCharged) {
        clearHook(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.gun.range", (int) MAX_RANGE).withStyle(ChatFormatting.AQUA));
        if (isHooked(stack)) {
            tooltip.add(Component.literal("Status: Tethered").withStyle(ChatFormatting.GREEN));
        }
        tooltip.add(Component.literal("Hold Right-Click: Grapple & Reel In").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(com.fiskmods.heroes.client.render.weapon.HeroWeaponClient.INSTANCE);
    }
}
