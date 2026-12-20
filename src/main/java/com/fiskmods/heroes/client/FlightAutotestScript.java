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

    static void tick(Minecraft mc, int t) {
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
            case 45 -> o.keyUp.setDown(true);            // hover forward
            case 80 -> {                                 // boost: hold sprint (+ forward)
                o.keySprint.setDown(true);
            }
            case 125, 135 -> screenshot(mc, "flight_boost_" + t + ".png");
            case 140, 143 -> o.keyRight.setDown(true);   // double-tap D -> barrel roll
            case 141, 144 -> o.keyRight.setDown(false);
            case 148 -> screenshot(mc, "flight_roll_148.png");
            case 154 -> screenshot(mc, "flight_roll_154.png");
            case 190 -> p.setXRot(35.0f);                // look down
            case 200, 203 -> o.keyJump.setDown(true);    // double-tap jump while boosting -> dive
            case 201, 204 -> o.keyJump.setDown(false);
            case 260 -> {
                o.keyUp.setDown(false);
                o.keySprint.setDown(false);
            }
            case 330 -> screenshot(mc, "flight_end.png");
            default -> { }
        }
        if (t >= 6 && t % 5 == 0 && t <= 340) {
            log(mc, p, t);
        }
    }

    private static void screenshot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(), msg -> LOGGER.info("[FiskHeroes-Autotest] Saved screenshot '{}'", name));
    }

    private static void log(Minecraft mc, Player p, int t) {
        HeroDataProvider.get(p).ifPresent(d -> LOGGER.info(
                "[FiskHeroes-Autotest] FLIGHT t={} pos=({},{},{}) motion=({},{},{}) hspeed={} entry={} flying={} diving={} sprint={} onGround={} "
                        + "roll={} flightT={} boostT={} fall={} health={}",
                t, f(p.getX()), f(p.getY()), f(p.getZ()), f(p.getDeltaMovement().x), f(p.getDeltaMovement().y), f(p.getDeltaMovement().z),
                f(Math.sqrt(p.getDeltaMovement().x * p.getDeltaMovement().x + p.getDeltaMovement().z * p.getDeltaMovement().z)),
                com.fiskmods.heroes.common.flight.ControlledFlight.findEntry(p, d) != null, d.getBoolean("fiskheroes:flying"), d.getBoolean("fiskheroes:flight_diving"), p.isSprinting(), p.onGround(),
                f(d.getFloat("fiskheroes:barrel_roll_timer")), f(d.getFloat("fiskheroes:flight_timer")),
                f(d.getFloat("fiskheroes:flight_boost_timer")), f(p.fallDistance), f(p.getHealth())));
    }

    private static String f(double v) {
        return String.format(java.util.Locale.ROOT, "%.3f", v);
    }
}
