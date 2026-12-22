package com.fiskmods.heroes.common.bullet;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/** Original {@code ItemAmmoBag}: five slots of bullets that reloading draws from first. */
public class AmmoBagItem extends Item {
    public static final int SIZE = 5;

    public AmmoBagItem(Properties properties) {
        super(properties);
    }

    /** The bag's bullets; changes are written back to the stack. */
    public static SimpleContainer contents(ItemStack bag) {
        SimpleContainer container = new SimpleContainer(SIZE);
        if (bag.hasTag()) {
            var list = bag.getTag().getList("Bullets", 10);
            for (int i = 0; i < Math.min(SIZE, list.size()); i++) {
                container.setItem(i, ItemStack.of(list.getCompound(i)));
            }
        }
        container.addListener(changed -> {
            var list = new net.minecraft.nbt.ListTag();
            for (int i = 0; i < SIZE; i++) {
                list.add(changed.getItem(i).save(new net.minecraft.nbt.CompoundTag()));
            }
            bag.getOrCreateTag().put("Bullets", list);
        });
        return container;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack bag = player.getItemInHand(hand);
        if (player instanceof ServerPlayer server) {
            server.openMenu(new SimpleMenuProvider((id, inventory, opener) ->
                    new AmmoBagMenu(id, inventory, contents(bag), bag), Component.translatable("gui.ammo_bag")));
        }
        return InteractionResultHolder.sidedSuccess(bag, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        SimpleContainer container = contents(stack);
        for (int i = 0; i < SIZE; i++) {
            ItemStack bullet = container.getItem(i);
            if (!bullet.isEmpty()) {
                tooltip.add(Component.literal(bullet.getCount() + "x ").append(bullet.getHoverName()));
            }
        }
    }
}
