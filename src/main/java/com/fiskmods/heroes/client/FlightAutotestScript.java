package com.fiskmods.heroes.client;

import com.fiskmods.heroes.common.data.HeroDataProvider;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Scripted input for {@code -Dfiskheroes.autotest.flight=<hero>}: double-tap jump to take off, hover, walk forward, sprint (boost),
 * barrel roll, dive and land, logging position / velocity / flight data so the movement can be compared with the original numbers.
 */
final class FlightAutotestScript {
    private static final Logger LOGGER = LoggerFactory.getLogger("FiskHeroes-Autotest");

    private FlightAutotestScript() {}

    static boolean enabled() {
        return !System.getProperty("fiskheroes.autotest.flight", "").isEmpty();
    }

    static String hero() {
        return System.getProperty("fiskheroes.autotest.flight", "");
    }

    /** Scripted-input scenarios are recognised by file name: {@code flight_*} (take-off, boost, roll, dive) and {@code walk_*}. */
    static boolean isScripted(String fileName) {
        return fileName.startsWith("flight_") || fileName.startsWith("walk_") || fileName.startsWith("web_")
                || fileName.startsWith("sentry_") || fileName.startsWith("weapon_")
                || fileName.startsWith("ock_") || fileName.startsWith("shot_") || fileName.startsWith("armor_")
                || fileName.startsWith("grav_") || fileName.startsWith("aug_");
    }

    static void releaseKeys(Minecraft mc) {
        var o = mc.options;
        o.keyUp.setDown(false);
        o.keyJump.setDown(false);
        o.keyShift.setDown(false);
        o.keySprint.setDown(false);
        o.keyRight.setDown(false);
        o.keyLeft.setDown(false);
        for (var key : ClientKeyBindings.ABILITY_KEYS) {
            key.setDown(false);
        }
    }

    static void tick(Minecraft mc, int t, String fileName) {
        if (fileName.startsWith("shot_")) {
            ShotAutotestScript.tick(mc, t, fileName);
            return;
        }
        if (fileName.startsWith("aug_")) {
            AugmentAutotestScript.tick(mc, t, fileName);
            return;
        }
        if (fileName.startsWith("grav_")) {
            GravityAutotestScript.tick(mc, t, fileName);
            return;
        }
        if (fileName.startsWith("ock_")) {
            OckAutotestScript.tick(mc, t, fileName);
            return;
        }
        if (fileName.startsWith("weapon_") || fileName.startsWith("armor_")) {
            WeaponAutotestScript.tick(mc, t, fileName);
            return;
        }
        if (fileName.startsWith("web_") || fileName.startsWith("sentry_")) {
            WebAutotestScript.tick(mc, t, fileName);
            return;
        }
        if (fileName.startsWith("walk_")) {
            // Walk forward (sprint from t=40) so the cape / limbs react to motion; the harness takes the shot at the end.
            if (t == 3) mc.options.keyUp.setDown(true);
            if (t == 40) mc.options.keySprint.setDown(true);
            return;
        }
        if (fileName.startsWith("flight_speed")) {
            speed(mc, t);
            return;
        }
        if (fileName.startsWith("flight_landing")) {
            landing(mc, t, fileName);
            return;
        }
        if (fileName.startsWith("flight_catch")) {
            fallCatch(mc, t, fileName);
            return;
        }
        if (fileName.startsWith("flight_glide")) {
            glide(mc, t, fileName);
            return;
        }
        String prefix = fileName.substring(0, fileName.length() - 4);
        Player p = mc.player;
        if (p == null) {
            return;
        }
        var o = mc.options;
        switch (t) {
            case 2 -> {
                var server = mc.getSingleplayerServer();
                server.execute(() -> {
                    ServerPlayer sp = server.getPlayerList().getPlayers().get(0);
                    sp.setGameMode(GameType.SURVIVAL);
                    sp.teleportTo(sp.serverLevel(), 0.5, 100.0, 0.5, 0.0f, 0.0f);
                    sp.getFoodData().setFoodLevel(20);
                    sp.setHealth(sp.getMaxHealth());
                    sp.fallDistance = 0.0f;
                });
            }
            // double-tap jump in mid-air
            case 12, 15 -> o.keyJump.setDown(true);
            case 13, 16 -> o.keyJump.setDown(false);
            case 30 -> screenshot(mc, prefix + "_hover_30.png");
            case 45 -> o.keyUp.setDown(true);            // hover forward
            case 70 -> screenshot(mc, prefix + "_hover_move_70.png");
            case 80 -> {                                 // boost: hold sprint (+ forward)
                o.keySprint.setDown(true);
            }
            case 100 -> boostKey(mc, fileName, true);   // separate boost key (Falcon, Mysterio: "boosted" flight)
            case 102 -> boostKey(mc, fileName, false);
            case 125, 135 -> screenshot(mc, prefix + "_boost_" + t + ".png");
            case 140, 143 -> o.keyRight.setDown(true);   // double-tap D -> barrel roll
            case 141, 144 -> o.keyRight.setDown(false);
            case 148 -> screenshot(mc, prefix + "_roll_148.png");
            case 154 -> screenshot(mc, prefix + "_roll_154.png");
            case 190 -> p.setXRot(35.0f);                // look down
            case 200, 203 -> o.keyJump.setDown(true);    // double-tap jump while boosting -> dive
            case 201, 204 -> o.keyJump.setDown(false);
            case 260 -> {
                o.keyUp.setDown(false);
                o.keySprint.setDown(false);
                // Back to creative so the fall that follows cannot kill the player and leak into the next scenario.
                var server = mc.getSingleplayerServer();
                server.execute(() -> {
                    ServerPlayer sp = server.getPlayerList().getPlayers().get(0);
                    sp.setGameMode(GameType.CREATIVE);
                    sp.setHealth(sp.getMaxHealth());
                });
            }
            case 330 -> screenshot(mc, prefix + "_end.png");
            default -> { }
        }
        if (t >= 108 && t < 130) {
            p.setYRot(p.getYRot() + 6.0f);           // turn while boosting: the screen banks into it
        }
        if (t >= 6 && t % 5 == 0 && t <= 340) {
            log(mc, p, t);
        }
    }

