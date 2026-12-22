package com.fiskmods.heroes.common.data;

import com.fiskmods.heroes.common.animation.PlayerAnimation;
import com.fiskmods.heroes.common.hero.Hero;
import com.google.gson.JsonObject;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;

/**
 * The animation variables of the original {@code Vars} table that are not owned by a single modifier: each one is an
 * interpolation timer rising/falling over a fixed number of ticks while its condition holds (original
 * {@code SHHelper.incr} calls). Runs once per server tick, also without a hero so the values drain smoothly.
 */
public final class AnimationVars {
    /** Ticks since a web gadget fired from the left / right hand (original {@code TICKS_SINCE_WEBSHOOT}). */
    public static final String WEB_SHOOT_LEFT = "fiskheroes:web_shoot_ticks_left";
    public static final String WEB_SHOOT_RIGHT = "fiskheroes:web_shoot_ticks_right";
    private static final int DEFAULT_MASK_TICKS = 5;
    private static Map<String, Integer> maskTicks;

    /** Forget what was read, after the hero packs changed. */
    public static void forget() {
        maskTicks = null;
    }

    private AnimationVars() {}

    public static void tick(Player player, @Nullable Hero hero, IHeroData data) {
        boolean flying = data.getBoolean("fiskheroes:flying");
        boolean gliding = data.getBoolean("fiskheroes:gliding");

        // DataVarLevitate
        data.incrementData("fiskheroes:levitate_timer", 6, !player.isSprinting() && flying);
        // ModifierIntangibility, ModifierChargedPunch
        data.incrementData("fiskheroes:intangibility_timer", 10, data.getBoolean("fiskheroes:intangible"));
        // ModifierInvisibility
        data.incrementData("fiskheroes:invisibility_timer", 10, data.getBoolean("fiskheroes:invisible"));
        data.incrementData("fiskheroes:punchmode_timer", 5, data.getBoolean("fiskheroes:punchmode"));
        // ModifierGliding
        data.set("fiskheroes:prev_gliding_timer", data.getFloat("fiskheroes:gliding_timer"), false);
        data.incrementData("fiskheroes:wing_animation_timer", 6, gliding);
        data.incrementData("fiskheroes:gliding_timer", 10, 6, gliding);
        // ModifierWebSwinging
        com.fiskmods.heroes.common.web.WebSwing.tickTimers(player, data);
        // CommonSuitHandler: the arm stays raised for 14 ticks after a shot
        webAim(data, WEB_SHOOT_RIGHT, "fiskheroes:web_aim_right_timer");
        webAim(data, WEB_SHOOT_LEFT, "fiskheroes:web_aim_left_timer");

        boolean maskOpen = data.getBoolean("fiskheroes:mask_open");
        int ticks = maskToggleTicks(hero);
        data.incrementData("fiskheroes:mask_open_timer", ticks, maskOpen);
        data.incrementData("fiskheroes:mask_open_timer2", ticks, maskOpen);
        com.fiskmods.heroes.common.hero.modifier.combat.SentryModeModifier.tickSuitOpen(player, data);

        com.fiskmods.fisktag.FiskTagWeaponAnimation.tickAimRule(player, data);
        tickAim(data);
        com.fiskmods.fisktag.FiskTagWeaponAnimation.tick(player, data);
    }

    /** Arm raise (4 ticks), then the weapon unfolds (10 ticks); the weapon fires only when both are complete. */
    public static void tickAim(IHeroData data) {
        data.incrementData("fiskheroes:aiming_timer", 4, data.getBoolean("fiskheroes:aiming"));
        data.incrementData("fiskheroes:aimed_timer", 10, data.getFloat("fiskheroes:aiming_timer") >= 1.0f);
    }

    /** A web gadget was fired: alternate hands like the original {@code IWebGadget.doUseAnimation}. */
    public static PlayerAnimation onWebShot(IHeroData data) {
        int left = ticksSince(data, WEB_SHOOT_LEFT);
        int right = ticksSince(data, WEB_SHOOT_RIGHT);
        boolean useLeft = right < 8 && right < left;
        data.set(useLeft ? WEB_SHOOT_LEFT : WEB_SHOOT_RIGHT, 0, false);
        return useLeft ? PlayerAnimation.WEB_SHOOT_LEFT : PlayerAnimation.WEB_SHOOT_RIGHT;
    }

    private static int ticksSince(IHeroData data, String key) {
        return data.getRaw(key) == null ? 255 : data.getInt(key);
    }

    private static void webAim(IHeroData data, String ticksKey, String timerKey) {
        int since = ticksSince(data, ticksKey);
        if (since < 255 && data.getRaw(ticksKey) != null) {
            data.set(ticksKey, since + 1, false);
        }
        data.incrementData(timerKey, 3, 6, since + 1 < 14 && data.getRaw(ticksKey) != null);
    }

    /** {@code maskToggleTicks} of the hero's default iteration in {@code heropack.json}. */
    public static int maskToggleTicks(@Nullable Hero hero) {
        if (maskTicks == null) {
            maskTicks = loadMaskTicks();
        }
        return hero == null ? DEFAULT_MASK_TICKS : maskTicks.getOrDefault(hero.getId().toString(), DEFAULT_MASK_TICKS);
    }

    private static Map<String, Integer> loadMaskTicks() {
        Map<String, Integer> out = new HashMap<>();
        for (JsonObject root : com.fiskmods.heroes.pack.ExternalPacks.heropacks()) {
            try {
                JsonObject alts = root.has("alts") ? root.getAsJsonObject("alts") : new JsonObject();
                for (var entry : alts.entrySet()) {
                    for (var alt : entry.getValue().getAsJsonObject().entrySet()) {
                        // Variants are heroes of their own, "<suit>_<key>"
                        String id = "$DEFAULT".equals(alt.getKey()) ? entry.getKey() : entry.getKey() + "_" + alt.getKey();
                        if (alt.getValue().isJsonObject() && alt.getValue().getAsJsonObject().has("maskToggleTicks")) {
                            out.put(id, alt.getValue().getAsJsonObject().get("maskToggleTicks").getAsInt());
                        }
                    }
                }
            } catch (Exception e) {
                com.fiskmods.heroes.FiskHeroesMod.LOGGER.warn("[FiskHeroes] Could not read heropack.json: {}", e.toString());
            }
        }
        return out;
    }
}
