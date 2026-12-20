package com.fiskmods.heroes.client;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.HeroEntityProxy;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.KeyBindDef;
import com.fiskmods.heroes.common.hero.modifier.combat.SpellcastingModifier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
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
                    KeyMapping aim = ClientKeyBindings.ABILITY_AIM;
                    keyLabel = aim.isUnbound()
                            ? I18n.get(aim.getName()) + ": " + aim.getTranslatedKeyMessage().getString()
                            : aim.getTranslatedKeyMessage().getString();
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

            if (ClientSpellMenuHandler.isMenuOpen(data)) {
                List<ClientSpellMenuHandler.SpellInfo> spells = ClientSpellMenuHandler.getHeroSpells(hero);
                if (!spells.isEmpty()) {
                    String typed = ClientSpellMenuHandler.getCurrentSequence();
                    int boxW = 220;
                    int boxH = 22 + spells.size() * 11;
                    int bx = (screenWidth - boxW) / 2;
                    int by = screenHeight / 2 + 26;
                    graphics.fill(bx - 1, by - 1, bx + boxW + 1, by, 0xFF66FF47);
                    graphics.fill(bx - 1, by + boxH, bx + boxW + 1, by + boxH + 1, 0xFF66FF47);
                    graphics.fill(bx - 1, by, bx, by + boxH, 0xFF66FF47);
                    graphics.fill(bx + boxW, by, bx + boxW + 1, by + boxH, 0xFF66FF47);
                    graphics.fill(bx, by, bx + boxW, by + boxH, 0xB0000000);
                    String header = "Spell Menu \u2014 WASD: [" + (typed.isEmpty() ? "..." : typed.toUpperCase(Locale.ROOT)) + "]";
                    graphics.drawString(mc.font, header, bx + 6, by + 5, 0x66FF47);
                    int sy = by + 17;
                    for (ClientSpellMenuHandler.SpellInfo spell : spells) {
                        String shortName = spell.id().contains(":") ? spell.id().substring(spell.id().indexOf(':') + 1) : spell.id();
                        int cd = data.getInt(SpellcastingModifier.spellCooldownKey(spell.id()));
                        boolean matchesPrefix = !typed.isEmpty() && spell.sequence().toLowerCase(Locale.ROOT).startsWith(typed.toLowerCase(Locale.ROOT));
                        int color = cd > 0 ? 0xFF6666 : (matchesPrefix ? 0x66FF47 : 0xE5E7EB);
                        String text = shortName + " [" + spell.sequence().toUpperCase(Locale.ROOT) + "]"
                                + (cd > 0 ? " (" + ((cd + 19) / 20) + "s)" : "");
                        graphics.drawString(mc.font, text, bx + 6, sy, color);
                        sy += 11;
                    }
                }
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
