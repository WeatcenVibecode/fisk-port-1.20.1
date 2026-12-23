package com.fiskmods.heroes.common.item.weapons;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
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
 * Grappling Gun firing a high-tensile tether up to 48 blocks to pull the user toward blocks or targets.
 */
public class GrapplingGunItem extends Item {
    public static final double MAX_RANGE = 48.0;
    public GrapplingGunItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    /** Original {@code SHHelper.hasPermission}: a worn suit that says so. */
    public static boolean mayUse(Player player) {
        return com.fiskmods.heroes.common.hero.HeroHelper.getHero(player) != null
                && com.fiskmods.heroes.common.hero.HeroHelper.getHero(player).getHasPermission() != null
                && WeaponRaycastHelper.hasHeroPermission(player, "USE_GRAPPLING_GUN");
    }

    /** Original {@code ItemGrapplingGun}: only for a suit that may use it, and not mid glide. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean gliding = com.fiskmods.heroes.common.data.HeroDataProvider.get(player)
                .map(data -> data.getBoolean("fiskheroes:gliding")).orElse(false);
        if (gliding || !mayUse(player)) {
            return InteractionResultHolder.pass(stack);
        }
        if (!level.isClientSide()) {
            com.fiskmods.heroes.common.projectile.GrapplingHookEntity.fire(player);
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.FISHING_BOBBER_THROW, SoundSource.PLAYERS, 0.9f, 1.4f);
        }
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.gun.range", (int) MAX_RANGE).withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.literal("Right-Click: Fire the hook").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(com.fiskmods.heroes.client.render.weapon.HeroWeaponClient.INSTANCE);
    }
}
