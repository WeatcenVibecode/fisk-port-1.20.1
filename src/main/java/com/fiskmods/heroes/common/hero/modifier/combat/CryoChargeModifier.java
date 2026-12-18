package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * {@code fiskheroes:cryo_charge} — Builds cryogenic charge in {@code fiskheroes:cryo_charge}
 * while {@code CHARGE_ICE} is held, fueling ice blade activation and frost melee hits.
 */
public class CryoChargeModifier extends AbstractCombatModifier {
    public static final String KEY_CRYO_CHARGE = "fiskheroes:cryo_charge";
    public static final String KEY_CHARGING = "fiskheroes:cryo_charging";

    public CryoChargeModifier() {
        super("cryo_charge");
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        boolean charging = data.getBoolean(KEY_CHARGING);
        if (charging) {
            data.incrementData(KEY_CRYO_CHARGE, 20, 20, true);
        } else {
            float current = data.getFloat(KEY_CRYO_CHARGE);
            if (current > 0.0f && !data.getBoolean("fiskheroes:blade")) {
                data.set(KEY_CRYO_CHARGE, Math.max(0.0f, current - 0.002f), false);
            }
        }
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (!matchesKeyBind(entry, keyBindId, "CHARGE_ICE")) return;
        data.set(KEY_CHARGING, pressed, false);
        if (pressed) {
            CombatHelper.playConfiguredSound(player, entry.getConfig(), "CHARGE", 0.9f, 1.0f);
        }
    }
}
