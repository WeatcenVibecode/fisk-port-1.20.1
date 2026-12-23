package com.fiskmods.fisktag.client.weapon;

import com.fiskmods.fisktag.FiskTagWeaponAnimation;
import com.fiskmods.fisktag.FiskTagWeaponDef;
import com.fiskmods.heroes.common.hook.MixinHooks;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ComputeFovModifierEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;

import javax.annotation.Nullable;

/** Client side of the FiskTag weapons beyond the item itself. */
public final class WeaponClientEvents {
    @Nullable private static LivingEntity renderedEntity;

    private WeaponClientEvents() {}

    public static void register(IEventBus modBus) {
        modBus.addListener(WeaponClientEvents::addLayers);
        // Registered after the hero pose: the original applies item animations over the hero's
        MixinHooks.registerPoseCallback(WeaponPose::apply);
        MinecraftForge.EVENT_BUS.addListener(WeaponClientEvents::onClientTick);
        MinecraftForge.EVENT_BUS.addListener((RenderLivingEvent.Pre<?, ?> event) -> renderedEntity = event.getEntity());
        MinecraftForge.EVENT_BUS.addListener((RenderLivingEvent.Post<?, ?> event) -> renderedEntity = null);
        MinecraftForge.EVENT_BUS.addListener((RenderGuiOverlayEvent.Pre event) -> WeaponHud.onOverlay(event));
        MinecraftForge.EVENT_BUS.addListener(WeaponClientEvents::onRenderHand);
        MinecraftForge.EVENT_BUS.addListener(WeaponClientEvents::onCameraAngles);
        MinecraftForge.EVENT_BUS.addListener(WeaponClientEvents::onFov);
        MinecraftForge.EVENT_BUS.addListener(WeaponClientEvents::onMovementInput);
        MinecraftForge.EVENT_BUS.addListener(WeaponClientEvents::onRenderLevel);
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> WeaponShots.clear());
    }

    /** The entity whose held item is being drawn; the item renderer is not told. */
    @Nullable
    static LivingEntity renderedEntity() {
        return renderedEntity;
    }

    /** Original {@code ASMHooksClient}: how much firing slows a walk, instead of the usual item-use crawl. */
    private static void onMovementInput(net.minecraftforge.client.event.MovementInputUpdateEvent event) {
        var player = event.getEntity();
        if (player.isUsingItem() && !player.isPassenger()
                && player.getUseItem().getItem() instanceof com.fiskmods.fisktag.FiskTagWeaponItem weapon) {
            float slow = weapon.getDefinition(player.getUseItem()).activation().moveSlowdown();
            float factor = Math.max(0.0f, 1.0f - slow) / 0.2f; // vanilla multiplies by 0.2 afterwards
            event.getInput().leftImpulse *= factor;
            event.getInput().forwardImpulse *= factor;
        }
    }

    private static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (String skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) {
                renderer.addLayer(new DualWeaponLayer(renderer));
            }
        }
    }

    private static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase == TickEvent.Phase.END && !mc.isPaused()) {
            WeaponClientState.tick(mc);
            WeaponShots.tick();
        }
    }

    /** First person: the second pistol in the empty off hand (original {@code SHRenderHooks.renderItemInFirstPerson}). */
    private static void onRenderHand(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || event.getHand() != InteractionHand.OFF_HAND || !event.getItemStack().isEmpty()) {
            return;
        }
        FiskTagWeaponDef def = FiskTagWeaponAnimation.heldWeapon(player);
        if (def == null || !WeaponItemRenderer.isDual(def) || player.isInvisible()) {
            return;
        }
        WeaponRenderer renderer = WeaponRenderers.of(player.getMainHandItem());
        if (renderer == null) {
            return;
        }
        boolean mirrored = player.getMainArm() == HumanoidArm.RIGHT;
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        WeaponItemRenderer.legacyFirstPersonArm(pose, mirrored ? -1 : 1, 0, 0);
        WeaponItemRenderer.legacyEquipped(pose, mirrored);
        WeaponItemRenderer.firstPerson(pose, event.getMultiBufferSource(), renderer, def, player, mirrored,
                event.getPackedLight(), event.getPartialTick());
        pose.popPose();
    }

    private static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (!Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
            return;
        }
        float[] shake = WeaponClientState.cameraShake((float) event.getPartialTick());
        event.setPitch(event.getPitch() + shake[0]);
        event.setYaw(event.getYaw() + shake[1]);
        event.setRoll(event.getRoll() + shake[2]);
    }

    /**
     * The original lowers the sensitivity setting itself while scoped; this is the same change as a factor on the
     * mouse movement, which the game has already scaled by {@code (sensitivity * 0.6 + 0.2)^3}.
     */
    public static double scopeMouseFactor() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        FiskTagWeaponDef def = FiskTagWeaponAnimation.heldWeapon(player);
        if (def == null || !def.hasScope() || !mc.options.getCameraType().isFirstPerson()) {
            return 1.0;
        }
        float scope = WeaponClientState.scope(player, mc.getFrameTime());
        if (scope <= 0) {
            return 1.0;
        }
        double sensitivity = mc.options.sensitivity().get();
        double scoped = sensitivity * (1.0 - def.scopeZoom() * 0.7 * scope);
        double ratio = (scoped * 0.6 + 0.2) / (sensitivity * 0.6 + 0.2);
        return ratio * ratio * ratio;
    }

    /** Scope zoom (original {@code ClientRenderHandler.onFOVUpdate}). */
    private static void onFov(ComputeFovModifierEvent event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        FiskTagWeaponDef def = FiskTagWeaponAnimation.heldWeapon(player);
        if (def == null || !def.hasScope() || !mc.options.getCameraType().isFirstPerson()) {
            return;
        }
        float partial = mc.getFrameTime();
        float f = WeaponClientState.scope(player, partial) * Math.abs(Mth.cos(player.getAttackAnim(partial) * Mth.PI));
        if (f <= 0) {
            return;
        }
        float zoom = def.scopeZoom() * 0.8f - 0.1f * WeaponClientState.cooldown(player, partial);
        event.setNewFovModifier(Mth.lerp(f, event.getNewFovModifier(), Mth.clamp(1 - 0.9f * zoom, 0.1f, 1)));
    }

    private static void onRenderLevel(RenderLevelStageEvent event) {
        WeaponMuzzle.worldProjection = event.getProjectionMatrix().m11();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || WeaponShots.isEmpty()) {
            return;
        }
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        WeaponShots.render(event.getPoseStack(), buffers, event.getCamera().getPosition(), event.getPartialTick());
        buffers.endBatch();
    }
}
