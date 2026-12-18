package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * {@code fiskheroes:archery} — Manages quiver arrow slot cycling and horizontal bow stance.
 */
public class ArcheryModifier extends AbstractCombatModifier {
    public static final String KEY_HORIZONTAL_BOW = "fiskheroes:horizontal_bow";
    public static final String KEY_QUIVER_SLOT = "fiskheroes:quiver_slot";
    public static final String KEY_EQUIPPED_QUIVER = "fiskheroes:equipped_quiver";
    public static final int DEFAULT_QUIVER_SLOTS = 5;

    public ArcheryModifier() {
        super("archery");
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        int slot = data.getInt(KEY_QUIVER_SLOT);
        if (slot < 0 || slot >= DEFAULT_QUIVER_SLOTS) {
            data.set(KEY_QUIVER_SLOT, Math.floorMod(slot, DEFAULT_QUIVER_SLOTS), false);
        }
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (!pressed) return;
        if ("HORIZONTAL_BOW".equals(keyBindId)) {
            data.set(KEY_HORIZONTAL_BOW, !data.getBoolean(KEY_HORIZONTAL_BOW), true);
        } else if ("QUIVER_CYCLE".equals(keyBindId)) {
            int next = (data.getInt(KEY_QUIVER_SLOT) + 1) % DEFAULT_QUIVER_SLOTS;
            data.set(KEY_QUIVER_SLOT, next, true);
            CombatHelper.playSound(player, "fiskheroes:quiver_cycle", 0.7f, 1.0f);
        }
    }
}
