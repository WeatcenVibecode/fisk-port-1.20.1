package com.fiskmods.gameboii;

import com.fiskmods.heroes.FiskHeroesMod;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

/**
 * Item registrations for the Gameboii handheld console and cartridges.
 */
public final class GameboiiItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, FiskHeroesMod.MOD_ID);

    public static final RegistryObject<Item> GAMEBOII = ITEMS.register("gameboii",
            () -> new GameboiiItem(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> BATFISH_CARTRIDGE = ITEMS.register("gameboii_cartridge",
            () -> new GameboiiCartridgeItem("batfish", new Item.Properties().stacksTo(1)));

    private GameboiiItems() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
    }

    public static List<Item> getAllItems() {
        return List.of(GAMEBOII.get(), BATFISH_CARTRIDGE.get());
    }
}
