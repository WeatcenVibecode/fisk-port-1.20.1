package com.fiskmods.heroes.client;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.flight.ControlledFlight;
import com.fiskmods.heroes.common.flight.FlightConfig;
import com.fiskmods.heroes.common.flight.FlightPhysics;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.network.ControlledFlightPacket;
import com.fiskmods.heroes.common.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Client input half of {@code controlled_flight} (original {@code ModifierControlledFlight.onUpdate} with the
 * {@code isClientPlayer} guard, {@code ToggleInput} and {@code ToggleInputJump}).
 */
public final class ControlledFlightClient {
    private static final int TOGGLE_WINDOW = 7;

    private static int jumpTimer;
    private static boolean prevJump;
    private static final DoubleTap ROLL_RIGHT = new DoubleTap();
    private static final DoubleTap ROLL_LEFT = new DoubleTap();

    private ControlledFlightClient() {}

    /** Original {@code ToggleInput}: a rising edge within {@value #TOGGLE_WINDOW} ticks of the previous one fires. */
    private static final class DoubleTap {
        private boolean prev;
        private int timer;

        boolean tick(boolean enable, boolean state) {
            if (timer > 0) {
                timer--;
            }
            boolean fired = false;
            if (enable && !prev && state) {
                if (timer > 0) {
                    fired = true;
                }
                if (timer == 0) {
                    timer = TOGGLE_WINDOW;
                }
            }
            prev = state;
            return fired;
        }

        void reset() {
            prev = false;
            timer = 0;
        }
    }

    public static void reset() {
        jumpTimer = 0;
        prevJump = false;
        ROLL_RIGHT.reset();
        ROLL_LEFT.reset();
    }

    public static void tick(Minecraft mc, LocalPlayer player, IHeroData data) {
        ModifierEntry entry = ControlledFlight.findEntry(player, data);
        if (entry == null) {
            if (data.getInt("fiskheroes:dyn/flight_super_boost") != 1) {
                reset();
            }
            return;
        }
        FlightConfig cfg = FlightConfig.fromJson(entry.getConfig());
        boolean flying = data.getBoolean(ControlledFlight.FLYING);
        boolean sprinting = player.isSprinting();
        boolean jump = player.input.jumping;

        // ToggleInputJump.tick(player, shouldDisable, true, ...)
        if (jumpTimer > 0) {
            jumpTimer--;
        }
        boolean shouldDisable = ControlledFlight.shouldDisable(player);
        boolean creativeFlying = player.getAbilities().flying;
        // Override vanilla creative flight with suit controlled flight whenever a flight suit is worn
        if (creativeFlying && !player.isSpectator() && !player.isPassenger() && !player.isShiftKeyDown()) {
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            creativeFlying = false;
            if (!flying) {
                setFlying(player, data, cfg, true, sprinting, false);
                flying = true;
            }
            shouldDisable = ControlledFlight.shouldDisable(player);
        }
        if (!shouldDisable || (jumpTimer != 0 && creativeFlying)) {
            if (jump && !prevJump) {
                if (jumpTimer > 0) {
                    setFlying(player, data, cfg, !flying, sprinting, true);
                    if (creativeFlying) {
                        player.getAbilities().flying = false;
                        player.onUpdateAbilities();
                    }
                }
                if (jumpTimer == 0) {
                    jumpTimer = TOGGLE_WINDOW;
                }
            }
        } else if (flying) {
            setFlying(player, data, cfg, false, sprinting, shouldDisable && !player.onGround() && !player.isShiftKeyDown());
        }
        prevJump = jump;
        flying = data.getBoolean(ControlledFlight.FLYING);

        if (flying && cfg.canBoost() && !mc.options.keySprint.isDown()) {
            player.setSprinting(false);
        }

        // Barrel roll: double-tap a strafe key while boosting.
        float rollTimer = data.getFloat(ControlledFlight.ROLL_TIMER);
        boolean enable = rollTimer == 0.0f && flying && cfg.canBoost() && player.isSprinting() && cfg.rollDuration() != 0;
        if (ROLL_RIGHT.tick(enable, player.input.leftImpulse < 0.0f)) {
            roll(data, rollTimer, -1);
        }
        if (ROLL_LEFT.tick(enable, player.input.leftImpulse > 0.0f)) {
            roll(data, rollTimer, 1);
        }

        if (data.getBoolean(ControlledFlight.DIVING)) {
            if (flying || player.onGround() || player.isShiftKeyDown()) {
                data.set(ControlledFlight.DIVING, false, false);
            } else {
                double f = FlightPhysics.diveFactor(cfg.diveSpeedRetention());
                Vec3 m = player.getDeltaMovement();
                player.setDeltaMovement(m.x * f, m.y, m.z * f);
                m = player.getDeltaMovement();
                ControlledFlight.sendImpact(player, ControlledFlightPacket.KIND_DIVING, Math.sqrt(m.x * m.x + m.z * m.z), cfg);
            }
        }

        data.set(ControlledFlight.ROLL_TIMER,
                FlightPhysics.rollDecay(data.getFloat(ControlledFlight.ROLL_TIMER), cfg.rollDuration()), false);

        if ((flying && (!cfg.canBoost() || !player.isSprinting())) || player.getDeltaMovement().y >= 0.0) {
            player.fallDistance = 0.0f;
        }
    }

    private static void setFlying(LocalPlayer player, IHeroData data, FlightConfig cfg, boolean next, boolean sprinting, boolean diveAllowed) {
        boolean current = data.getBoolean(ControlledFlight.FLYING);
        if (current == next) {
            return;
        }
        data.set(ControlledFlight.FLYING, next, false);
        ModNetwork.sendToServer(ControlledFlightPacket.setFlying(next));
        if (!next && diveAllowed && cfg.diveSpeedRetention() > 0.0f && cfg.canBoost() && sprinting) {
            data.set(ControlledFlight.DIVING, true, false);
            ModNetwork.sendToServer(ControlledFlightPacket.dive());
        }
    }

    private static void roll(IHeroData data, float current, int direction) {
        data.set(ControlledFlight.ROLL_TIMER, current + direction, false);
        ModNetwork.sendToServer(ControlledFlightPacket.roll(direction));
    }
}
