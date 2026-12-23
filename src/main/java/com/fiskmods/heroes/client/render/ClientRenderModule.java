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
                e.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener) rm -> {
                    DynamicTxTextureManager.clearCache();
                    com.fiskmods.heroes.client.sound.SoundDefs.clear();
                }));

        IEventBus forgeBus = MinecraftForge.EVENT_BUS;
        forgeBus.addListener(ClientRenderModule::onClientTick);
        forgeBus.addListener(ClientRenderModule::onRenderPlayerPre);
        forgeBus.addListener(ClientRenderModule::onRenderArm);
        forgeBus.addListener(ClientRenderModule::onRenderNameTag);
        forgeBus.addListener(ClientRenderModule::onRenderHand);
        forgeBus.addListener(ClientRenderModule::onRenderLevelStage);
        forgeBus.addListener(com.fiskmods.heroes.client.HeroCamera::onClientTick);
        forgeBus.addListener(com.fiskmods.heroes.client.HeroCamera::onCameraAngles);
    }

    private static void onRenderPlayerPre(net.minecraftforge.client.event.RenderPlayerEvent.Pre event) {
        if (!(event.getEntity() instanceof AbstractClientPlayer player)) return;
        Hero hero = HeroHelper.getHero(player);
        if (hero == null) return;
        // A shape shifter in disguise shows the other player's skin, clothes layers and all
        if (com.fiskmods.heroes.common.hero.modifier.combat.ShapeShiftingModifier.disguiseOf(player) != null) return;
        PlayerModel<AbstractClientPlayer> model = event.getRenderer().getModel();
        // 1.7.10 skins had no jacket, sleeve or pant layers
        model.jacket.visible = false;
        model.leftSleeve.visible = false;
        model.rightSleeve.visible = false;
        model.leftPants.visible = false;
        model.rightPants.visible = false;
        float shown = SuitInvisibility.alpha(player);
        if (shown <= 0.0f) {
            event.setCanceled(true); // the original drew nothing of an invisible hero
        } else if (shown < 1.0f || suitOpacity(player, hero) < 1.0f) {
            // Original shouldRenderDefaultModel: no skin under a see through suit
            model.setAllVisible(false);
        } else if (HeroArmorLayer.hasFixedHatLayer(player)) {
            model.hat.visible = false; // drawn flat by the armor layer instead
        }
    }

    private static void onRenderNameTag(net.minecraftforge.client.event.RenderNameTagEvent event) {
        if (event.getEntity() instanceof net.minecraft.world.entity.player.Player player) {
            String name = com.fiskmods.heroes.common.hero.modifier.combat.ShapeShiftingModifier.disguiseOf(player);
            if (name != null) {
                event.setContent(net.minecraft.network.chat.Component.literal(name));
            }
        }
    }

    private static float suitOpacity(AbstractClientPlayer player, Hero hero) {
        HeroRenderer renderer = HeroRendererRegistry.get(hero.getId());
        IHeroData data = HeroDataProvider.get(player).orElse(null);
        if (renderer == null || data == null) {
            return 1.0f;
        }
        RenderScriptObjects.RenderProperty property = renderer.findProperty("fiskheroes:opacity");
        if (property == null) {
            return 1.0f;
        }
        RenderEntityProxy proxy = ClientRenderEntityBridge.createRenderProxy(player, data, Minecraft.getInstance().getFrameTime());
        return property.isConditionMet(proxy) ? (float) property.resolveOpacity(proxy, "CHESTPLATE") : 1.0f;
    }

    private static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            RenderPackLoader.loadFromClasspath();
            HeroItemProperties.register();
        });
    }

    private static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        for (String skin : new String[]{"default", "slim"}) {
            PlayerRenderer playerRenderer = event.getSkin(skin);
            if (playerRenderer != null) {
                playerRenderer.addLayer(new HeroArmorLayer<>(playerRenderer, HeroArmorModel.<AbstractClientPlayer>bake()));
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
            return;
        }

        // Update trail history for local player
        Hero hero = HeroHelper.getHero(mc.player);
        if (hero == null) {
            return;
        }
        HeroRenderer renderer = HeroRendererRegistry.get(hero.getId());
        IHeroData data = HeroDataProvider.get(mc.player).orElse(null);
        if (renderer == null || data == null) {
            return;
        }

        RenderEntityProxy proxy = ClientRenderEntityBridge.createRenderProxy(mc.player, data, 1.0f);
        RenderScriptObjects.RenderProperty trailProp = renderer.findProperty("fiskheroes:trail");
        if (trailProp != null && trailProp.trail != null && trailProp.trail.definition != null && trailProp.isConditionMet(proxy)) {
            BeamTrailRenderer.recordTrailSample(mc.player.getUUID(), mc.player.position(), mc.level.getGameTime(), trailProp.trail.definition.getFade());
        } else {
            BeamTrailRenderer.clearTrail(mc.player.getUUID());
        }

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
        if (chestHero == null
                || com.fiskmods.heroes.common.hero.modifier.combat.ShapeShiftingModifier.disguiseOf(player) != null) {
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

        HeroArmorTextures textures = HeroArmorTextures.resolve(renderer, proxy, chestHero, EquipmentSlot.CHEST);
        float alpha = opacity;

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
            // Aiming / dual aiming turn the hand with the animation's own first-person directives (original)
            BodyTransformHook.applyFirstPerson(player, partialTick, poseStack, !isRight);
            if (alpha >= 1.0f) {
                arm.render(poseStack, buffers.getBuffer(RenderType.entityTranslucent(player.getSkinTextureLocation())),
                        packedLight, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
            }
            PlayerModel<?> armor = poseSuitArm(arm, isRight);
            textures.draw(buffers, packedLight, OverlayTexture.NO_OVERLAY, alpha,
                    (vc, light, overlay, a) -> renderSuitArm(armor, isRight, poseStack, vc, light, overlay, a));

            if (isRight) {
                HeroEffectsRenderer.renderFirstPersonWings(poseStack, buffers, packedLight, renderer, proxy, armor.rightArm);
            }

            // Render arm-attached effects (blade, shield, crab cannon, glyph, overlays, boosters) in first-person
            if (isRight || player.getOffhandItem().isEmpty()) {
                HeroEffectsRenderer.renderEffects(
                        poseStack,
                        buffers,
                        packedLight,
                        armor,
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

    /** The suit's arm model laid over the player's {@code arm}; effects anchor to the same parts. */
    private static PlayerModel<?> poseSuitArm(ModelPart arm, boolean right) {
        PlayerModel<?> armor = HeroArmorModel.shared();
        armor.setAllVisible(false);
        ModelPart part = right ? armor.rightArm : armor.leftArm;
        ModelPart sleeve = right ? armor.rightSleeve : armor.leftSleeve;
        part.copyFrom(arm);
        sleeve.copyFrom(arm);
        part.visible = true;
        sleeve.visible = true;
        return armor;
    }

    private static void renderSuitArm(PlayerModel<?> armor, boolean right, PoseStack poseStack, VertexConsumer vc, int light,
            int overlay, float alpha) {
        (right ? armor.rightArm : armor.leftArm).render(poseStack, vc, light, overlay, 1f, 1f, 1f, alpha);
        (right ? armor.rightSleeve : armor.leftSleeve).render(poseStack, vc, light, overlay, 1f, 1f, 1f, alpha);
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
        PlayerModel<?> armor = HeroArmorModel.shared();
        RenderEntityProxy proxy = ClientRenderEntityBridge.createRenderProxy(mc.player, data, event.getPartialTick());
        // Empty-hand effects already render in exact arm space via onRenderArm; keep beams + held-item effects here.
        if (!event.getItemStack().isEmpty()) {
            HeroEffectsRenderer.renderEffects(
                    event.getPoseStack(),
                    event.getMultiBufferSource(),
                    event.getPackedLight(),
                    armor,
                    renderer,
                    proxy,
                    "CHESTPLATE",
                    true,
                    mc.player.tickCount + event.getPartialTick()
            );
        }
        // The original drew these with the bare arm, so not while an item is in the hand
        if (event.getItemStack().isEmpty() && !mc.player.isInvisible()) {
            HeroEffectsRenderer.renderCameraCenteredFirstPersonEffects(
                    event.getPoseStack(),
                    event.getMultiBufferSource(),
                    event.getPackedLight(),
                    armor,
                    renderer,
                    proxy,
                    "CHESTPLATE",
                    mc.player.tickCount + event.getPartialTick()
            );
        }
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
        HeroEffectsRenderer.renderActiveBeams(
                event.getPoseStack(),
                event.getMultiBufferSource(),
                armor,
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
        HeroArmorTextures textures = HeroArmorTextures.resolve(renderer, proxy, hero, EquipmentSlot.CHEST);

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
            // Match vanilla ItemInHandRenderer.renderPlayerArm(side = LEFT)
            poseStack.translate(-0.64f, -0.60f, -0.72f);
            poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-45.0f));
            poseStack.translate(1.0f, 3.6f, 3.5f);
            poseStack.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-120.0f));
            poseStack.mulPose(com.mojang.math.Axis.XP.rotationDegrees(200.0f));
            poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(135.0f));
            poseStack.translate(-5.6f, 0.0f, 0.0f);
            BodyTransformHook.applyFirstPerson(player, mc.getFrameTime(), poseStack, true);

            arm.render(poseStack, buffers.getBuffer(RenderType.entityTranslucent(player.getSkinTextureLocation())),
                    packedLight, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
            PlayerModel<?> armor = poseSuitArm(arm, false);
            textures.draw(buffers, packedLight, OverlayTexture.NO_OVERLAY, 1.0f,
                    (vc, light, overlay, a) -> renderSuitArm(armor, false, poseStack, vc, light, overlay, a));

            // Render mirrored arm-attached effects (e.g. Mysterio's left glowing green glyph)
            HeroEffectsRenderer.renderMirroredArmEffects(
                    poseStack, buffers, packedLight, armor, renderer, proxy, "CHESTPLATE", timeTicks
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

        com.fiskmods.heroes.client.render.effect.TentacleEffectRenderer.renderAll(event.getPoseStack(), event.getPartialTick());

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


}
