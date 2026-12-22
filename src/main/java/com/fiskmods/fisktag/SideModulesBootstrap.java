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

    private static final net.minecraftforge.registries.DeferredRegister<net.minecraft.world.entity.EntityType<?>> ENTITIES =
            net.minecraftforge.registries.DeferredRegister.create(
                    net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES, "fisktag");
    public static final net.minecraftforge.registries.RegistryObject<net.minecraft.world.entity.EntityType<FiskTagShieldEntity>>
            SHIELD = ENTITIES.register("shield", () -> net.minecraft.world.entity.EntityType.Builder
                    .<FiskTagShieldEntity>of(FiskTagShieldEntity::new, net.minecraft.world.entity.MobCategory.MISC)
                    .sized(1.0f, FiskTagShieldEntity.MAX_HEIGHT).clientTrackingRange(10).build("shield"));

    private SideModulesBootstrap() {}

    public static synchronized void register(IEventBus modBus) {
        if (modRegistered) {
            return;
        }
        modRegistered = true;

        BookItems.register(modBus);
        FiskTagItems.register(modBus);
        GameboiiItems.register(modBus);

        ENTITIES.register(modBus);
        modBus.addListener(SideModulesBootstrap::onCommonSetup);
        net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
                () -> () -> com.fiskmods.fisktag.client.FiskTagShieldClient.register(modBus));

        if (!forgeListenersRegistered) {
            forgeListenersRegistered = true;
            MinecraftForge.EVENT_BUS.addListener(FiskTagGameManager::onServerTick);
            MinecraftForge.EVENT_BUS.addListener(
                    (net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) -> {
                        if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player
                                && event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND) {
                            FiskTagShieldEntity.tryPlace(player);
                        }
                    });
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
