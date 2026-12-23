package com.fiskmods.fisktag.client.weapon;

import com.fiskmods.fisktag.FiskTagClientState;
import com.fiskmods.fisktag.FiskTagWeaponAnimation;
import com.fiskmods.fisktag.FiskTagWeaponDef;
import com.fiskmods.fisktag.FiskTagWeaponItem;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import org.joml.Matrix4f;

/** Scope overlay and dilating crosshair of the held weapon (original {@code HudElementWeaponOverlay}). */
final class WeaponHud {
    private WeaponHud() {}

    static void onOverlay(RenderGuiOverlayEvent.Pre event) {
        boolean helmet = event.getOverlay().id().equals(VanillaGuiOverlay.HELMET.id());
        boolean crosshair = event.getOverlay().id().equals(VanillaGuiOverlay.CROSSHAIR.id());
        if (!helmet && !crosshair) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        WeaponRenderer renderer = WeaponRenderers.of(stack);
        if (renderer == null || !(stack.getItem() instanceof FiskTagWeaponItem weapon)) {
            return;
        }
        if (!mc.options.getCameraType().isFirstPerson()) {
            if (crosshair && FiskTagClientState.isActive()) {
                event.setCanceled(true);
            }
            return;
        }
        float partial = event.getPartialTick();
        WeaponScript script = renderer.script();
        // The "HUD" call of the script sets the scope overlay and how much of the crosshair is left
        renderer.setup(new WeaponEntity(player, partial), GlProxy.NONE, "HUD", WeaponClientState.scope(player, partial),
                WeaponClientState.recoil(player, partial), false);
        GuiGraphics graphics = event.getGuiGraphics();
        if (helmet) {
            drawOverlays(graphics, renderer, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
            return;
        }
        WeaponResources.Crosshair c = script.crosshair;
        ResourceLocation texture = renderer.texture(c.texture.baseKey);
        if (texture == null) {
            return;
        }
        event.setCanceled(true);
        float f = (float) c.opacity;
        if (f <= 0 || c.width <= 0 || c.height <= 0) {
            return;
        }
        FiskTagWeaponDef def = weapon.getDefinition(stack);
        if (WeaponClientState.cooldown(player, partial) > 0 || FiskTagWeaponItem.getReloadTicks(stack) > 0
                || def.ammoCapacity() > 0 && FiskTagWeaponItem.getAmmo(stack, def) <= 0) {
            f *= 0.3f;
        }
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ONE_MINUS_DST_COLOR,
                GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        int x = mc.getWindow().getGuiScaledWidth() / 2 - c.width / 2;
        int y = mc.getWindow().getGuiScaledHeight() / 2 - c.height / 2;
        float offset = WeaponClientState.crosshairOffset(partial);
        Matrix4f matrix = graphics.pose().last().pose();
        if (c.cutouts().isEmpty()) {
            quad(matrix, texture, x, y, c.width, c.height, 0, 0, 1, 1, f, f, f, 1);
        } else {
            for (WeaponResources.Cutout cut : c.cutouts()) {
                if (cut.size[0] <= 0 || cut.size[1] <= 0) {
                    continue;
                }
                quad(matrix, texture, (float) (x + cut.pos[0] + cut.axis[0] * offset),
                        (float) (y + cut.pos[1] + cut.axis[1] * offset), (float) cut.size[0], (float) cut.size[1],
                        (float) (cut.pos[0] / c.width), (float) (cut.pos[1] / c.height),
                        (float) ((cut.pos[0] + cut.size[0]) / c.width), (float) ((cut.pos[1] + cut.size[1]) / c.height),
                        f, f, f, 1);
            }
        }
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    /** The scope picture covers the screen, keeping its 16:9 shape. */
    private static void drawOverlays(GuiGraphics graphics, WeaponRenderer renderer, int width, int height) {
        float scale = Math.max(width / 16.0f, height / 9.0f);
        float w = 16 * scale;
        float h = 9 * scale;
        for (WeaponResources.Overlay overlay : renderer.script().overlays) {
            ResourceLocation texture = renderer.texture(overlay.texture.baseKey);
            if (texture == null || overlay.opacity <= 0) {
                continue;
            }
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            quad(graphics.pose().last().pose(), texture, (width - w) / 2, (height - h) / 2, w, h, 0, 0, 1, 1,
                    1, 1, 1, (float) Math.min(1, overlay.opacity));
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
        }
    }

    private static void quad(Matrix4f matrix, ResourceLocation texture, float x, float y, float w, float h,
                             float u0, float v0, float u1, float v1, float r, float g, float b, float a) {
        RenderSystem.setShader(GameRenderer::getPositionColorTexShader);
        RenderSystem.setShaderTexture(0, texture);
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
        buffer.vertex(matrix, x, y + h, 0).color(r, g, b, a).uv(u0, v1).endVertex();
        buffer.vertex(matrix, x + w, y + h, 0).color(r, g, b, a).uv(u1, v1).endVertex();
        buffer.vertex(matrix, x + w, y, 0).color(r, g, b, a).uv(u1, v0).endVertex();
        buffer.vertex(matrix, x, y, 0).color(r, g, b, a).uv(u0, v0).endVertex();
        BufferUploader.drawWithShader(buffer.end());
    }

    static boolean isScoping(LocalPlayer player) {
        return WeaponClientState.scope(player, 1.0f) > 0 && FiskTagWeaponAnimation.heldWeapon(player) != null;
    }
}
