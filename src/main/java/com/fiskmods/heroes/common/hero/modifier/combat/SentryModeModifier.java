package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.entity.SentryEntity;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.web.WebSwing;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nullable;

/**
 * {@code fiskheroes:sentry_mode}, 1.7.10's {@code ModifierSentryMode} and {@code KeyPressSentryMode}: the key opens the
 * suit, and once it stands fully open the wearer steps out of it, leaving it behind as a sentry that fights for them.
 */
public class SentryModeModifier extends AbstractCombatModifier {
    public static final String DATA_SUIT_OPEN = "fiskheroes:suit_open";
    public static final String DATA_SUIT_OPEN_TIMER = "fiskheroes:suit_open_timer";
    public static final String DATA_PREV_SUIT_OPEN_TIMER = "fiskheroes:prev_suit_open_timer";
    /** Ticks the suit takes to open or close. */
    public static final int OPEN_TICKS = 5;

    public SentryModeModifier() {
        super("sentry_mode");
    }

    /**
     * Runs every tick on players and standing sentries: the opening mechanism only moves once the mask is shut, and an
     * open mask is shut first. A wearer climbing back in starts above {@link #OPEN_TICKS} and closes from there.
     */
    public static void tickSuitOpen(@Nullable LivingEntity entity, IHeroData data) {
        int timer = data.getInt(DATA_SUIT_OPEN_TIMER);
        boolean open = data.getBoolean(DATA_SUIT_OPEN);
        data.set(DATA_PREV_SUIT_OPEN_TIMER, timer, false);
        if (data.getFloat("fiskheroes:mask_open_timer") > 0.0f) {
            if (open) {
                data.set("fiskheroes:mask_open", false, true);
            }
            return;
        }
        int next = timer < OPEN_TICKS && open ? timer + 1 : timer > 0 && !open ? timer - 1 : timer;
        if (next == timer) {
            return;
        }
        data.set(DATA_SUIT_OPEN_TIMER, next, true);
        if (entity != null && !entity.level().isClientSide()) {
            if (timer == 0 && next <= OPEN_TICKS) {
                WebSwing.playModifierSound(entity, "sentry_mode", "OPEN");
            } else if (timer == OPEN_TICKS && next < OPEN_TICKS) {
                WebSwing.playModifierSound(entity, "sentry_mode", "CLOSE");
            }
        }
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        if (entity instanceof ServerPlayer player && player.mayBuild() && data.getBoolean(DATA_SUIT_OPEN)
                && data.getInt(DATA_PREV_SUIT_OPEN_TIMER) == OPEN_TICKS) {
            WebSwing.playModifierSound(player, "sentry_mode", "EXIT");
            SentryEntity.leaveSuit(player);
        }
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (!pressed || !matchesKeyBind(entry, keyBindId, "SENTRY_MODE")) return;
        toggle(player, data);
    }

    /** The key press: shuts the mask, then opens a closed suit or closes a fully open one. */
    public static void toggle(@Nullable LivingEntity entity, IHeroData data) {
        boolean open = data.getBoolean(DATA_SUIT_OPEN);
        int timer = data.getInt(DATA_SUIT_OPEN_TIMER);
        if (data.getBoolean("fiskheroes:mask_open")) {
            data.set("fiskheroes:mask_open", false, true);
            if (entity != null) {
                Hero hero = com.fiskmods.heroes.common.hero.HeroHelper.getHero(entity);
                CombatHelper.playSound(entity, hero != null && hero.getSoundEvents().get("MASK_CLOSE") instanceof String s ? s : null,
                        0.85f, 1.0f);
            }
        }
        if (!open && timer == 0) {
            data.set(DATA_SUIT_OPEN, true, true);
        } else if (open && timer == OPEN_TICKS) {
            data.set(DATA_SUIT_OPEN, false, true);
        }
    }
}
