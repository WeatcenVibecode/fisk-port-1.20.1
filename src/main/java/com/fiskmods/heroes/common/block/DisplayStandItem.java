package com.fiskmods.heroes.common.block;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import java.util.function.Consumer;

/** A display stand of one of the original's materials; its colour or wood rides in {@code BlockStateTag}. */
public class DisplayStandItem extends BlockItem {
    public DisplayStandItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public String getDescriptionId(ItemStack stack) {
        return getBlock() instanceof DisplayStandBlock stand ? stand.nameKey(DisplayStandBlock.variant(stack, stand))
                : super.getDescriptionId(stack);
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(com.fiskmods.heroes.client.stand.StandRenderer.itemRenderer());
    }
}
