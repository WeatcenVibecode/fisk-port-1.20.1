package com.fiskmods.heroes.client.render;

import com.fiskmods.heroes.client.model.BeamModelDefinition;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.Power;
import com.fiskmods.heroes.common.hero.PowerRegistry;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;
import org.joml.Matrix4f;
import javax.annotation.Nullable;

/**
 * Renders JSON-driven power HUD elements ({@code CIRCLE}, {@code DIAL}, {@code PROGRESS}, {@code CHARGE})
 * declared in {@code data/powers/*.json}.
 */
public final class HeroHudRenderer implements IGuiOverlay {
    public static final HeroHudRenderer INSTANCE = new HeroHudRenderer();

    private HeroHudRenderer() {}

    @Override
    public void render(ForgeGui gui, GuiGraphics graphics, float partialTick, int screenWidth, int screenHeight) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) {
            return;
        }
        Hero hero = HeroHelper.getHero(mc.player);
        if (hero == null) {
            return;
        }

        IHeroData data = HeroDataProvider.get(mc.player).orElse(null);
        if (data == null) {
            return;
        }

        int barY = screenHeight - 54;
        int circleX = screenWidth / 2 + 104;
        int circleY = screenHeight - 24;

        for (ResourceLocation powerId : hero.getPowers()) {
            Power power = PowerRegistry.get(powerId);
            if (power == null) continue;

            for (JsonObject hud : power.getHudElements()) {
                if (!isHudConditionMet(hud, data)) {
                    continue;
                }
                String type = hud.has("type") ? hud.get("type").getAsString() : "";
                String dataKey = hud.has("data") ? hud.get("data").getAsString() : "";
                float value = Math.max(0.0f, Math.min(1.0f, data.getFloat(dataKey)));

                switch (type) {
                    case "PROGRESS", "CHARGE" -> {
                        int x = screenWidth / 2 - 91;
                        renderProgressBar(graphics, hud, value, x, barY, 182, 5);
                        barY -= 8;
                    }
                    case "CIRCLE", "DIAL" -> {
                        int rgb = resolveHudColor(hud.has("color") ? hud.get("color").getAsString() : "0x00ACFF");
                        renderRadialGauge(graphics, circleX, circleY, 10f, 14f, value, rgb);
                        circleX += 34;
                    }
                    default -> {
                        // Unsupported HUD type ignored safely
                    }
                }
            }
        }
    }

    private static boolean isHudConditionMet(JsonObject hud, IHeroData data) {
        if (!hud.has("condition")) {
            return true;
        }
        String condKey = hud.get("condition").getAsString();
        return data.getBoolean(condKey);
    }

    private static void renderProgressBar(GuiGraphics graphics, JsonObject hud, float progress, int x, int y, int width, int height) {
        float clamped = Math.max(0.0F, Math.min(1.0F, progress));
        ResourceLocation texLoc = hud.has("texture") ? resolveBarTexture(hud.get("texture").getAsString()) : null;
        if (texLoc != null && Minecraft.getInstance().getResourceManager().getResource(texLoc).isPresent()) {
            int barW = 81;
            int barH = 5;
            int bx = x + Math.round((width - barW) / 2.0F);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            graphics.blit(texLoc, bx, y, 0.0F, 0.0F, barW, barH, 128, 16);
            int fillW = Math.round(barW * clamped);
            if (fillW > 0) {
                graphics.blit(texLoc, bx, y, 0.0F, 5.0F, fillW, barH, 128, 16);
            }
            RenderSystem.disableBlend();
            return;
        }
        graphics.fill(x - 1, y - 1, x + width + 1, y + height + 1, 0x90000000);
        int fillW = Math.round(width * clamped);
        if (fillW <= 0) {
            return;
        }
        int barColor = 0xFF33CCFF;
        if (hud.has("texture")) {
            String tex = hud.get("texture").getAsString();
            if (tex.contains("cryo")) barColor = 0xFF66E0FF;
            else if (tex.contains("nanite")) barColor = 0xFF00AAFF;
            else if (tex.contains("shadow")) barColor = 0xFF7744CC;
            else if (tex.contains("giant")) barColor = 0xFFFF4444;
            else if (tex.contains("falcon")) barColor = 0xFFFF8800;
            else if (tex.contains("intangibility")) barColor = 0xFFFFFF66;
        }
        graphics.fill(x, y, x + fillW, y + height, barColor);
    }

    public static void renderRadialGauge(GuiGraphics graphics, int cx, int cy, float innerR, float outerR, float progress, int rgb) {
        if (progress <= 0.001f) {
            return;
        }
        RenderSystem.enableBlend();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        Matrix4f mat = graphics.pose().last().pose();
        BufferBuilder buf = Tesselator.getInstance().getBuilder();
        buf.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);

        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        int segments = 32;
        int activeSegs = Math.max(1, Math.round(segments * progress));

        for (int i = 0; i <= activeSegs; i++) {
            double angle = -Math.PI * 0.5 + (2.0 * Math.PI * i / segments);
            float cos = (float) Math.cos(angle);
            float sin = (float) Math.sin(angle);
            buf.vertex(mat, cx + cos * innerR, cy + sin * innerR, 0f).color(r, g, b, 220).endVertex();
            buf.vertex(mat, cx + cos * outerR, cy + sin * outerR, 0f).color(r, g, b, 220).endVertex();
        }
        Tesselator.getInstance().end();
        RenderSystem.disableBlend();
    }

    public static int resolveHudColor(String raw) {
        return switch (raw) {
            case "fiskheroes:charged_beam" -> 0xFF4422;
            case "fiskheroes:gravity_manipulation" -> 0xBB66FF;
            default -> BeamModelDefinition.parseHexColor(raw, 0x00ACFF);
        };
    }

    @Nullable
    public static ResourceLocation resolveBarTexture(@Nullable String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        String normalized;
        if (trimmed.contains(":")) {
            normalized = trimmed;
        } else if (trimmed.contains("/")) {
            normalized = "fiskheroes:" + trimmed;
        } else {
            String filename = trimmed.endsWith(".png") ? trimmed : trimmed + ".png";
            normalized = "fiskheroes:textures/gui/bars/" + filename;
        }
        return ResourceLocation.tryParse(normalized);
    }
}
