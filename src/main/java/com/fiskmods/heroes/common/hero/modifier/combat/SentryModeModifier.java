package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * {@code fiskheroes:sentry_mode} — Toggles autonomous Iron Man suit sentry mode,
 * delegating entity spawning to {@link CombatEntityHooks.SummonHandler} when present
 * or firing defensive repulsor pulses while active.
 */
public class SentryModeModifier extends AbstractCombatModifier {
    public static final String KEY_ACTIVE = "fiskheroes:sentry_mode";
    public static final String KEY_TIMER = "fiskheroes:sentry_mode_timer";

    public SentryModeModifier() {
        super("sentry_mode");
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        boolean active = data.getBoolean(KEY_ACTIVE);
        data.incrementData(KEY_TIMER, 10, 10, active);

        if (!active || entity == null || entity.level().isClientSide() || entity.tickCount % 25 != 0) return;

        // If no external sentry summon entity is handling combat, provide defensive targeting pulse
        if (CombatEntityHooks.getSummonHandler() == null) {
            AABB area = entity.getBoundingBox().inflate(12.0);
            List<Mob> hostiles = entity.level().getEntitiesOfClass(Mob.class, area,
                    m -> m.isAlive() && m.getTarget() == entity);
            if (!hostiles.isEmpty()) {
                Mob target = hostiles.get(0);
                CombatHelper.applyDamageProfile(entity, target, null, 6.0f, 1.0f,
                        target.position().subtract(entity.position()), 0.4f);
            }
        }
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (!pressed || !matchesKeyBind(entry, keyBindId, "SENTRY_MODE")) return;
        boolean next = !data.getBoolean(KEY_ACTIVE);
        data.set(KEY_ACTIVE, next, true);
        CombatHelper.playConfiguredSound(player, entry.getConfig(), next ? "OPEN" : "CLOSE", 0.9f, 1.0f);

        CombatEntityHooks.SummonHandler summon = CombatEntityHooks.getSummonHandler();
        if (summon != null) {
            summon.handleSummon(player, id, next ? "OPEN" : "CLOSE", entry.getConfig(), player.position());
        }
    }
}
