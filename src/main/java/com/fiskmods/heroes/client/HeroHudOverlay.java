package com.fiskmods.heroes.client;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.HeroEntityProxy;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.KeyBindDef;
import net.minecraft.ChatFormatting;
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

    /** The original {@code HudElementKeybinds}: each key the worn suit uses, on its own strip in the top left. */
    private static void render(GuiGraphics graphics, int screenWidth, int screenHeight) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.options.renderDebug) return;

        Hero hero = HeroHelper.getHero(mc.player);
        if (hero == null) return;

        HeroDataProvider.get(mc.player).ifPresent(data -> {
            HeroEntityProxy proxy = HeroHelper.createProxy(mc.player, data);
            boolean poisoned = mc.player.hasEffect(com.fiskmods.heroes.common.bullet.TutridiumPoison.EFFECT.get());
            List<String> lines = new ArrayList<>();

            if (hero.getHasProperty() != null && hero.getHasProperty().test(proxy, "MASK_TOGGLE")) {
                lines.add(line(ClientKeyBindings.MASK_TOGGLE, null, I18n.get("key.openMask"), poisoned));
            }

            // One line a key: of the abilities sharing it, the one it would use now (original KeyBindTranslator)
            for (int slot = 1; slot <= ClientKeyBindings.ABILITY_KEYS.length; slot++) {
                KeyBindDef shown = null;
                for (KeyBindDef def : hero.getKeyBinds()) {
                    if (def.slot() == slot && hero.isKeyBindEnabled(proxy, def.id())) {
                        shown = def;
                    }
                }
                if (shown != null) {
                    lines.add(line(ClientKeyBindings.ABILITY_KEYS[slot - 1], shown.id(), I18n.get(shown.translationKey()),
                            poisoned));
                }
            }

            if (com.fiskmods.heroes.common.hero.SuitWeapons.canEquip(mc.player, hero)) {
                lines.add(line(ClientKeyBindings.EQUIP_ITEM, null, I18n.get("key.equipItem"), poisoned));
            }

            int y = 0;
            for (String text : lines) {
                graphics.fill(18, 18 + y, 18 + mc.font.width(text) + 4, 18 + y + mc.font.lineHeight + 2, 0x4C000000);
                graphics.drawString(mc.font, text, 20, 20 + y, 0xFFFFFF);
                y += mc.font.lineHeight + 2;
            }
        });
    }

    /** {@code KEY - What it does}; held, a key that wants more says what. */
    private static String line(KeyMapping key, String keyBind, String description, boolean disabled) {
        String name = key.isUnbound() ? I18n.get(key.getName()) : key.getTranslatedKeyMessage().getString();
        if (!disabled && key.isDown() && keyBind != null) {
            String more = switch (keyBind) {
                case "SUPER_SPEED", "UTILITY_BELT", "SIZE_MANIPULATION", "GRAVITY_MANIPULATION", "QUIVER_CYCLE" ->
                        I18n.get("key.desc.scroll");
                case "SHIELD_THROW" -> I18n.get("key.desc.lmb");
                case "EARTHQUAKE", "GROUND_SMASH" -> I18n.get("key.desc.rmb");
                default -> null;
            };
            if (more != null) {
                name = name + ChatFormatting.GRAY + " + " + ChatFormatting.YELLOW + more;
            }
        }
        String text = ChatFormatting.YELLOW + name + ChatFormatting.GRAY + " - " + ChatFormatting.RESET + description;
        return disabled ? ChatFormatting.STRIKETHROUGH + ChatFormatting.stripFormatting(text) : text;
    }
}
