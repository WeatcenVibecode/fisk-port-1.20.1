package com.fiskmods.heroes;

import com.fiskmods.heroes.common.item.ModCreativeTabs;
import com.fiskmods.heroes.common.item.ModItems;
import com.fiskmods.heroes.common.network.ModNetwork;
import com.fiskmods.heroes.pack.HeroPackLoader;
import com.mojang.logging.LogUtils;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;

import java.nio.file.Path;

@Mod(FiskHeroesMod.MOD_ID)
public class FiskHeroesMod {
    public static final String MOD_ID = "fiskheroes";
    public static final Logger LOGGER = LogUtils.getLogger();

    public FiskHeroesMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();

        ModItems.register(modBus);
        ModCreativeTabs.register(modBus);
        modBus.addListener(this::onCommonSetup);

        MinecraftForge.EVENT_BUS.addListener(this::onAddReloadListeners);

        // Load HeroPack definitions early so CreativeTab and registries are populated
        HeroPackLoader.loadFromClasspath();
    }

    private void onCommonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            ModNetwork.register();
            Path externalDir = FMLPaths.GAMEDIR.get().resolve("fiskheroes").resolve("heropacks");
            HeroPackLoader.loadFromClasspathAndDirectory(externalDir);
        });
    }

    private void onAddReloadListeners(final AddReloadListenerEvent event) {
        event.addListener((ResourceManagerReloadListener) resourceManager -> {
            Path externalDir = FMLPaths.GAMEDIR.get().resolve("fiskheroes").resolve("heropacks");
            HeroPackLoader.loadFromClasspathAndDirectory(externalDir);
        });
    }
}
