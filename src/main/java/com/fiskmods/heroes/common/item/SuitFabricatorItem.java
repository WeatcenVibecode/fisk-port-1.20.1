package com.fiskmods.heroes.common.item;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import java.util.function.Consumer;

/** The fabricator in the hand is drawn as its model. */
public class SuitFabricatorItem extends BlockItem {
    public SuitFabricatorItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(com.fiskmods.heroes.client.render.tile.SuitFabricatorRenderer.itemRenderer());
    }
}
