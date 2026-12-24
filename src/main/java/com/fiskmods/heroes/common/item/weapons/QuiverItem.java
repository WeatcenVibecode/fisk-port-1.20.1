package com.fiskmods.heroes.common.item.weapons;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * Arrow Quiver storing up to 5 stacks of arrows with slot cycling and automatic reload support.
 */
public class QuiverItem extends Item {
    public static final int MAX_SLOTS = 5;
    public static final String TAG_ITEMS = "QuiverItems";
    public static final String TAG_SELECTED = "SelectedSlot";
    public static final String TAG_AUTO = "Auto";

    public QuiverItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static boolean isAuto(ItemStack quiver) {
        CompoundTag tag = quiver.getTag();
        return tag != null && tag.getBoolean(TAG_AUTO);
    }

    public static void setAuto(ItemStack quiver, boolean auto) {
        quiver.getOrCreateTag().putBoolean(TAG_AUTO, auto);
    }

    public static int getSelectedSlot(ItemStack quiver) {
        CompoundTag tag = quiver.getTag();
        if (tag == null) return 0;
        return Math.floorMod(tag.getInt(TAG_SELECTED), MAX_SLOTS);
    }

    public static void setSelectedSlot(ItemStack quiver, int slot) {
        quiver.getOrCreateTag().putInt(TAG_SELECTED, Math.floorMod(slot, MAX_SLOTS));
    }

    public static List<ItemStack> getSlots(ItemStack quiver) {
        List<ItemStack> slots = new ArrayList<>(MAX_SLOTS);
        for (int i = 0; i < MAX_SLOTS; i++) {
            slots.add(ItemStack.EMPTY);
        }
        CompoundTag tag = quiver.getTag();
        if (tag != null && tag.contains(TAG_ITEMS, Tag.TAG_LIST)) {
            ListTag list = tag.getList(TAG_ITEMS, Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag entry = list.getCompound(i);
                int idx = entry.getByte("Slot") & 0xFF;
                if (idx < MAX_SLOTS) {
                    slots.set(idx, ItemStack.of(entry));
                }
            }
        }
        return slots;
    }

    public static void saveSlots(ItemStack quiver, List<ItemStack> slots) {
        ListTag list = new ListTag();
        for (int i = 0; i < Math.min(MAX_SLOTS, slots.size()); i++) {
            ItemStack s = slots.get(i);
            if (!s.isEmpty()) {
                CompoundTag entry = new CompoundTag();
                entry.putByte("Slot", (byte) i);
                s.save(entry);
                list.add(entry);
            }
        }
        quiver.getOrCreateTag().put(TAG_ITEMS, list);
    }

    public static ItemStack getSelectedArrow(ItemStack quiver) {
        List<ItemStack> slots = getSlots(quiver);
        int selected = getSelectedSlot(quiver);
        ItemStack stack = slots.get(selected);
        if (!stack.isEmpty()) {
            return stack;
        }
        for (ItemStack candidate : slots) {
            if (!candidate.isEmpty()) {
                return candidate;
            }
        }
        return ItemStack.EMPTY;
    }

    public static int getTotalArrowCount(ItemStack quiver) {
        int sum = 0;
        for (ItemStack s : getSlots(quiver)) {
            if (!s.isEmpty()) sum += s.getCount();
        }
        return sum;
    }

    public static ItemStack addArrowStack(ItemStack quiver, ItemStack toInsert) {
        if (toInsert.isEmpty() || !(toInsert.getItem() instanceof ArrowItem)) {
            return toInsert;
        }
        List<ItemStack> slots = getSlots(quiver);
        ItemStack remaining = toInsert.copy();

        for (int i = 0; i < MAX_SLOTS && !remaining.isEmpty(); i++) {
            ItemStack existing = slots.get(i);
            if (!existing.isEmpty() && ItemStack.isSameItemSameTags(existing, remaining)) {
                int space = existing.getMaxStackSize() - existing.getCount();
                if (space > 0) {
                    int move = Math.min(space, remaining.getCount());
                    existing.grow(move);
                    remaining.shrink(move);
                }
            }
        }
        for (int i = 0; i < MAX_SLOTS && !remaining.isEmpty(); i++) {
            if (slots.get(i).isEmpty()) {
                slots.set(i, remaining.split(remaining.getMaxStackSize()));
            }
        }
        saveSlots(quiver, slots);
        return remaining;
    }

