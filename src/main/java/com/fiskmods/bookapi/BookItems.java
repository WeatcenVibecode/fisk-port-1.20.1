package com.fiskmods.bookapi;

import com.fiskmods.heroes.FiskHeroesMod;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

/**
 * Item registrations for BookAPI comic and guide books.
 */
public final class BookItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, FiskHeroesMod.MOD_ID);

    public static final RegistryObject<Item> METAHUMAN_LOG = ITEMS.register("metahuman_log",
            () -> new HeroBookItem("metahuman_log", new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> CACTUS_JOURNAL = ITEMS.register("cactus_journal",
            () -> new HeroBookItem("cactus_journal", new Item.Properties().stacksTo(1)));

    private BookItems() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
    }

    public static List<Item> getAllItems() {
        return List.of(METAHUMAN_LOG.get(), CACTUS_JOURNAL.get());
    }
}
