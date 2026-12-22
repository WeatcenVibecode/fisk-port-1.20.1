package com.fiskmods.heroes.client.spell;

import com.fiskmods.heroes.client.ClientKeyBindings;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.HeroEntityProxy;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.KeyBindDef;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.modifier.combat.ShieldModifier;
import com.fiskmods.heroes.common.network.ModNetwork;
import com.fiskmods.heroes.common.network.SpellCastPacket;
import com.fiskmods.heroes.common.spell.Spells;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import javax.annotation.Nullable;

/**
 * Opens the spell wheel and runs the key sequence of the chosen spell (original {@code KeyPressSpellMenu} and
 * {@code HudElementSpellSequence}).
 */
public final class SpellClient {
    private static boolean menuKeyHeld;
    @Nullable
    private static Spells.Spell casting;
    private static int index;
    private static int timeout;
    private static final boolean[] PRESSED = new boolean[4];

    private SpellClient() {}

    public static void reset() {
        menuKeyHeld = false;
        if (casting != null) {
            casting = null;
            if (Minecraft.getInstance().getConnection() != null) {
                ModNetwork.sendToServer(new SpellCastPacket(0.0f, ""));
            }
        }
    }

    public static boolean isCasting() {
        return casting != null;
    }

    public static void tick(Minecraft mc, Hero hero, HeroEntityProxy proxy, IHeroData data) {
        KeyMapping menuKey = menuKey(hero, proxy);
        boolean held = menuKey != null && menuKey.isDown();
        if (held && !menuKeyHeld && mc.screen == null) {
            ModifierEntry entry = Spells.entry(mc.player, data);
            if (entry != null) {
                mc.setScreen(new SpellMenuScreen(menuKey, Spells.list(entry)));
            }
        }
        menuKeyHeld = held;
        if (casting == null) {
            return;
        }
        if (++timeout > 100 || !mc.player.isAlive() || data.getBoolean(ShieldModifier.KEY_BLOCKING)) {
            reset();
            return;
        }
        KeyMapping[] keys = keys(mc);
        String sequence = casting.sequence();
        for (int i = 0; i < keys.length && casting != null; i++) {
            boolean down = keys[i].isDown();
            if (down && !PRESSED[i]) {
                timeout = 0;
                if (keyIndex(sequence.charAt(index)) != i) {
                    finish("?");
                } else if (++index >= sequence.length()) {
                    finish(casting.type().id());
                } else {
                    ModNetwork.sendToServer(new SpellCastPacket((float) index / sequence.length(), ""));
                }
            }
            PRESSED[i] = down;
        }
    }

    static void start(Spells.Spell spell) {
        if (spell.sequence().isEmpty()) {
            ModNetwork.sendToServer(new SpellCastPacket(0.0f, spell.type().id()));
            return;
        }
        casting = spell;
        index = 0;
        timeout = 0;
        KeyMapping[] keys = keys(Minecraft.getInstance());
        for (int i = 0; i < keys.length; i++) {
            PRESSED[i] = keys[i].isDown();
        }
    }

    private static void finish(String result) {
        casting = null;
        ModNetwork.sendToServer(new SpellCastPacket(0.0f, result));
    }

    private static KeyMapping[] keys(Minecraft mc) {
        return new KeyMapping[]{mc.options.keyUp, mc.options.keyLeft, mc.options.keyDown, mc.options.keyRight};
    }

    private static int keyIndex(char c) {
        return "wasd".indexOf(Character.toLowerCase(c));
    }

    @Nullable
    private static KeyMapping menuKey(Hero hero, HeroEntityProxy proxy) {
        for (KeyBindDef def : hero.getKeyBinds()) {
            if ("SPELL_MENU".equals(def.id()) && hero.isKeyBindEnabled(proxy, def.id())
                    && def.slot() >= 1 && def.slot() <= ClientKeyBindings.ABILITY_KEYS.length) {
                return ClientKeyBindings.ABILITY_KEYS[def.slot() - 1];
            }
        }
        return null;
    }

    /** The line of keys above the crosshair: done keys dark grey, the next one in the suit's colour. */
    public static void renderSequence(GuiGraphics graphics, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        Spells.Spell spell = casting;
        if (spell == null || mc.player == null) {
            return;
        }
        int color = SpellColors.of(mc.player, p -> p.colorGeneric, 0xFFFFFF);
        KeyMapping[] keys = keys(mc);
        String sequence = spell.sequence();
        String[] names = new String[sequence.length()];
        String plain = "";
        for (int i = 0; i < names.length; i++) {
            int key = keyIndex(sequence.charAt(i));
            names[i] = key < 0 ? "?" : keys[key].getTranslatedKeyMessage().getString();
            plain += (i > 0 ? " > " : "") + names[i];
        }
        int x = width / 2 - mc.font.width(plain) / 2;
        int y = height / 2 - 20;
        graphics.fill(x - 2, y - 2, x + mc.font.width(plain) + 2, y + mc.font.lineHeight + 2, 0x33000000);
        graphics.drawString(mc.font, plain, x + 1, y, 0xFF000000, false);
        graphics.drawString(mc.font, plain, x - 1, y, 0xFF000000, false);
        graphics.drawString(mc.font, plain, x, y + 1, 0xFF000000, false);
        graphics.drawString(mc.font, plain, x, y - 1, 0xFF000000, false);
        for (int i = 0; i < names.length; i++) {
            String part = (i > 0 ? " > " : "");
            graphics.drawString(mc.font, part, x, y, 0xFFFFFFFF, false);
            x += mc.font.width(part);
            int shade = i == index ? color : i < index ? 0x555555 : 0xFFFFFF;
            graphics.drawString(mc.font, names[i], x, y, 0xFF000000 | shade, false);
            x += mc.font.width(names[i]);
        }
    }
}
