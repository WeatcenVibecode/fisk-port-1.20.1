package com.fiskmods.gameboii;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Gameboii Cartridge item (defaults to Batfish).
 */
public class GameboiiCartridgeItem extends Item {
    public static final String TAG_CARTRIDGE_ID = "CartridgeId";
    private final String defaultCartridgeId;

    public GameboiiCartridgeItem(String defaultCartridgeId, Properties properties) {
        super(properties);
        this.defaultCartridgeId = defaultCartridgeId;
    }

    public String getCartridgeId(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains(TAG_CARTRIDGE_ID)) {
            String id = tag.getString(TAG_CARTRIDGE_ID);
            if (!id.isBlank()) return id;
        }
        return defaultCartridgeId;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        String id = getCartridgeId(stack);
        tooltip.add(Component.translatable("gameboii.cartridge." + id).withStyle(s -> s.withColor(0x55FFFF)));
        tooltip.add(Component.literal("Hold in offhand while using Gameboii to insert")
                .withStyle(s -> s.withColor(0xAAAAAA)));
    }
}
