package com.fiskmods.heroes.common.suitdata;

import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/** Original {@code ItemSuitDrive}: suit data downloaded from a Suit Database, read by a Suit Fabricator. */
public class SuitDriveItem extends Item {
    /** The original's dye order; black is the one crafted from parts. */
    public static final String[] COLORS = {"black", "red", "green", "brown", "blue", "purple", "cyan", "silver",
            "gray", "pink", "lime", "yellow", "light_blue", "magenta", "orange", "white"};
    private static final String TAG = "Suits";

    public SuitDriveItem(Properties properties) {
        super(properties);
    }

    public static List<ResourceLocation> get(ItemStack stack) {
        List<ResourceLocation> suits = new ArrayList<>();
        if (stack.getItem() instanceof SuitDriveItem && stack.hasTag()) {
            ListTag list = stack.getTag().getList(TAG, 8);
            for (int i = 0; i < list.size(); i++) {
                ResourceLocation id = ResourceLocation.tryParse(list.getString(i));
                if (id != null) {
                    suits.add(id);
                }
            }
        }
        return suits;
    }

    /** Which of the stored suits the fabricator prints (original {@code ItemSuitDrive.getIndex}). */
    public static int getIndex(ItemStack stack) {
        return stack.hasTag() ? Math.abs(stack.getTag().getInt("Index")) : 0;
    }

    public static void setIndex(ItemStack stack, int index) {
        stack.getOrCreateTag().putInt("Index", index);
    }

    public static void set(ItemStack stack, List<ResourceLocation> suits) {
        ListTag list = new ListTag();
        suits.forEach(id -> list.add(StringTag.valueOf(id.toString())));
        stack.getOrCreateTag().put(TAG, list);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        List<ResourceLocation> suits = get(stack);
        if (suits.isEmpty()) {
            tooltip.add(Component.translatable("tooltip.suitDrive.help")
                    .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            return;
        }
        tooltip.add(Component.translatable("tooltip.suitDrive.stored"));
        for (ResourceLocation id : suits) {
            Hero hero = HeroRegistry.get(id);
            if (hero != null) {
                tooltip.add(Component.literal("  ").append(Component.translatable(hero.getName()))
                        .withStyle(ChatFormatting.GRAY));
            }
        }
    }
}
