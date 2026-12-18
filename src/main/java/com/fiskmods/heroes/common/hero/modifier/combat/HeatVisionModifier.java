package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * {@code fiskheroes:heat_vision} — Continuous thermal eye-beam toggle.
 */
public class HeatVisionModifier extends AbstractBeamModifier {
    public static final String KEY_ACTIVE = "fiskheroes:heat_vision";
    public static final String KEY_TIMER = "fiskheroes:heat_vision_timer";

    public HeatVisionModifier() {
        super("heat_vision");
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        boolean active = data.getBoolean(KEY_ACTIVE);
        data.incrementData(KEY_TIMER, 4, 4, active);
        if (active) {
            fireBeamTick(entity, entry, data, ParticleTypes.FLAME, true);
        }
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (!pressed || !matchesKeyBind(entry, keyBindId, "HEAT_VISION")) return;
        data.set(KEY_ACTIVE, !data.getBoolean(KEY_ACTIVE), true);
    }

    @Override
    protected float defaultDamage() {
        return 7.0f;
    }
}
