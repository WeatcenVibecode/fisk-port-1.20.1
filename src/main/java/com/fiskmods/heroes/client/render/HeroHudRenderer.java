package com.fiskmods.heroes.client.render;

import com.fiskmods.heroes.client.pack.RenderScriptObjects;
import com.fiskmods.heroes.client.pack.HeroRendererRegistry;
import com.fiskmods.heroes.client.pack.HeroRenderer;
import net.minecraft.util.Mth;
import java.util.Map;
import java.util.IdentityHashMap;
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
                String type = hud.has("type") ? hud.get("type").getAsString() : "";
                if ("DIAL".equals(type)) {
                    renderDial(graphics, hud, hero, data, screenWidth, screenHeight); // fades out on its own
                    continue;
                }
                if (!isHudConditionMet(hud, data)) {
                    continue;
                }
                String dataKey = hud.has("data") ? hud.get("data").getAsString() : "";
                float value = Math.max(0.0f, Math.min(1.0f, data.getFloat(dataKey)));

                switch (type) {
                    case "PROGRESS", "CHARGE" -> {
                        int x = screenWidth / 2 - 91;
                        renderProgressBar(graphics, hud, value, x, barY, 182, 5);
                        barY -= 8;
                    }
                    case "CIRCLE" -> {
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

    /** Fade and smoothed value of one dial, stepped once a tick like the original {@code PowerHud}. */
    private static final class Dial {
        private int tick;
        private float fade, prevFade, value, prevValue;
    }

    private static final Map<JsonObject, Dial> DIALS = new IdentityHashMap<>();

    /**
     * Original {@code HudElementPowerDial}: a ring around the crosshair with a gap at the bottom, filled clockwise from the
     * top for positive values and anticlockwise for negative ones.
     */
    private static void renderDial(GuiGraphics graphics, JsonObject hud, Hero hero, IHeroData data, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        Dial dial = DIALS.computeIfAbsent(hud, key -> new Dial());
        if (dial.tick != mc.player.tickCount) {
            dial.tick = mc.player.tickCount;
            dial.prevFade = dial.fade;
            dial.prevValue = dial.value;
            dial.fade = Mth.clamp(dial.fade + (isHudConditionMet(hud, data) ? 0.2f : -0.2f), 0.0f, 1.0f);
            float target = data.getFloat(hud.has("data") ? hud.get("data").getAsString() : "");
            dial.value += (target - dial.value) / 3.0f;
            if (Math.abs(dial.value) < 0.001f) {
                dial.value = 0.0f;
            }
        }
        float alpha = Mth.lerp(mc.getFrameTime(), dial.prevFade, dial.fade);
        if (alpha <= 0.0f) {
            return;
        }
        float value = Mth.lerp(mc.getFrameTime(), dial.prevValue, dial.value);
        int rgb = dialColor(hud.has("color") ? hud.get("color").getAsString() : "", hero);

        float max = 120.0f;
        float angle = Math.abs(max * value);
        float start = Math.min(max * value, 0.0f) - 90.0f;
        float x = width / 2;
        float y = height / 2;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        Matrix4f mat = graphics.pose().last().pose();
        BufferBuilder buf = Tesselator.getInstance().getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        arc(buf, mat, x, y, start, angle, rgb, alpha * 0.7f);
        arc(buf, mat, x, y, start + angle, 360.0f - angle, 0, alpha * 0.1f);
        float pointer = -90.0f + max * value;
        dialVertex(buf, mat, x, y, pointer + 2.0f, 15.0f, 0, alpha * 0.5f);
        dialVertex(buf, mat, x, y, pointer + 2.0f, 31.0f, 0, alpha * 0.5f);
        dialVertex(buf, mat, x, y, pointer - 2.0f, 31.0f, 0, alpha * 0.5f);
        dialVertex(buf, mat, x, y, pointer - 2.0f, 15.0f, 0, alpha * 0.5f);
        Tesselator.getInstance().end();
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static void arc(BufferBuilder buf, Matrix4f mat, float x, float y, float start, float angle, int rgb, float alpha) {
        for (float f = angle; f > 0.0f; f--) {
            float a = start + f;
            if (a > 30.0f && a < 150.0f) {
                continue; // the gap at the bottom
            }
            dialVertex(buf, mat, x, y, a, 15.0f, rgb, alpha);
            dialVertex(buf, mat, x, y, a, 30.0f, rgb, alpha);
            dialVertex(buf, mat, x, y, a - 1.0f, 30.0f, rgb, alpha);
            dialVertex(buf, mat, x, y, a - 1.0f, 15.0f, rgb, alpha);
        }
    }

    private static void dialVertex(BufferBuilder buf, Matrix4f mat, float x, float y, float degrees, float radius,
                                   int rgb, float alpha) {
        double a = Math.toRadians(degrees);
        buf.vertex(mat, x + (float) Math.cos(a) * radius, y + (float) Math.sin(a) * radius, 0.0f)
                .color((rgb >> 16 & 0xFF) / 255.0f, (rgb >> 8 & 0xFF) / 255.0f, (rgb & 0xFF) / 255.0f, alpha)
                .endVertex();
    }

    /** A dial's colour is a hex string or the renderer property that holds it. */
    private static int dialColor(String raw, Hero hero) {
        if (raw.startsWith("fiskheroes:")) {
            HeroRenderer renderer = HeroRendererRegistry.get(hero.getId());
            if (renderer != null) {
                for (RenderScriptObjects.RenderProperty property : renderer.getBoundProperties()) {
                    if (raw.equals(property.type)) {
                        return property.color.rgb;
                    }
                }
            }
            return 0xFF0000;
        }
        return BeamModelDefinition.parseHexColor(raw, 0xFF0000);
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
