package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

/**
 * {@code fiskheroes:shadowform} — Toggles living shadow form, granting night vision,
 * shadow particle aura, and smooth timer progression compatible with {@code fiskheroes:cooldown}.
 */
public class ShadowFormModifier extends AbstractCombatModifier {
    public static final String KEY_ACTIVE = "fiskheroes:shadowform";
    public static final String KEY_TIMER = "fiskheroes:shadowform_timer";

    public ShadowFormModifier() {
        super("shadowform");
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        boolean active = data.getBoolean(KEY_ACTIVE);
        data.incrementData(KEY_TIMER, 5, 5, active);

        if (active && entity != null && !entity.level().isClientSide()) {
            entity.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 220, 0, false, false, false));
            if (entity.tickCount % 4 == 0 && entity.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.SMOKE, entity.getX(), entity.getY() + 0.9, entity.getZ(),
                        3, 0.3, 0.4, 0.3, 0.01);
            }
        }
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (!pressed || !matchesKeyBind(entry, keyBindId, "SHADOWFORM")) return;
        float timer = data.getFloat(KEY_TIMER);
        if (timer > 0.0f && timer < 1.0f) return; // original: only once the transition has finished
        boolean next = !data.getBoolean(KEY_ACTIVE);
        data.set(KEY_ACTIVE, next, true);
        CombatHelper.playConfiguredSound(player, entry.getConfig(), next ? "ENABLE" : "DISABLE", 0.9f, 1.0f);
    }
}
