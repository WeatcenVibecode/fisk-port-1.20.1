package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.modifier.IHeroModifier;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

/**
 * Shared base class for all Combat, Beams &amp; Summons modifiers.
 */
public abstract class AbstractCombatModifier implements IHeroModifier {
    protected final ResourceLocation id;

    protected AbstractCombatModifier(String path) {
        this.id = ResourceLocation.fromNamespaceAndPath("fiskheroes", path);
    }

    @Override
    public final ResourceLocation getId() {
        return id;
    }

    protected String cooldownKey() {
        return "fiskheroes:cd/" + id.getPath();
    }

    protected int getCooldown(IHeroData data) {
        return Math.max(0, data.getInt(cooldownKey()));
    }

    protected void setCooldown(IHeroData data, int ticks) {
        data.set(cooldownKey(), Math.max(0, ticks), false);
    }

    protected boolean tickCooldown(IHeroData data) {
        int cd = getCooldown(data);
        if (cd > 0) {
            setCooldown(data, cd - 1);
            return true;
        }
        return false;
    }

    protected boolean matchesKeyBind(ModifierEntry entry, String keyBindId, String... defaultKeys) {
        JsonObject cfg = entry.getConfig();
        if (cfg.has("key") && cfg.get("key").isJsonPrimitive()) {
            if (keyBindId.equals(cfg.get("key").getAsString())) {
                return true;
            }
        }
        for (String def : defaultKeys) {
            if (def.equals(keyBindId)) {
                return true;
            }
        }
        return false;
    }

    protected static void updateAimTimers(IHeroData data, boolean aiming) {
        data.incrementData("fiskheroes:aiming_timer", 4, 4, aiming);
        data.incrementData("fiskheroes:aimed_timer", 4, 2, aiming && data.getFloat("fiskheroes:aiming_timer") >= 1.0f);
    }
}
