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
import com.fiskmods.heroes.common.item.SuperheroArmorItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.client.event.RenderArmEvent;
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
    private static float fpAimBlend = 0.0f;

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
        forgeBus.addListener(ClientRenderModule::onRenderPlayerPre);
        forgeBus.addListener(ClientRenderModule::onRenderArm);
        forgeBus.addListener(ClientRenderModule::onRenderHand);
        forgeBus.addListener(ClientRenderModule::onRenderLevelStage);
        forgeBus.addListener(ClientRenderModule::onComputeCameraAngles);
    }

    private static void onRenderPlayerPre(net.minecraftforge.client.event.RenderPlayerEvent.Pre event) {
        if (!(event.getEntity() instanceof AbstractClientPlayer player)) return;
        Hero hero = HeroHelper.getHero(player);
        if (hero == null) return;
        PlayerModel<AbstractClientPlayer> model = event.getRenderer().getModel();
        IHeroData data = HeroDataProvider.get(player).orElse(null);
        // Hide the player's outer skin layers (hat/hair, jacket, sleeves, pants) while wearing a hero suit
        // so hair/hat pixels never poke out of Mysterio's fishbowl or Iron Man's helmet.
        boolean maskOpen = data != null && data.getBoolean("fiskheroes:mask_open");
        if (!maskOpen) {
            model.hat.visible = false;
            if (hero.getId().getPath().contains("mysterio")) {
                // Hide player head inside Mysterio's closed fishbowl dome so face pixels never show through
                model.head.visible = false;
            }
        }
        model.jacket.visible = false;
        model.leftSleeve.visible = false;
        model.rightSleeve.visible = false;
        model.leftPants.visible = false;
        model.rightPants.visible = false;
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

    /**
     * Renders the hero's armored sleeve, glowing lights layer, and arm-attached effects
     * (retractable blade, shield, crab cannon, glyph, boosters, overlays) in first-person
     * when the player's hand is empty, replacing the bare vanilla skin arm.
     */
    private static void onRenderArm(RenderArmEvent event) {
        AbstractClientPlayer player = event.getPlayer();
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        Hero chestHero = SuperheroArmorItem.getHero(chest);
        if (chestHero == null) {
            return;
        }
        HeroRenderer renderer = HeroRendererRegistry.get(chestHero.getId());
        IHeroData data = HeroDataProvider.get(player).orElse(null);
        if (renderer == null || data == null) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (!(mc.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer playerRenderer)) {
            return;
        }

        float partialTick = mc.getFrameTime();
        RenderEntityProxy proxy = ClientRenderEntityBridge.createRenderProxy(player, data, partialTick);
        float opacity = 1.0f;
        RenderScriptObjects.RenderProperty opacityProp = renderer.findProperty("fiskheroes:opacity");
        if (opacityProp != null && opacityProp.isConditionMet(proxy)) {
            opacity = (float) Math.max(0.0, Math.min(1.0, opacityProp.resolveOpacity(proxy, "CHESTPLATE")));
        }
        if (opacity <= 0.01f) {
            return;
        }

        ResourceManager rm = mc.getResourceManager();
        ResourceLocation tex = renderer.resolveTexture(proxy, "CHESTPLATE");
        if (tex != null) {
            tex = DynamicTxTextureManager.resolve(tex, proxy);
        }
        if (tex == null || (!DynamicTxTextureManager.isGenerated(tex) && rm.getResource(tex).isEmpty())) {
            tex = SuperheroArmorItem.resolveFallbackHeroTexture(chestHero, EquipmentSlot.CHEST);
        }
        ResourceLocation lightsTex = renderer.resolveLightsTexture(proxy, "CHESTPLATE");
        if (lightsTex != null) {
            lightsTex = DynamicTxTextureManager.resolve(lightsTex, proxy);
        }

        boolean isRight = event.getArm() == HumanoidArm.RIGHT;
        PlayerModel<AbstractClientPlayer> model = playerRenderer.getModel();
        ModelPart arm = isRight ? model.rightArm : model.leftArm;
        ModelPart sleeve = isRight ? model.rightSleeve : model.leftSleeve;

        float ax = arm.x, ay = arm.y, az = arm.z, arx = arm.xRot, ary = arm.yRot, arz = arm.zRot;
        boolean aVis = arm.visible;
        float sx = sleeve.x, sy = sleeve.y, sz = sleeve.z, srx = sleeve.xRot, sry = sleeve.yRot, srz = sleeve.zRot;
        boolean sVis = sleeve.visible;

        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource buffers = event.getMultiBufferSource();
        int packedLight = event.getPackedLight();

        try {
            model.attackTime = 0.0f;
            model.crouching = false;
            model.swimAmount = 0.0f;
            arm.xRot = 0.0f;
            arm.yRot = 0.0f;
            arm.zRot = 0.0f;
            arm.visible = true;
            sleeve.xRot = 0.0f;
            sleeve.yRot = 0.0f;
            sleeve.zRot = 0.0f;
            sleeve.visible = true;

            poseStack.pushPose();
            // Tilt/extend the first-person arm forward smoothly while aiming/firing beams or Crab Cannon,
            // keeping the shoulder end tucked off-screen (matching 1.7.10 dual_aiming / aiming_fpcorr).
            boolean beamAim = data.getBoolean("fiskheroes:energy_projection")
                    || data.getBoolean("fiskheroes:beam_shooting")
                    || (data.getBoolean("fiskheroes:beam_charging") && data.getFloat("fiskheroes:beam_charge") > 0.1f);
            boolean cannonAim = data.getBoolean("fiskheroes:aiming");
            float targetAim = (beamAim || cannonAim) ? 1.0f : 0.0f;
            fpAimBlend += (targetAim - fpAimBlend) * 0.14f;
            if (fpAimBlend < 0.002f) fpAimBlend = 0.0f;
            if (fpAimBlend > 0.998f) fpAimBlend = 1.0f;
            if (fpAimBlend > 0.001f && isRight) {
                poseStack.translate(-0.08f * fpAimBlend, -0.04f * fpAimBlend, -0.10f * fpAimBlend);
                poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-10.0f * fpAimBlend));
                poseStack.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-8.0f * fpAimBlend));
                poseStack.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-6.0f * fpAimBlend));
            }
            // Draw only the player's base skin arm (NOT the outer sleeve layer) underneath so
            // transparent/untransformed suit textures never leave an empty void and the outer skin layer stays hidden.
            ResourceLocation skinTex = player.getSkinTextureLocation();
            VertexConsumer skinVc = buffers.getBuffer(RenderType.entityTranslucent(skinTex));
            arm.render(poseStack, skinVc, packedLight, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);

            poseStack.pushPose();
            // Scale armor sleeve slightly above bare arm so textures never z-fight
            poseStack.scale(1.015f, 1.015f, 1.015f);
            if (tex != null && (DynamicTxTextureManager.isGenerated(tex) || rm.getResource(tex).isPresent())) {
                VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(tex));
                arm.render(poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, opacity);
                sleeve.render(poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, opacity);
            }
            if (lightsTex != null && (DynamicTxTextureManager.isGenerated(lightsTex) || rm.getResource(lightsTex).isPresent())) {
                VertexConsumer lvc = AdditiveVertexConsumer.of(buffers, lightsTex);
                arm.render(poseStack, lvc, 0xF000F0, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, opacity);
                sleeve.render(poseStack, lvc, 0xF000F0, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, opacity);
            }
            poseStack.popPose();

            // Render arm-attached effects (blade, shield, crab cannon, glyph, overlays, boosters) in first-person
            if (isRight || player.getOffhandItem().isEmpty()) {
                HeroEffectsRenderer.renderEffects(
                        poseStack,
                        buffers,
                        packedLight,
                        model,
                        renderer,
                        proxy,
                        "CHESTPLATE",
                        true,
                        player.tickCount + partialTick
                );
            }
            poseStack.popPose();
            event.setCanceled(true);
        } finally {
            arm.x = ax; arm.y = ay; arm.z = az;
            arm.xRot = arx; arm.yRot = ary; arm.zRot = arz;
            arm.visible = aVis;
            sleeve.x = sx; sleeve.y = sy; sleeve.z = sz;
            sleeve.xRot = srx; sleeve.yRot = sry; sleeve.zRot = srz;
            sleeve.visible = sVis;
        }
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

        PlayerModel<AbstractClientPlayer> model = null;
        if (mc.getEntityRenderDispatcher().getRenderer(mc.player) instanceof PlayerRenderer playerRenderer) {
            model = playerRenderer.getModel();
        }
        RenderEntityProxy proxy = ClientRenderEntityBridge.createRenderProxy(mc.player, data, event.getPartialTick());
        // Empty-hand effects already render in exact arm space via onRenderArm; keep beams + held-item effects here.
        if (!event.getItemStack().isEmpty()) {
            HeroEffectsRenderer.renderEffects(
                    event.getPoseStack(),
                    event.getMultiBufferSource(),
                    event.getPackedLight(),
                    model,
                    renderer,
                    proxy,
                    "CHESTPLATE",
                    true,
                    mc.player.tickCount + event.getPartialTick()
            );
        }
        HeroEffectsRenderer.renderCameraCenteredFirstPersonEffects(
                event.getPoseStack(),
                event.getMultiBufferSource(),
                event.getPackedLight(),
                model,
                renderer,
                proxy,
                "CHESTPLATE",
                mc.player.tickCount + event.getPartialTick()
        );
        // When dual-aiming/firing energy projection (e.g. Mysterio) with an empty offhand,
        // vanilla never calls onRenderArm for the left hand — render the mirrored left arm + glyph
        // so both green beams emerge directly from visible raised hands.
        if (model != null && mc.player.getOffhandItem().isEmpty() && shouldShowDualLeftArm(data, renderer, proxy)) {
            renderMirroredFirstPersonLeftArm(
                    event.getPoseStack(),
                    event.getMultiBufferSource(),
                    event.getPackedLight(),
                    mc.player,
                    model,
                    hero,
                    renderer,
                    proxy,
                    mc.player.tickCount + event.getPartialTick()
            );
        }
        // Render first-person tentacle lunges (Doctor Octopus) when jab/grab/strike is active
        HeroEffectsRenderer.renderFirstPersonTentacles(
                event.getPoseStack(),
                event.getMultiBufferSource(),
                event.getPackedLight(),
                renderer,
                proxy,
                data,
                mc.player,
                event.getPartialTick(),
                mc.player.tickCount + event.getPartialTick()
        );
        HeroEffectsRenderer.renderActiveBeams(
                event.getPoseStack(),
                event.getMultiBufferSource(),
                model,
                renderer,
                mc.player,
                data,
                proxy,
                true,
                mc.player.tickCount + event.getPartialTick()
        );
    }

    private static boolean shouldShowDualLeftArm(IHeroData data, HeroRenderer renderer, RenderEntityProxy proxy) {
        if (!data.getBoolean("fiskheroes:energy_projection")
                && !data.getBoolean("fiskheroes:beam_shooting")
                && !(data.getBoolean("fiskheroes:beam_charging") && data.getFloat("fiskheroes:beam_charge") > 0.1f)) {
            return false;
        }
        RenderScriptObjects.RenderProperty ep = renderer.findProperty("fiskheroes:energy_projection");
        if (ep != null && ep.constellation != null && ep.isConditionMet(proxy)) {
            for (java.util.Map<String, Object> b : ep.constellation.beams) {
                if ("leftArm".equals(b.get("anchor"))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void renderMirroredFirstPersonLeftArm(
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            AbstractClientPlayer player,
            PlayerModel<AbstractClientPlayer> model,
            Hero hero,
            HeroRenderer renderer,
            RenderEntityProxy proxy,
            float timeTicks
    ) {
        Minecraft mc = Minecraft.getInstance();
        ResourceManager rm = mc.getResourceManager();
        ResourceLocation tex = renderer.resolveTexture(proxy, "CHESTPLATE");
        if (tex != null) tex = DynamicTxTextureManager.resolve(tex, proxy);
        if (tex == null || (!DynamicTxTextureManager.isGenerated(tex) && rm.getResource(tex).isEmpty())) {
            tex = SuperheroArmorItem.resolveFallbackHeroTexture(hero, EquipmentSlot.CHEST);
        }
        ResourceLocation lightsTex = renderer.resolveLightsTexture(proxy, "CHESTPLATE");
        if (lightsTex != null) lightsTex = DynamicTxTextureManager.resolve(lightsTex, proxy);

        ModelPart arm = model.leftArm;
        ModelPart sleeve = model.leftSleeve;
        float ax = arm.x, ay = arm.y, az = arm.z, arx = arm.xRot, ary = arm.yRot, arz = arm.zRot;
        boolean aVis = arm.visible;
        float sx = sleeve.x, sy = sleeve.y, sz = sleeve.z, srx = sleeve.xRot, sry = sleeve.yRot, srz = sleeve.zRot;
        boolean sVis = sleeve.visible;

        try {
            arm.xRot = 0.0f; arm.yRot = 0.0f; arm.zRot = 0.0f; arm.visible = true;
            sleeve.xRot = 0.0f; sleeve.yRot = 0.0f; sleeve.zRot = 0.0f; sleeve.visible = true;

            poseStack.pushPose();
            // Match vanilla ItemInHandRenderer.renderPlayerArm(side = LEFT), plus mirrored fpAimBlend
            poseStack.translate(-0.64f, -0.60f, -0.72f);
            poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-45.0f));
            poseStack.translate(1.0f, 3.6f, 3.5f);
            poseStack.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-120.0f));
            poseStack.mulPose(com.mojang.math.Axis.XP.rotationDegrees(200.0f));
            poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(135.0f));
            poseStack.translate(-5.6f, 0.0f, 0.0f);
            if (fpAimBlend > 0.001f) {
                poseStack.translate(0.08f * fpAimBlend, -0.04f * fpAimBlend, -0.10f * fpAimBlend);
                poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(10.0f * fpAimBlend));
                poseStack.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-8.0f * fpAimBlend));
                poseStack.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(6.0f * fpAimBlend));
            }

            ResourceLocation skinTex = player.getSkinTextureLocation();
            VertexConsumer skinVc = buffers.getBuffer(RenderType.entityTranslucent(skinTex));
            arm.render(poseStack, skinVc, packedLight, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);

            poseStack.pushPose();
            poseStack.scale(1.015f, 1.015f, 1.015f);
            if (tex != null && (DynamicTxTextureManager.isGenerated(tex) || rm.getResource(tex).isPresent())) {
                VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(tex));
                arm.render(poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
                sleeve.render(poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
            }
            if (lightsTex != null && (DynamicTxTextureManager.isGenerated(lightsTex) || rm.getResource(lightsTex).isPresent())) {
                VertexConsumer lvc = AdditiveVertexConsumer.of(buffers, lightsTex);
                arm.render(poseStack, lvc, 0xF000F0, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
                sleeve.render(poseStack, lvc, 0xF000F0, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
            }
            poseStack.popPose();

            // Render mirrored arm-attached effects (e.g. Mysterio's left glowing green glyph)
            HeroEffectsRenderer.renderMirroredArmEffects(
                    poseStack, buffers, packedLight, model, renderer, proxy, "CHESTPLATE", timeTicks
            );
            poseStack.popPose();
        } finally {
            arm.x = ax; arm.y = ay; arm.z = az;
            arm.xRot = arx; arm.yRot = ary; arm.zRot = arz;
            arm.visible = aVis;
            sleeve.x = sx; sleeve.y = sy; sleeve.z = sz;
            sleeve.xRot = srx; sleeve.yRot = sry; sleeve.zRot = srz;
            sleeve.visible = sVis;
        }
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
