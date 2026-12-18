package com.fiskmods.heroes.client.render;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.client.pack.HeroRenderer;
import com.fiskmods.heroes.client.pack.HeroRendererRegistry;
import com.fiskmods.heroes.client.pack.RenderEntityProxy;
import com.fiskmods.heroes.client.pack.RenderPackLoader;
import com.fiskmods.heroes.client.pack.RenderScriptObjects;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Unified registration entrypoint for Workstream 5 (client rendering, Rhino renderers,
 * Tabula models, {@code .fsk} animations, core shaders, and power HUD overlays).
 */
public final class ClientRenderModule {
    private static final AtomicBoolean REGISTERED = new AtomicBoolean(false);
    private static float activeCameraShake = 0.0f;

    private ClientRenderModule() {}

    public static void register(IEventBus modBus) {
        if (!REGISTERED.compareAndSet(false, true)) {
            return;
        }
        modBus.addListener(ClientRenderModule::onClientSetup);
        modBus.addListener(FiskShaders::onRegisterShaders);
        modBus.addListener(ClientRenderModule::onAddLayers);
        modBus.addListener(ClientRenderModule::onRegisterOverlays);
        modBus.addListener((net.minecraftforge.client.event.RegisterClientReloadListenersEvent e) ->
                e.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener) rm ->
                        DynamicTxTextureManager.clearCache()));

        IEventBus forgeBus = MinecraftForge.EVENT_BUS;
        forgeBus.addListener(ClientRenderModule::onClientTick);
        forgeBus.addListener(ClientRenderModule::onRenderHand);
        forgeBus.addListener(ClientRenderModule::onRenderLevelStage);
        forgeBus.addListener(ClientRenderModule::onComputeCameraAngles);
    }

    private static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            Path externalDir = FMLPaths.GAMEDIR.get().resolve("fiskheroes").resolve("heropacks");
            RenderPackLoader.loadFromClasspathAndDirectory(externalDir);
            HeroItemProperties.register();
        });
    }

    private static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        for (String skin : new String[]{"default", "slim"}) {
            PlayerRenderer playerRenderer = event.getSkin(skin);
            if (playerRenderer != null) {
                boolean slim = "slim".equals(skin);
                PlayerModel<AbstractClientPlayer> innerModel = new PlayerModel<>(
                        LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(0.20f), slim), 64, 64).bakeRoot(),
                        slim
                );
                PlayerModel<AbstractClientPlayer> outerModel = new PlayerModel<>(
                        LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(0.35f), slim), 64, 64).bakeRoot(),
                        slim
                );
                playerRenderer.addLayer(new HeroArmorLayer<>(playerRenderer, innerModel, outerModel));
            }
        }
    }

    private static void onRegisterOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("fiskheroes_power_hud", HeroHudRenderer.INSTANCE);
    }

    private static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            activeCameraShake = 0.0f;
            return;
        }

        // Update trail history & camera shake for local player
        Hero hero = HeroHelper.getHero(mc.player);
        if (hero == null) {
            activeCameraShake = 0.0f;
            return;
        }
        HeroRenderer renderer = HeroRendererRegistry.get(hero.getId());
        IHeroData data = HeroDataProvider.get(mc.player).orElse(null);
        if (renderer == null || data == null) {
            activeCameraShake = 0.0f;
            return;
        }

        RenderEntityProxy proxy = ClientRenderEntityBridge.createRenderProxy(mc.player, data, 1.0f);
        RenderScriptObjects.RenderProperty trailProp = renderer.findProperty("fiskheroes:trail");
        if (trailProp != null && trailProp.trail != null && trailProp.trail.definition != null && trailProp.isConditionMet(proxy)) {
            BeamTrailRenderer.recordTrailSample(mc.player.getUUID(), mc.player.position(), mc.level.getGameTime(), trailProp.trail.definition.getFade());
        } else {
            BeamTrailRenderer.clearTrail(mc.player.getUUID());
        }

        float shakeSum = 0.0f;
        for (RenderScriptObjects.RenderProperty prop : renderer.getBoundProperties()) {
            if ("fiskheroes:camera_shake".equals(prop.type) && prop.isConditionMet(proxy)) {
                shakeSum += (float) (prop.intensity * prop.factor);
            }
        }
        activeCameraShake = Math.min(2.5f, shakeSum);
    }

    private static void onRenderHand(RenderHandEvent event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        Hero hero = HeroHelper.getHero(mc.player);
        if (hero == null) return;
        HeroRenderer renderer = HeroRendererRegistry.get(hero.getId());
        IHeroData data = HeroDataProvider.get(mc.player).orElse(null);
        if (renderer == null || data == null) return;

        RenderEntityProxy proxy = ClientRenderEntityBridge.createRenderProxy(mc.player, data, event.getPartialTick());
        HeroEffectsRenderer.renderEffects(
                event.getPoseStack(),
                event.getMultiBufferSource(),
                event.getPackedLight(),
                null,
                renderer,
                proxy,
                "CHESTPLATE",
                true,
                mc.player.tickCount + event.getPartialTick()
        );
        HeroEffectsRenderer.renderActiveBeams(
                event.getPoseStack(),
                event.getMultiBufferSource(),
                null,
                renderer,
                mc.player,
                data,
                proxy,
                true,
                mc.player.tickCount + event.getPartialTick()
        );
    }

    private static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;

        Hero hero = HeroHelper.getHero(mc.player);
        if (hero == null) return;
        HeroRenderer renderer = HeroRendererRegistry.get(hero.getId());
        IHeroData data = HeroDataProvider.get(mc.player).orElse(null);
        if (renderer == null || data == null) return;

        RenderEntityProxy proxy = ClientRenderEntityBridge.createRenderProxy(mc.player, data, event.getPartialTick());
        RenderScriptObjects.RenderProperty trailProp = renderer.findProperty("fiskheroes:trail");
        if (trailProp != null && trailProp.trail != null && trailProp.trail.definition != null && trailProp.isConditionMet(proxy)) {
            BeamTrailRenderer.renderSpeedsterTrail(
                    event.getPoseStack(),
                    mc.renderBuffers().bufferSource(),
                    mc.player.getUUID(),
                    trailProp.trail.definition,
                    mc.gameRenderer.getMainCamera().getPosition(),
                    mc.level.getGameTime(),
                    event.getPartialTick()
            );
        }
    }

    private static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (activeCameraShake <= 0.001f) return;
        double t = event.getPartialTick() + (Minecraft.getInstance().player != null ? Minecraft.getInstance().player.tickCount : 0);
        event.setPitch((float) (event.getPitch() + Math.sin(t * 2.1) * activeCameraShake));
        event.setYaw((float) (event.getYaw() + Math.cos(t * 2.7) * activeCameraShake));
        event.setRoll((float) (event.getRoll() + Math.sin(t * 3.3) * activeCameraShake * 0.5));
    }
}
