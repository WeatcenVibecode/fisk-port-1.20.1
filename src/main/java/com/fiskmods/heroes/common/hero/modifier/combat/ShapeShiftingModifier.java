package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * {@code fiskheroes:shape_shifting} — Captures the looked-at entity's identity for disguise
 * and resets back to normal form on {@code SHAPE_SHIFT_RESET}.
 */
public class ShapeShiftingModifier extends AbstractCombatModifier {
    public static final String KEY_SHIFTED = "fiskheroes:shape_shifted";
    public static final String KEY_TARGET = "fiskheroes:shape_shift_target";

    public ShapeShiftingModifier() {
        super("shape_shifting");
    }

    public boolean shiftToLookTarget(LivingEntity shifter, IHeroData data) {
        CombatHelper.RaycastTarget hit = CombatHelper.raycast(shifter, 24.0, 0.5);
        if (hit.entity() == null) {
            return false;
        }
        ResourceLocation typeId = BuiltInRegistries.ENTITY_TYPE.getKey(hit.entity().getType());
        String identity = hit.entity() instanceof ServerPlayer sp
                ? sp.getGameProfile().getName()
                : (typeId != null ? typeId.toString() : hit.entity().getName().getString());
        data.set(KEY_TARGET, identity, true);
        data.set(KEY_SHIFTED, true, true);
        return true;
    }

    public void resetShape(IHeroData data) {
        data.set(KEY_TARGET, "", true);
        data.set(KEY_SHIFTED, false, true);
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (!pressed) return;
        if ("SHAPE_SHIFT".equals(keyBindId)) {
            shiftToLookTarget(player, data);
        } else if ("SHAPE_SHIFT_RESET".equals(keyBindId) && data.getBoolean(KEY_SHIFTED)) {
            resetShape(data);
        }
    }
}
