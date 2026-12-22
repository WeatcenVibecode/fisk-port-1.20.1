package com.fiskmods.heroes.client;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.client.render.ClientRenderEntityBridge;
import com.fiskmods.heroes.client.pack.HeroRenderer;
import com.fiskmods.heroes.client.pack.HeroRendererRegistry;
import com.fiskmods.heroes.client.pack.RenderScriptObjects;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.speed.SpeedBars;
import com.fiskmods.heroes.common.speed.Velocity9;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/** Original {@code HudElementSpeedBars}: the chosen speed as a row of bars, with the speed made good under it. */
@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class SpeedHud {
    private static final ResourceLocation ICONS = new ResourceLocation("fiskheroes", "textures/gui/icons.png");
    private static final int PER_ROW = 10;

    private SpeedHud() {}

    @SubscribeEvent
    public static void register(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("speed_bars", (gui, graphics, partialTick, width, height) ->
                render(graphics, width, height, partialTick));
    }

    private static void render(GuiGraphics graphics, int width, int height, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.options.hideGui) {
            return;
        }
        IHeroData data = HeroDataProvider.get(player).orElse(null);
        boolean drink = player.hasEffect(Velocity9.EFFECT.get());
        if (data == null || !drink && !data.getBoolean("fiskheroes:speeding")) {
            return;
        }
        List<SpeedBars.Bar> bars = SpeedBars.list(player);
        if (bars.isEmpty()) {
            return;
        }
        int chosen = data.getBoolean("fiskheroes:speeding") ? data.getInt("fiskheroes:speed") : bars.size();
        chosen = Math.max(1, Math.min(bars.size(), chosen));
        int rows = (bars.size() + PER_ROW - 1) / PER_ROW;
        int left = width - 4 - (PER_ROW * 4 + 3);
        int top = height - 24 - rows * 4;
        int trail = trailColor(player, data, partialTick);
        for (int i = 0; i < bars.size(); i++) {
            int x = left + (i % PER_ROW) * 4;
            int y = top + (i / PER_ROW) * 4;
            if (i % PER_ROW == 0) {
                box(graphics, x, y - 1, 3 + Math.min(bars.size() - i, PER_ROW) * 4 - 4);
            }
            int color = bars.get(i).color < 0 ? trail : bars.get(i).color;
            boolean filled = i < chosen;
            float contrast = filled ? 0.3f : 0.4f;
            float light = filled ? 1.0f : 0.25f;
            bar(graphics, x + 1, y, color, contrast, light, 91);
            bar(graphics, x + 1, y, color, 0.0f, light, 94);
            bar(graphics, x + 1, y, color, -contrast, light, 97);
        }
        graphics.setColor(1.0f, 1.0f, 1.0f, 1.0f);
        String number = String.valueOf(chosen);
        graphics.drawString(mc.font, number, left - 6 - mc.font.width(number), top + rows * 2 - 4, -1);

        double moved = player.position().subtract(player.xo, player.yo, player.zo).length();
        int kmph = (int) Math.round(moved * 20.0 * 3.6);
        String text = kmph + " km/h";
        float topSpeed = Math.max(20.0f, chosen * 50.0f);
        int length = Math.min((int) (100.0f * kmph / topSpeed), 100);
        graphics.drawString(mc.font, text, width - 4 - mc.font.width(text), height - 20, -1);
        graphics.fill(width - 4 - length + 1, height - 9, width - 3, height - 7, shade(trail, 0.25f));
        graphics.fill(width - 4 - length, height - 10, width - 4, height - 8, shade(trail, 1.0f));
    }

    private static int shade(int color, float factor) {
        int r = (int) ((color >> 16 & 0xFF) * factor);
        int g = (int) ((color >> 8 & 0xFF) * factor);
        int b = (int) ((color & 0xFF) * factor);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    private static void box(GuiGraphics graphics, int x, int y, int width) {
        graphics.setColor(1.0f, 1.0f, 1.0f, 1.0f);
        graphics.blit(ICONS, x, y, 88, 252, 1, 4);
        graphics.blit(ICONS, x + 1, y, width, 4, 89.0f, 252.0f, 1, 4, 256, 256);
        graphics.blit(ICONS, x + width + 1, y, 90, 252, 1, 4);
    }

    private static void bar(GuiGraphics graphics, int x, int y, int color, float offset, float light, int u) {
        graphics.setColor(Math.max(0.0f, ((color >> 16 & 0xFF) / 255.0f + offset) * light),
                Math.max(0.0f, ((color >> 8 & 0xFF) / 255.0f + offset) * light),
                Math.max(0.0f, ((color & 0xFF) / 255.0f + offset) * light), 1.0f);
        graphics.blit(ICONS, x, y, u, 254, 3, 2);
    }

    /** The colour of the lightning the suit trails; white for the drink alone. */
    private static int trailColor(LocalPlayer player, IHeroData data, float partialTick) {
        Hero hero = HeroHelper.getHero(player);
        HeroRenderer renderer = hero != null ? HeroRendererRegistry.get(hero.getId()) : null;
        if (renderer != null) {
            RenderScriptObjects.RenderProperty trail = renderer.findProperty("fiskheroes:trail");
            if (trail != null && trail.trail != null && trail.trail.definition != null
                    && trail.isConditionMet(ClientRenderEntityBridge.createRenderProxy(player, data, partialTick))) {
                return trail.trail.definition.getLightningColor() & 0xFFFFFF;
            }
        }
        return 0xFFFFFF;
    }
}
