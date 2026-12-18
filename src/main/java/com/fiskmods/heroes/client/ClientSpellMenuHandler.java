package com.fiskmods.heroes.client;

import com.fiskmods.heroes.common.data.HeroEntityProxy;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.KeyBindDef;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.Power;
import com.fiskmods.heroes.common.hero.PowerRegistry;
import com.fiskmods.heroes.common.hero.modifier.combat.CombatHelper;
import com.fiskmods.heroes.common.network.ModNetwork;
import com.fiskmods.heroes.common.network.SpellCastPacket;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.fiskmods.heroes.common.hero.modifier.combat.SpellcastingModifier;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Captures client-side WASD spell sequences while holding the {@code SPELL_MENU} ability key
 * (e.g. Mysterio {@code B + WASD} and Doctor Strange {@code B + WASD}) and submits them to the server.
 */
public final class ClientSpellMenuHandler {
    public record SpellInfo(String id, String sequence, int cooldownTicks) {}

    private static final StringBuilder SEQUENCE = new StringBuilder();
    private static boolean menuOpen = false;
    private static boolean prevW = false;
    private static boolean prevA = false;
    private static boolean prevS = false;
    private static boolean prevD = false;

    private ClientSpellMenuHandler() {}

    public static boolean isMenuOpen() {
        return menuOpen;
    }

    public static boolean isMenuOpen(@Nullable IHeroData data) {
        return menuOpen || (data != null && data.getBoolean(SpellcastingModifier.KEY_MENU));
    }

    public static String getCurrentSequence() {
        return SEQUENCE.toString();
    }

    public static void reset() {
        menuOpen = false;
        SEQUENCE.setLength(0);
        prevW = prevA = prevS = prevD = false;
    }

    public static void tick(Minecraft mc, Hero hero, HeroEntityProxy proxy, IHeroData data) {
        int spellSlot = findSpellMenuSlot(hero, proxy);
        if (spellSlot < 1 || spellSlot > ClientKeyBindings.ABILITY_KEYS.length) {
            if (menuOpen) {
                submitAndClose();
            }
            return;
        }

        boolean held = ClientKeyBindings.ABILITY_KEYS[spellSlot - 1].isDown();
        if (!held) {
            if (menuOpen) {
                submitAndClose();
            }
            return;
        }

        if (!menuOpen) {
            menuOpen = true;
            SEQUENCE.setLength(0);
            prevW = mc.options.keyUp.isDown();
            prevA = mc.options.keyLeft.isDown();
            prevS = mc.options.keyDown.isDown();
            prevD = mc.options.keyRight.isDown();
            return;
        }

        boolean curW = mc.options.keyUp.isDown();
        boolean curA = mc.options.keyLeft.isDown();
        boolean curS = mc.options.keyDown.isDown();
        boolean curD = mc.options.keyRight.isDown();

        if (curW && !prevW) appendChar('w');
        if (curA && !prevA) appendChar('a');
        if (curS && !prevS) appendChar('s');
        if (curD && !prevD) appendChar('d');

        prevW = curW;
        prevA = curA;
        prevS = curS;
        prevD = curD;

        String typed = SEQUENCE.toString();
        if (!typed.isEmpty()) {
            for (SpellInfo spell : getHeroSpells(hero)) {
                if (!spell.sequence().isEmpty() && spell.sequence().equalsIgnoreCase(typed)) {
                    ModNetwork.sendToServer(new SpellCastPacket(typed));
                    SEQUENCE.setLength(0);
                    break;
                }
            }
        }
    }

    private static void appendChar(char ch) {
        if (SEQUENCE.length() < 16) {
            SEQUENCE.append(ch);
        }
    }

    private static void submitAndClose() {
        if (SEQUENCE.length() > 0) {
            ModNetwork.sendToServer(new SpellCastPacket(SEQUENCE.toString()));
        }
        reset();
    }

    private static int findSpellMenuSlot(Hero hero, HeroEntityProxy proxy) {
        for (KeyBindDef def : hero.getKeyBinds()) {
            if ("SPELL_MENU".equals(def.id()) && hero.isKeyBindEnabled(proxy, def.id())) {
                return def.slot();
            }
        }
        return -1;
    }

    public static List<SpellInfo> getHeroSpells(Hero hero) {
        if (hero == null) return Collections.emptyList();
        List<SpellInfo> list = new ArrayList<>();
        for (ResourceLocation powerId : hero.getPowers()) {
            Power power = PowerRegistry.get(powerId);
            if (power == null) continue;
            for (ModifierEntry entry : power.getModifiers()) {
                if (!"fiskheroes:spellcasting".equals(entry.name())) continue;
                JsonObject spells = CombatHelper.getObject(entry.getConfig(), "spells");
                if (spells == null) continue;
                for (Map.Entry<String, JsonElement> e : spells.entrySet()) {
                    if (!e.getValue().isJsonObject()) continue;
                    JsonObject obj = e.getValue().getAsJsonObject();
                    String seq = CombatHelper.getString(obj, "sequence", "");
                    int cd = CombatHelper.getInt(obj, "cooldown", 40);
                    list.add(new SpellInfo(e.getKey(), seq, cd));
                }
            }
        }
        return list;
    }
}
