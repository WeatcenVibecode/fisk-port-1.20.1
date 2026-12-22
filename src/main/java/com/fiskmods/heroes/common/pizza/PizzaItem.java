package com.fiskmods.heroes.common.pizza;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Consumer;

/** Original {@code ItemPizza}, loose or boxed. */
public class PizzaItem extends BlockItem {
    public PizzaItem(Block block, Properties properties) {
        super(block, properties);
    }

    /** Slices gone; 8 is an empty box. */
    public static int bites(ItemStack stack) {
        return stack.hasTag() ? Math.min(Math.max(stack.getTag().getInt("Bites"), 0), 8) : 0;
    }

    @Override
    public String getDescriptionId(ItemStack stack) {
        return getBlock() instanceof PizzaBoxBlock && bites(stack) > 7 ? getDescriptionId() + ".empty" : getDescriptionId();
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        Pizza.read(Pizza.toppings(stack)).describe(tooltip);
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(com.fiskmods.heroes.client.pizza.PizzaClient.itemRenderer());
    }
}
