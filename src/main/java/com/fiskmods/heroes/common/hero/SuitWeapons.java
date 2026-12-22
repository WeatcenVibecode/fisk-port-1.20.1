package com.fiskmods.heroes.common.hero;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.List;

/**
 * The weapons stored in a suit (original {@code ItemHeroArmor.getWeapons/setWeapons}, {@code KeyPressEquipWeapon}
 * and {@code MessageEquipment}). They live in the {@code Equipment} tag of the suit's core piece; a suit without
 * the tag holds the weapons it comes with.
 */
public final class SuitWeapons {
    private static final String TAG = "Equipment";

    private SuitWeapons() {}

    /** The chestplate, or the first piece of a set without one. */
    public static ItemStack core(LivingEntity entity, Hero hero) {
        List<EquipmentSlot> slots = hero.getRequiredSlots();
        if (slots.isEmpty()) {
            return ItemStack.EMPTY;
        }
        return entity.getItemBySlot(slots.contains(EquipmentSlot.CHEST) ? EquipmentSlot.CHEST : slots.get(0));
    }

    /** One place per weapon of the hero, empty where the weapon is out. */
    public static ItemStack[] get(ItemStack core, Hero hero) {
        List<PrimaryWeapon> weapons = hero.getWeapons();
        ItemStack[] stored = new ItemStack[weapons.size()];
        CompoundTag tag = core.getTag();
        if (tag != null && tag.contains(TAG, Tag.TAG_LIST)) {
            java.util.Arrays.fill(stored, ItemStack.EMPTY);
            ListTag list = tag.getList(TAG, Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag entry = list.getCompound(i);
                int index = entry.getByte("Index") & 255;
                if (index < stored.length) {
                    stored[index] = ItemStack.of(entry.getCompound("Item"));
                }
            }
            return stored;
        }
        for (int i = 0; i < stored.length; i++) {
            stored[i] = weapons.get(i).included() ? weapons.get(i).create() : ItemStack.EMPTY;
        }
        return stored;
    }

    public static void set(ItemStack core, ItemStack[] stored) {
        ListTag list = new ListTag();
        for (int i = 0; i < stored.length; i++) {
            if (!stored[i].isEmpty()) {
                CompoundTag entry = new CompoundTag();
                entry.putByte("Index", (byte) i);
                entry.put("Item", stored[i].save(new CompoundTag()));
                list.add(entry);
            }
        }
        core.getOrCreateTag().put(TAG, list);
    }

    /** Which place a weapon belongs to, or -1. */
    public static int indexOf(Hero hero, ItemStack stack) {
        List<PrimaryWeapon> weapons = hero.getWeapons();
        for (int i = 0; i < weapons.size(); i++) {
            if (weapons.get(i).isValid(stack)) {
                return i;
            }
        }
        return -1;
    }

    /** Original {@code SHHelper.canEquipWeapon}: whether the weapon key has anything to do. */
    public static boolean canEquip(LivingEntity entity, Hero hero) {
        ItemStack core = core(entity, hero);
        if (core.isEmpty() || hero.getWeapons().isEmpty()) {
            return false;
        }
        ItemStack held = entity.getMainHandItem();
        if (hero.getWeapons().size() == 1) {
            return !get(core, hero)[0].isEmpty() ? held.isEmpty() : hero.getWeapons().get(0).isValid(held);
        }
        return held.isEmpty() || indexOf(hero, held) >= 0;
    }

    /**
     * Takes the weapon of one place into the empty hand, puts the held one into it, or swaps them.
     *
     * @return whether anything moved
     */
    public static boolean swap(Player player, Hero hero, int index) {
        ItemStack core = core(player, hero);
        if (core.isEmpty() || index < 0 || index >= hero.getWeapons().size()) {
            return false;
        }
        ItemStack[] stored = get(core, hero);
        ItemStack weapon = stored[index];
        ItemStack held = player.getMainHandItem();
        int slot = player.getInventory().selected;
        if (!weapon.isEmpty() && held.isEmpty()) {
            stored[index] = ItemStack.EMPTY;
            set(core, stored);
            player.getInventory().setItem(slot, weapon.copy());
            return true;
        }
        if (weapon.isEmpty() && hero.getWeapons().get(index).isValid(held)) {
            stored[index] = held.copy();
            set(core, stored);
            player.getInventory().setItem(slot, ItemStack.EMPTY);
            return true;
        }
        if (!weapon.isEmpty() && !held.isEmpty()) {
            // The held weapon goes to its own place and the chosen one comes out
            int own = indexOf(hero, held);
            if (own >= 0 && (stored[own].isEmpty() || own == index)) {
                stored[own] = held.copy();
                if (own != index) {
                    stored[index] = ItemStack.EMPTY;
                }
                set(core, stored);
                player.getInventory().setItem(slot, weapon);
                return true;
            }
        }
        return false;
    }

    @Nullable
    public static ItemStack[] equipped(LivingEntity entity, @Nullable Hero hero) {
        if (hero == null || hero.getWeapons().isEmpty()) {
            return null;
        }
        ItemStack core = core(entity, hero);
        return core.isEmpty() ? null : get(core, hero);
    }
}
