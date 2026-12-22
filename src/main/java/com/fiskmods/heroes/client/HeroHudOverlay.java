package com.fiskmods.heroes.client;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.HeroEntityProxy;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.KeyBindDef;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class HeroHudOverlay {
    private HeroHudOverlay() {}

    @SubscribeEvent
    public static void onRegisterGuiOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("spell_sequence", (gui, guiGraphics, partialTick, screenWidth, screenHeight) ->
                com.fiskmods.heroes.client.spell.SpellClient.renderSequence(guiGraphics, screenWidth, screenHeight));
        event.registerAboveAll("hero_hud", (gui, guiGraphics, partialTick, screenWidth, screenHeight) ->
                render(guiGraphics, screenWidth, screenHeight));
    }

    private static void render(GuiGraphics graphics, int screenWidth, int screenHeight) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;

        Hero hero = HeroHelper.getHero(mc.player);
        if (hero == null) return;

        HeroDataProvider.get(mc.player).ifPresent(data -> {
            HeroEntityProxy proxy = HeroHelper.createProxy(mc.player, data);
            int tier = hero.resolveTier(proxy);
            String heroName = I18n.get(hero.getName());

            StringBuilder status = new StringBuilder();
            if (data.getBoolean("fiskheroes:flying")) status.append("FLY ");
            if (data.getBoolean("fiskheroes:speeding")) status.append("SPD:").append(data.getInt("fiskheroes:speed")).append(' ');
            if (data.getBoolean("fiskheroes:dyn/nanites")) status.append("NANITES ");
            if (data.getBoolean("fiskheroes:invisible")) status.append("INVIS ");

            List<String> lines = new ArrayList<>();
            for (KeyBindDef def : hero.getKeyBinds()) {
                if (!hero.isKeyBindEnabled(proxy, def.id())) continue;
                int slotIdx = def.slot() - 1;
                String keyLabel;
                if (slotIdx >= 0 && slotIdx < ClientKeyBindings.ABILITY_KEYS.length) {
                    KeyMapping mapping = ClientKeyBindings.ABILITY_KEYS[slotIdx];
                    keyLabel = mapping.isUnbound()
                            ? I18n.get(mapping.getName()) + ": " + mapping.getTranslatedKeyMessage().getString()
                            : mapping.getTranslatedKeyMessage().getString();
                } else if (def.slot() == ClientKeyBindings.AIM_SLOT) {
                    // Original key slot -1: the attack button aims (the aim key works too)
                    keyLabel = Minecraft.getInstance().options.keyAttack.getTranslatedKeyMessage().getString();
                } else {
                    keyLabel = String.valueOf(def.slot());
                }
                lines.add("[" + keyLabel + "] " + I18n.get(def.translationKey()));
            }

            if (hero.getHasProperty() != null && hero.getHasProperty().test(proxy, "MASK_TOGGLE")) {
                KeyMapping maskKey = ClientKeyBindings.MASK_TOGGLE;
                String maskLabel = maskKey.isUnbound()
                        ? I18n.get(maskKey.getName()) + ": " + maskKey.getTranslatedKeyMessage().getString()
                        : maskKey.getTranslatedKeyMessage().getString();
                lines.add("[" + maskLabel + "] " + I18n.get("key.openMask"));
            }

            // Original HudElementKeybinds: the weapon key is listed whenever it has something to do
            LocalPlayer wearer = Minecraft.getInstance().player;
            if (wearer != null && com.fiskmods.heroes.common.hero.SuitWeapons.canEquip(wearer, hero)) {
                lines.add("[" + ClientKeyBindings.EQUIP_ITEM.getTranslatedKeyMessage().getString() + "] "
                        + I18n.get("key.equipItem"));
            }

            lines = dedupeLines(lines);

            int x = 8;
            int y = 8;
            int totalRows = 1 + (status.length() > 0 ? 1 : 0) + lines.size();
            graphics.fill(x - 3, y - 3, x + 175, y + 4 + totalRows * 10, 0x70000000);
            graphics.drawString(mc.font, heroName + " [T" + tier + "]", x, y, 0xFFD700);
            y += 11;

            if (status.length() > 0) {
                graphics.drawString(mc.font, status.toString().trim(), x, y, 0x55FFFF);
                y += 10;
            }

            for (String line : lines) {
                graphics.drawString(mc.font, line, x, y, 0xFFFFFF);
                y += 10;
            }
        });
    }

    /**
     * Keybinds that share a slot AND a label (e.g. Mysterio's {@code AIM} + {@code ENERGY_PROJECTION}, both
     * "Energy Projection" on slot 2, which is one key press) are listed once.
     */
    static List<String> dedupeLines(List<String> lines) {
        return new ArrayList<>(new java.util.LinkedHashSet<>(lines));
    }
}
