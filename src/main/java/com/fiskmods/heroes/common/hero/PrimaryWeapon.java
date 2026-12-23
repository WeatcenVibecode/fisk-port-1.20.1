package com.fiskmods.heroes.common.hero;

import com.fiskmods.heroes.FiskHeroesMod;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.function.Predicate;

/**
 * One weapon a suit can hold: an entry of the original {@code WeaponList}.
 *
 * @param spec      {@code domain:name} with an optional item tag, as hero scripts write it
 * @param included  whether a suit comes with the weapon already stored in it
 * @param predicate the script's extra test for a weapon that may go into this place
 */
public record PrimaryWeapon(String spec, boolean included, Predicate<ItemStack> predicate) {
    public ItemStack create() {
        int brace = spec.indexOf('{');
        String name = brace < 0 ? spec : spec.substring(0, brace);
        // The original's one FiskTag weapon item
        ResourceLocation id = ResourceLocation.tryParse("fisktag:weapon".equals(name) ? "fiskheroes:fisktag_weapon" : name);
        if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) {
            FiskHeroesMod.LOGGER.warn("[FiskHeroes] Unknown hero weapon '{}'", spec);
            return ItemStack.EMPTY;
        }
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(id));
        if (brace >= 0) {
            try {
                String nbt = spec.substring(brace);
                // Packs write the weapon's name bare: {WeaponType:domain:name}
                nbt = nbt.replaceAll("(WeaponType:)([a-z0-9_.-]+:[a-z0-9_/.-]+)", "$1\"$2\"");
                stack.setTag(TagParser.parseTag(nbt));
            } catch (CommandSyntaxException e) {
                FiskHeroesMod.LOGGER.warn("[FiskHeroes] Bad item tag in hero weapon '{}': {}", spec, e.getMessage());
            }
        }
        return stack;
    }

    /** Original {@code WeaponList.Entry.isValid}: the same item, passing the script's test. */
    public boolean isValid(ItemStack other) {
        ItemStack own = create();
        if (other.isEmpty() || !other.is(own.getItem())) {
            return false;
        }
        String type = own.hasTag() ? own.getTag().getString("WeaponType") : "";
        return (type.isEmpty() || other.hasTag() && type.equals(other.getTag().getString("WeaponType"))) && predicate.test(other);
    }
}
