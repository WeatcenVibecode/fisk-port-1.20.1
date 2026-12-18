package com.fiskmods.fisktag;

import com.fiskmods.bookapi.BookItems;
import com.fiskmods.bookapi.BookRegistry;
import com.fiskmods.gameboii.GameboiiItems;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Unified registration entrypoint for Workstream 7 side modules (BookAPI, FiskTag, Gameboii).
 */
public final class SideModulesBootstrap {
    private static boolean modRegistered = false;
    private static boolean forgeListenersRegistered = false;

    private SideModulesBootstrap() {}

    public static synchronized void register(IEventBus modBus) {
        if (modRegistered) {
            return;
        }
        modRegistered = true;

        BookItems.register(modBus);
        FiskTagItems.register(modBus);
        GameboiiItems.register(modBus);

        modBus.addListener(SideModulesBootstrap::onCommonSetup);

        if (!forgeListenersRegistered) {
            forgeListenersRegistered = true;
            MinecraftForge.EVENT_BUS.addListener(FiskTagGameManager::onServerTick);
            MinecraftForge.EVENT_BUS.addListener(SideModulesBootstrap::registerCommands);
        }

        // Load static JSON registries early so CreativeTabs & commands have definitions ready
        BookRegistry.loadFromClasspath();
        FiskTagConfigRegistry.loadFromClasspath();
    }

    private static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            FiskTagNetwork.register();
            BookRegistry.loadFromClasspath();
            FiskTagConfigRegistry.loadFromClasspath();
        });
    }

    public static void registerCommands(RegisterCommandsEvent event) {
        FiskTagCommand.register(event.getDispatcher());
    }

    public static List<Item> getAllItems() {
        List<Item> all = new ArrayList<>();
        all.addAll(BookItems.getAllItems());
        all.addAll(FiskTagItems.getAllItems());
        all.addAll(GameboiiItems.getAllItems());
        return Collections.unmodifiableList(all);
    }
}
