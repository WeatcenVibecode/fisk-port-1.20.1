package com.fiskmods.heroes.common.hero.modifier.movement;

import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroAttribute;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/**
 * Slow motion shared by the players around its user. Not in the original, which only slows a multiplayer world when
 * every player uses it: here everyone within {@link #RADIUS} blocks is slowed, unless they are faster than the user.
 */
public final class TimeField {
    /** Set on a player slowed by someone else's field; their client runs as slow as the user's own. */
    public static final String KEY_SLOWED = "fiskheroes:time_slowed";
    public static final double RADIUS = 64.0;

    private TimeField() {
    }

    /**
     * How fast a player currently is: nothing without a speed ability in use, 1 for plain slow motion, and more for a
     * speedster, by the speed level in use (or the highest one, while only perceiving).
     */
    public static int rank(boolean slowMotion, boolean speeding, int speedLevel, int maxLevels) {
        int rank = speeding ? 1 + speedLevel : 0;
        return slowMotion ? Math.max(rank, 1 + maxLevels) : rank;
    }

    private static int rank(Player player, IHeroData data) {
        boolean slowMotion = data.getBoolean(SlowMotionModifier.DATA_SLOW_MOTION);
        boolean speeding = data.getBoolean("fiskheroes:speeding");
        if (!slowMotion && !speeding) {
            return 0;
        }
        int maxLevels = 0;
        Hero hero = HeroHelper.getHero(player);
        var proxy = hero == null ? null : HeroHelper.createProxy(player, data);
        if (hero != null && HeroHelper.getActiveModifiers(hero, proxy).stream()
                .anyMatch(entry -> entry.getBaseId().getPath().equals("super_speed"))) {
            maxLevels = 5;
            for (var attribute : hero.resolveAttributes(proxy)) {
                if (attribute.attribute() == HeroAttribute.BASE_SPEED_LEVELS) {
                    maxLevels = Math.max(1, (int) Math.floor(attribute.amount() + 1.0e-6));
                }
            }
        }
        return rank(slowMotion, speeding, data.getInt("fiskheroes:speed"), maxLevels);
    }

    /** Once a tick for every player on the server. */
    public static void update(Player player, IHeroData data) {
        int own = rank(player, data);
        int strongest = 0;
        if (!player.isSpectator()) {
            for (Player other : player.level().players()) {
                if (other == player || !other.isAlive() || other.isSpectator()
                        || other.distanceToSqr(player) > RADIUS * RADIUS) {
                    continue;
                }
                IHeroData theirs = HeroDataProvider.get(other).orElse(null);
                if (theirs != null && theirs.getBoolean(SlowMotionModifier.DATA_SLOW_MOTION)) {
                    strongest = Math.max(strongest, rank(other, theirs));
                }
            }
        }
        // A faster user's field switches a slower player's own slow motion off
        if (strongest > own && data.getBoolean(SlowMotionModifier.DATA_SLOW_MOTION)) {
            data.set(SlowMotionModifier.DATA_SLOW_MOTION, false, true);
            player.displayClientMessage(Component.translatable("message.fiskheroes.time_field.overridden"), true);
        }
        boolean slowed = strongest > 0 && strongest >= own;
        if (slowed != data.getBoolean(KEY_SLOWED)) {
            data.set(KEY_SLOWED, slowed, true);
        }
    }
}
