package com.fiskmods.heroes.common.hero.modifier.movement;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.modifier.IHeroModifier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Web-swinging modifier ({@code fiskheroes:web_swinging}), original {@code ModifierWebSwinging}. The line itself is
 * {@link com.fiskmods.heroes.common.web.WebRopeEntity}; this keeps the toggle, the shot cooldown and
 * {@code fiskheroes:ticks_since_swinging} (consumed by Spider-Man's {@code fiskheroes:leaping|springboard}).
 */
public class WebSwingingModifier implements IHeroModifier {
    public static final ResourceLocation ID = MovementHelper.id("web_swinging");
    public static final String DATA_WEB_SWINGING = "fiskheroes:web_swinging";
    public static final String DATA_TICKS_SINCE_SWINGING = "fiskheroes:ticks_since_swinging";
    public static final String DATA_COOLDOWN = "fiskheroes:web_swing_cooldown";
    /** The wearer hangs from (or is throwing) a rope; maintained by {@code WebSwing.tickTimers}. */
    public static final String DATA_ATTACHED = "fiskheroes:web_attached";

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        if (data == null) return;

        int cooldown = data.getInt(DATA_COOLDOWN);
        if (cooldown > 0) {
            data.set(DATA_COOLDOWN, cooldown - 1, false);
        }

        int ticks = data.getInt(DATA_TICKS_SINCE_SWINGING);
        boolean onGround = entity == null || entity.onGround();
        if (!data.getBoolean(DATA_ATTACHED) && (onGround || ticks != 0)) {
            data.set(DATA_TICKS_SINCE_SWINGING, Math.min(Short.MAX_VALUE, ticks + 1), false);
        } else {
            data.set(DATA_TICKS_SINCE_SWINGING, 0, false);
        }
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (!pressed || data == null) return;

        // Note: Spider-Man JS scripts use func_WEB_SWINGING which already flips fiskheroes:web_swinging
        // inside HeroKeyBindPacket before onKeyBind runs; avoid double-toggling for func_WEB_SWINGING.
        if ("func_WEB_SWINGING".equals(keyBindId)) {
            MovementHelper.playSoundEvent(player, hero, entry, data.getBoolean(DATA_WEB_SWINGING) ? "ENABLE" : "DISABLE");
            return;
        }

        if (MovementHelper.matchesKey(entry, keyBindId, "WEB_SWINGING")) {
            boolean next = !data.getBoolean(DATA_WEB_SWINGING);
            data.set(DATA_WEB_SWINGING, next, true);
            MovementHelper.playSoundEvent(player, hero, entry, next ? "ENABLE" : "DISABLE");
        }
    }
}
