package com.fiskmods.heroes.common.item;

import com.fiskmods.heroes.FiskHeroesMod;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.crafting.Ingredient;

public class FiskArmorMaterial implements ArmorMaterial {
    public static final FiskArmorMaterial INSTANCE = new FiskArmorMaterial();

    private static final int[] DEFENSE = new int[]{3, 6, 8, 3};

    @Override
    public int getDurabilityForType(ArmorItem.Type type) {
        return 0; // Unbreakable superhero suits by default in core
    }

    @Override
    public int getDefenseForType(ArmorItem.Type type) {
        return switch (type) {
            case BOOTS -> DEFENSE[0];
            case LEGGINGS -> DEFENSE[1];
            case CHESTPLATE -> DEFENSE[2];
            case HELMET -> DEFENSE[3];
        };
    }

    @Override
    public int getEnchantmentValue() {
        return 10;
    }

    @Override
    public SoundEvent getEquipSound() {
        return SoundEvents.ARMOR_EQUIP_IRON;
    }

    @Override
    public Ingredient getRepairIngredient() {
        return Ingredient.EMPTY;
    }

    @Override
    public String getName() {
        return FiskHeroesMod.MOD_ID + ":superhero";
    }

    @Override
    public float getToughness() {
        return 2.0f;
    }

    @Override
    public float getKnockbackResistance() {
        return 0.1f;
    }
}
