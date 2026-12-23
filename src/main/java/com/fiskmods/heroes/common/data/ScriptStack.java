package com.fiskmods.heroes.common.data;

import com.fiskmods.heroes.common.item.SuperheroArmorItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** Original {@code JSItem}: an item as scripts see it. */
public class ScriptStack {
    private final ItemStack stack;
    private final String suit;

    public ScriptStack(ItemStack stack) {
        this(stack, null);
    }

    /** {@code suit} stands in where there is no real stack (suit previews). */
    public ScriptStack(ItemStack stack, String suit) {
        this.stack = stack;
        this.suit = suit;
    }

    protected ItemStack stack() {
        return stack;
    }

    public String name() {
        return stack().isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(stack().getItem()).toString();
    }

    public String displayName() { return stack().isEmpty() ? "" : stack().getHoverName().getString(); }
    public boolean isEmpty() { return stack().isEmpty(); }
    public int stackSize() { return stack().getCount(); }
    public int maxStackSize() { return stack().getMaxStackSize(); }
    public int damage() { return stack().getDamageValue(); }
    public int maxDamage() { return stack().getMaxDamage(); }
    public boolean isEnchanted() { return stack().isEnchanted(); }
    public boolean isRenamed() { return stack().hasCustomHoverName(); }
    public boolean hasEnchantment(Object id) { return getEnchantmentLevel(id) > 0; }

    /** A numerical id as in 1.7.10, or a registry name. */
    public int getEnchantmentLevel(Object id) {
        Enchantment enchantment = null;
        if (id instanceof Number number) {
            enchantment = BuiltInRegistries.ENCHANTMENT.byId(number.intValue());
        } else if (id != null) {
            ResourceLocation key = ResourceLocation.tryParse(id.toString());
            enchantment = key == null ? null : BuiltInRegistries.ENCHANTMENT.get(key);
        }
        return enchantment == null || stack().isEmpty() ? 0
                : EnchantmentHelper.getItemEnchantmentLevel(enchantment, stack());
    }

    /** As the original names suits: {@code domain:hero}, or {@code domain:hero/variant}. */
    public String suitType() {
        var hero = SuperheroArmorItem.getHero(stack());
        if (hero != null) {
            return hero.suitName();
        }
        return suit == null ? "" : suit;
    }

    public boolean isLaserGun() {
        return stack().getItem() instanceof com.fiskmods.heroes.common.item.weapons.AbstractEnergyGunItem;
    }

    public ScriptNbt nbt() {
        ItemStack stack = stack();
        return new ScriptNbt(stack.getTag()) {
            @Override
            CompoundTag writable() {
                return stack.isEmpty() ? new CompoundTag() : stack.getOrCreateTag();
            }
        };
    }
}