    public static ItemStack consumeOneArrow(ItemStack quiver, boolean creative) {
        List<ItemStack> slots = getSlots(quiver);
        int selected = getSelectedSlot(quiver);
        int targetIdx = !slots.get(selected).isEmpty() ? selected : -1;
        if (targetIdx < 0) {
            for (int i = 0; i < MAX_SLOTS; i++) {
                if (!slots.get(i).isEmpty()) {
                    targetIdx = i;
                    break;
                }
            }
        }
        if (targetIdx < 0) return ItemStack.EMPTY;

        ItemStack stack = slots.get(targetIdx);
        ItemStack single = stack.copyWithCount(1);
        if (!creative) {
            stack.shrink(1);
            if (stack.isEmpty()) {
                slots.set(targetIdx, ItemStack.EMPTY);
            }
            saveSlots(quiver, slots);
        }
        return single;
    }

    public static void cycleSlot(ItemStack quiver, int delta) {
        List<ItemStack> slots = getSlots(quiver);
        int start = getSelectedSlot(quiver);
        for (int step = 1; step <= MAX_SLOTS; step++) {
            int candidate = Math.floorMod(start + step * (delta >= 0 ? 1 : -1), MAX_SLOTS);
            if (!slots.get(candidate).isEmpty()) {
                setSelectedSlot(quiver, candidate);
                return;
            }
        }
        setSelectedSlot(quiver, start + delta);
    }

    @Nullable
    public static ItemStack findQuiverWithArrows(Player player) {
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.getItem() instanceof QuiverItem && !getSelectedArrow(s).isEmpty()) {
                return s;
            }
        }
        return null;
    }

    /** The automatic quiver (original damage 1) tops itself up from the inventory while not in the hand. */
    @Override
    public void inventoryTick(ItemStack quiver, Level level, net.minecraft.world.entity.Entity entity, int slot,
                              boolean held) {
        if (level.isClientSide() || held || !isAuto(quiver) || !(entity instanceof Player player)
                || player.tickCount % 8 != 0) {
            return;
        }
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.items.size(); i++) {
            ItemStack stack = inventory.items.get(i);
            if (stack.getItem() instanceof ArrowItem) {
                ItemStack one = stack.copyWithCount(1);
                if (addArrowStack(quiver, one).isEmpty()) {
                    stack.shrink(1);
                    break;
                }
            }
        }
    }

    @Override
    public Component getName(ItemStack stack) {
        if (isAuto(stack)) {
            return Component.translatable("item.quiver.auto.name");
        }
        return super.getName(stack);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack quiver = player.getItemInHand(hand);
        if (!level.isClientSide()) {
            if (player.isShiftKeyDown()) {
                int absorbed = 0;
                Inventory inv = player.getInventory();
                for (int i = 0; i < inv.getContainerSize(); i++) {
                    ItemStack invStack = inv.getItem(i);
                    if (!invStack.isEmpty() && invStack.getItem() instanceof ArrowItem) {
                        int before = invStack.getCount();
                        ItemStack rem = addArrowStack(quiver, invStack);
                        absorbed += (before - rem.getCount());
                        inv.setItem(i, rem);
                    }
                }
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.ARMOR_EQUIP_LEATHER, SoundSource.PLAYERS, 0.7f, 1.15f);
            } else {
                cycleSlot(quiver, 1);
                ItemStack selected = getSelectedArrow(quiver);
                Component msg = selected.isEmpty()
                        ? Component.literal("Quiver: Empty")
                        : Component.literal("Quiver: ").append(selected.getHoverName()).append(" x" + selected.getCount());
                player.displayClientMessage(msg, true);
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.UI_BUTTON_CLICK.get(), SoundSource.PLAYERS, 0.5f, 1.3f);
            }
        }
        return InteractionResultHolder.sidedSuccess(quiver, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        int total = getTotalArrowCount(stack);
        tooltip.add(Component.literal("Arrows: " + total + (isAuto(stack) ? " (Auto)" : "")).withStyle(ChatFormatting.GOLD));
        List<ItemStack> slots = getSlots(stack);
        int sel = getSelectedSlot(stack);
        for (int i = 0; i < slots.size(); i++) {
            ItemStack s = slots.get(i);
            if (!s.isEmpty()) {
                tooltip.add(Component.literal((i == sel ? "> " : "  ") + s.getCount() + "x ")
                        .append(s.getHoverName())
                        .withStyle(i == sel ? ChatFormatting.GREEN : ChatFormatting.GRAY));
            }
        }
        tooltip.add(Component.literal("Right-Click: Cycle | Shift+Right-Click: Refill/Auto").withStyle(ChatFormatting.DARK_GRAY));
    }
}
