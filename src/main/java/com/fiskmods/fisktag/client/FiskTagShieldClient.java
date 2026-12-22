package com.fiskmods.fisktag.client;

import com.fiskmods.fisktag.FiskTagNetwork;
import com.fiskmods.fisktag.FiskTagShieldPacket;
import com.fiskmods.fisktag.SideModulesBootstrap;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.IEventBus;

public final class FiskTagShieldClient {
    private FiskTagShieldClient() {
    }

    public static void register(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(SideModulesBootstrap.SHIELD.get(), FiskTagShieldRenderer::new));
        MinecraftForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickEmpty event) ->
                FiskTagNetwork.CHANNEL.sendToServer(new FiskTagShieldPacket()));
    }
}
