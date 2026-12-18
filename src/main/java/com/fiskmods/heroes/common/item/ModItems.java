package com.fiskmods.heroes.common.item;

import com.fiskmods.heroes.FiskHeroesMod;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, FiskHeroesMod.MOD_ID);

    public static final RegistryObject<Item> SUPERHERO_HELMET = ITEMS.register("superhero_helmet",
            () -> new SuperheroArmorItem(ArmorItem.Type.HELMET, new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> SUPERHERO_CHESTPLATE = ITEMS.register("superhero_chestplate",
            () -> new SuperheroArmorItem(ArmorItem.Type.CHESTPLATE, new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> SUPERHERO_LEGGINGS = ITEMS.register("superhero_leggings",
            () -> new SuperheroArmorItem(ArmorItem.Type.LEGGINGS, new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> SUPERHERO_BOOTS = ITEMS.register("superhero_boots",
            () -> new SuperheroArmorItem(ArmorItem.Type.BOOTS, new Item.Properties().stacksTo(1)));

    private ModItems() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
    }
}
