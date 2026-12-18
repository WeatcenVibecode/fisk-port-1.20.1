package com.fiskmods.gameboii;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Handheld Gameboii console item that launches {@link GameboiiScreen} on the client.
 */
public class GameboiiItem extends Item {
    public static final String TAG_CARTRIDGE = "Cartridge";
    public static final String TAG_HIGH_SCORE = "HighScore";

    public GameboiiItem(Properties properties) {
        super(properties);
    }

    public static String getCartridgeId(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains(TAG_CARTRIDGE)) {
            return tag.getString(TAG_CARTRIDGE);
        }
        return "batfish";
    }

    public static void setCartridgeId(ItemStack stack, String cartridgeId) {
        stack.getOrCreateTag().putString(TAG_CARTRIDGE, cartridgeId);
    }

    public static int getHighScore(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null ? Math.max(0, tag.getInt(TAG_HIGH_SCORE)) : 0;
    }

    public static void setHighScore(ItemStack stack, int highScore) {
        CompoundTag tag = stack.getOrCreateTag();
        if (highScore > tag.getInt(TAG_HIGH_SCORE)) {
            tag.putInt(TAG_HIGH_SCORE, highScore);
        }
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        ItemStack offhand = player.getOffhandItem();
        if (hand == InteractionHand.MAIN_HAND && offhand.getItem() instanceof GameboiiCartridgeItem cartItem) {
            setCartridgeId(stack, cartItem.getCartridgeId(offhand));
        }

        String cartridgeId = getCartridgeId(stack);
        if (cartridgeId.isBlank()) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("message.gameboii.noCartridge"), true);
            }
            return InteractionResultHolder.fail(stack);
        }

        if (level.isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> GameboiiClientHelper.openConsole(stack, cartridgeId));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.gameboii.desc1").withStyle(s -> s.withColor(0x888888)));
        tooltip.add(Component.translatable("item.gameboii.desc2").withStyle(s -> s.withColor(0x888888)));
        String cart = getCartridgeId(stack);
        if (!cart.isBlank()) {
            tooltip.add(Component.literal("Cartridge: ").append(Component.translatable("gameboii.cartridge." + cart))
                    .withStyle(s -> s.withColor(0x55FF55)));
        }
        int hi = getHighScore(stack);
        if (hi > 0) {
            tooltip.add(Component.literal("High Score: " + hi).withStyle(s -> s.withColor(0xFFD700)));
        }
    }
}
