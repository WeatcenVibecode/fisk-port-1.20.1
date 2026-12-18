package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * {@code fiskheroes:blade} — Toggles wrist/energy/ice blade deployment and animates {@code fiskheroes:blade_timer}.
 */
public class BladeModifier extends AbstractCombatModifier {
    public static final String KEY_BLADE = "fiskheroes:blade";
    public static final String KEY_BLADE_TIMER = "fiskheroes:blade_timer";

    public BladeModifier() {
        super("blade");
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        data.incrementData(KEY_BLADE_TIMER, 4, 4, data.getBoolean(KEY_BLADE));
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (!pressed || !matchesKeyBind(entry, keyBindId, "BLADE")) return;
        boolean next = !data.getBoolean(KEY_BLADE);
        data.set(KEY_BLADE, next, true);
        CombatHelper.playConfiguredSound(player, entry.getConfig(), next ? "ENABLE" : "DISABLE", 0.9f, 1.0f);
    }
}