    /** Super speed on, run, sprint, stop, off: the speedster's loops have to last while running. */
    private static void speed(Minecraft mc, int t) {
        var o = mc.options;
        if (t == 8 || t == 220) {
            com.fiskmods.heroes.common.network.ModNetwork.sendToServer(new com.fiskmods.heroes.common.network.HeroKeyBindPacket(
                    com.fiskmods.heroes.common.network.HeroKeyBindPacket.ActionType.ABILITY_SLOT, 1, true));
        }
        if (t == 30) o.keyUp.setDown(true);
        if (t == 60) o.keySprint.setDown(true);
        if (t == 160) {
            o.keyUp.setDown(false);
            o.keySprint.setDown(false);
        }
    }

    private static void boostKey(Minecraft mc, String fileName, boolean down) {
        int slot = fileName.contains("falcon") ? 2 : fileName.contains("mysterio") ? 1 : 0;
        if (slot > 0) {
            ClientKeyBindings.ABILITY_KEYS[slot - 1].setDown(down);
        }
    }

    private static void takeOff(Minecraft mc, double height) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            ServerPlayer sp = server.getPlayerList().getPlayers().get(0);
            sp.setGameMode(GameType.SURVIVAL);
            sp.teleportTo(sp.serverLevel(), 0.5, -60.0 + height, 0.5, 0.0f, 0.0f);
            sp.getFoodData().setFoodLevel(20);
            sp.setHealth(sp.getMaxHealth());
            sp.fallDistance = 0.0f;
        });
    }

    /** Boost down towards the ground and release sprint just above it: the original superhero landing. */
    private static void landing(Minecraft mc, int t, String fileName) {
        var o = mc.options;
        Player p = mc.player;
        if (p == null) return;
        if (t == 2) {
            p.getPersistentData().remove("fiskheroes_shot");
            takeOff(mc, 90.0);
        }
        if (t == 12 || t == 15) o.keyJump.setDown(true);
        if (t == 13 || t == 16) o.keyJump.setDown(false);
        if (t == 30) {
            o.keyUp.setDown(true);
            o.keySprint.setDown(true);
        }
        if (t == 45) p.setXRot(50.0f);
        if (p.getY() < -45.0 && t > 45) { // the landing needs the boost timer (8 ticks) still running
            o.keySprint.setDown(false);
            o.keyUp.setDown(false); // glide down with the remaining speed
        }
        if (t > 45 && t < 105) {
            log(mc, p, t);
            if (p.getPersistentData().getBoolean("fiskheroes_shot") == false
                    && HeroDataProvider.get(p).map(d -> d.getFloat("fiskheroes:dyn/superhero_landing_timer") >= 1.0f).orElse(false)) {
                p.getPersistentData().putBoolean("fiskheroes_shot", true);
                screenshot(mc, fileName.substring(0, fileName.length() - 4) + "_pose.png");
            }
            HeroDataProvider.get(p).ifPresent(d -> {
                if (d.getFloat("fiskheroes:dyn/superhero_landing_timer") > 0) {
                    LOGGER.info("[FiskHeroes-Autotest] LANDING t={} timer={} ticks={}", t,
                            d.getFloat("fiskheroes:dyn/superhero_landing_timer"), d.getRaw("fiskheroes:dyn/superhero_landing_ticks"));
                }
            });
        }
        if (t == 110) {
            o.keyUp.setDown(false);
            var server = mc.getSingleplayerServer();
            server.execute(() -> server.getPlayerList().getPlayers().get(0).setGameMode(GameType.CREATIVE));
        }
    }

    /** Just fall: Doctor Strange's cloak takes over once the fall is fast enough. */
    private static void fallCatch(Minecraft mc, int t, String fileName) {
        Player p = mc.player;
        if (p == null) return;
        if (t == 2) takeOff(mc, 90.0);
        if (t % 4 == 0 && t > 4) log(mc, p, t);
        if (t == 56) screenshot(mc, fileName.substring(0, fileName.length() - 4) + "_hover.png");
    }

    /** Fall from height and open the wings with jump (the cape: one press; web wings: double tap). */
    private static void glide(Minecraft mc, int t, String fileName) {
        Player p = mc.player;
        if (p == null) return;
        if (t == 2) takeOff(mc, 90.0);
        boolean web = fileName.contains("spider");
        if (t == 14 || web && t == 17) mc.options.keyJump.setDown(true);
        if (t == 15 || t == 18) mc.options.keyJump.setDown(false);
        if (t > 4 && t % 5 == 0) {
            log(mc, p, t);
            HeroDataProvider.get(p).ifPresent(d -> LOGGER.info("[FiskHeroes-Autotest] GLIDE t={} gliding={} timer={}", t,
                    d.getBoolean("fiskheroes:gliding"), d.getFloat("fiskheroes:gliding_timer")));
        }
        if (t == 50) screenshot(mc, fileName.substring(0, fileName.length() - 4) + "_wings.png");
        if (t == 80) {
            var server = mc.getSingleplayerServer();
            server.execute(() -> server.getPlayerList().getPlayers().get(0).setGameMode(GameType.CREATIVE));
        }
    }

    private static void screenshot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(), msg -> LOGGER.info("[FiskHeroes-Autotest] Saved screenshot '{}'", name));
    }

    private static void log(Minecraft mc, Player p, int t) {
        HeroDataProvider.get(p).ifPresent(d -> LOGGER.info(
                "[FiskHeroes-Autotest] FLIGHT t={} superBoost={} pos=({},{},{}) motion=({},{},{}) hspeed={} entry={} flying={} diving={} sprint={} onGround={} "
                        + "roll={} flightT={} boostT={} fall={} health={} camRoll={}",
                t, d.getInt("fiskheroes:dyn/flight_super_boost"), f(p.getX()), f(p.getY()), f(p.getZ()), f(p.getDeltaMovement().x), f(p.getDeltaMovement().y), f(p.getDeltaMovement().z),
                f(Math.sqrt(p.getDeltaMovement().x * p.getDeltaMovement().x + p.getDeltaMovement().z * p.getDeltaMovement().z)),
                com.fiskmods.heroes.common.flight.ControlledFlight.findEntry(p, d) != null, d.getBoolean("fiskheroes:flying"), d.getBoolean("fiskheroes:flight_diving"), p.isSprinting(), p.onGround(),
                f(d.getFloat("fiskheroes:barrel_roll_timer")), f(d.getFloat("fiskheroes:flight_timer")),
                f(d.getFloat("fiskheroes:flight_boost_timer")), f(p.fallDistance), f(p.getHealth()), f(HeroCamera.roll())));
    }

    private static String f(double v) {
        return String.format(java.util.Locale.ROOT, "%.3f", v);
    }
}
