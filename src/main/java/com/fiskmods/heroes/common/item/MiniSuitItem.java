package com.fiskmods.heroes.common.item;

import com.fiskmods.heroes.common.block.BlocksItemsModule;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Consumer;

/** Original {@code ItemMiniSuit}: a whole suit shrunk into one item, worn again by using it. */
public class MiniSuitItem extends Item {
    private static final String TAG_SUIT = "StoredSuit", TAG_HERO = "HeroId";
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
            EquipmentSlot.FEET};

    public MiniSuitItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    /** A creative one: the suit is named, not stored. */
    public static ItemStack of(Hero hero) {
        ItemStack stack = new ItemStack(BlocksItemsModule.MINI_SUIT.get());
        stack.getOrCreateTag().putString(TAG_HERO, hero.getId().toString());
        return stack;
    }

    @Nullable
    private static Hero hero(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        ResourceLocation id = tag == null ? null : ResourceLocation.tryParse(tag.getString(TAG_HERO));
        return id == null ? null : HeroRegistry.get(id);
    }

    public static ItemStack piece(ItemStack stack, EquipmentSlot slot) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains(TAG_SUIT)) {
            CompoundTag stored = tag.getCompound(TAG_SUIT);
            return stored.contains(slot.getName()) ? ItemStack.of(stored.getCompound(slot.getName())) : ItemStack.EMPTY;
        }
        Hero hero = hero(stack);
        return hero != null && hero.getRequiredSlots().contains(slot) ? SuperheroArmorItem.createSuitPiece(hero, slot)
                : ItemStack.EMPTY;
    }

    /** The miniaturize key: what is worn goes into an item in the empty hand. */
    public static void shrink(Player player) {
        if (!player.getMainHandItem().isEmpty()) {
            return;
        }
        CompoundTag stored = new CompoundTag();
        for (EquipmentSlot slot : ARMOR) {
            ItemStack worn = player.getItemBySlot(slot);
            if (!worn.isEmpty()) {
                stored.put(slot.getName(), worn.save(new CompoundTag()));
                player.setItemSlot(slot, ItemStack.EMPTY);
            }
        }
        ItemStack mini = new ItemStack(BlocksItemsModule.MINI_SUIT.get());
        mini.getOrCreateTag().put(TAG_SUIT, stored);
        player.setItemInHand(InteractionHand.MAIN_HAND, mini);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack mini = player.getItemInHand(hand);
        if (!level.isClientSide()) {
            ItemStack[] pieces = new ItemStack[ARMOR.length];
            for (int i = 0; i < ARMOR.length; i++) {
                pieces[i] = piece(mini, ARMOR[i]);
            }
            player.setItemInHand(hand, ItemStack.EMPTY);
            for (int i = 0; i < ARMOR.length; i++) {
                if (pieces[i].isEmpty()) {
                    continue;
                }
                ItemStack worn = player.getItemBySlot(ARMOR[i]).copy();
                player.setItemSlot(ARMOR[i], pieces[i]);
                if (!worn.isEmpty() && !player.getInventory().add(worn)) {
                    player.drop(worn, false);
                }
            }
            return InteractionResultHolder.success(player.getItemInHand(hand));
        }
        return InteractionResultHolder.success(mini);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        Hero hero = SuperheroArmorItem.getHero(piece(stack, EquipmentSlot.CHEST));
        if (hero != null) {
            tooltip.add(Component.translatable(hero.getName()).withStyle(ChatFormatting.GOLD));
        }
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(com.fiskmods.heroes.client.render.MiniSuitRenderer.extension());
    }
}
