package com.fiskmods.heroes.client;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.HeroEntityProxy;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.KeyBindDef;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class HeroHudOverlay {
    private HeroHudOverlay() {}

    @SubscribeEvent
    public static void onRegisterGuiOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("hero_hud", (gui, guiGraphics, partialTick, screenWidth, screenHeight) ->
                render(guiGraphics));
    }

    private static void render(GuiGraphics graphics) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;

        Hero hero = HeroHelper.getHero(mc.player);
        if (hero == null) return;

        HeroDataProvider.get(mc.player).ifPresent(data -> {
            HeroEntityProxy proxy = HeroHelper.createProxy(mc.player, data);
            int tier = hero.resolveTier(proxy);
            String heroName = I18n.get(hero.getName());

            int x = 8;
            int y = 8;
            graphics.fill(x - 3, y - 3, x + 165, y + 18 + hero.getKeyBinds().size() * 10, 0x70000000);
            graphics.drawString(mc.font, heroName + " [T" + tier + "]", x, y, 0xFFD700);
            y += 11;

            StringBuilder status = new StringBuilder();
            if (data.getBoolean("fiskheroes:flying")) status.append("FLY ");
            if (data.getBoolean("fiskheroes:speeding")) status.append("SPD:").append(data.getInt("fiskheroes:speed")).append(' ');
            if (data.getBoolean("fiskheroes:dyn/nanites")) status.append("NANITES ");
            if (data.getBoolean("fiskheroes:invisible")) status.append("INVIS ");
            if (status.length() > 0) {
                graphics.drawString(mc.font, status.toString().trim(), x, y, 0x55FFFF);
                y += 10;
            }

            for (KeyBindDef def : hero.getKeyBinds()) {
                if (!hero.isKeyBindEnabled(proxy, def.id())) continue;
                int slotIdx = def.slot() - 1;
                String keyName = (slotIdx >= 0 && slotIdx < ClientKeyBindings.ABILITY_KEYS.length)
                        ? ClientKeyBindings.ABILITY_KEYS[slotIdx].getTranslatedKeyMessage().getString()
                        : String.valueOf(def.slot());
                graphics.drawString(mc.font, "[" + keyName + "] " + I18n.get(def.translationKey()), x, y, 0xFFFFFF);
                y += 10;
            }
        });
    }
}
