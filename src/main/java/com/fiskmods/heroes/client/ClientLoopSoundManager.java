package com.fiskmods.heroes.client;

import com.fiskmods.heroes.common.data.IHeroData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

import java.util.List;

/**
 * Stops long-running charge/beam/flight sounds immediately when their controlling HeroData state
 * turns off (e.g. an attack is interrupted or flight stops), using Minecraft's {@link SoundManager#stop}.
 */
public final class ClientLoopSoundManager {
    private static final List<ResourceLocation> CHARGE_SOUNDS = List.of(
            rl("suit.ironman.beam.charge"),
            rl("suit.mysterio.chargedbeam.start"),
            rl("suit.manta.beam.charge"),
            rl("suit.vision.mindstone.charge"),
            rl("suit.repulsor.charge")
    );
    private static final List<ResourceLocation> CHARGED_BEAM_SOUNDS = List.of(
            rl("suit.ironman.beam.start"),
            rl("suit.ironman.beam.loop"),
            rl("suit.mysterio.chargedbeam.start"),
            rl("suit.mysterio.chargedbeam.loop"),
            rl("suit.manta.beam.start"),
            rl("suit.manta.beam.loop"),
            rl("suit.vision.mindstone.start"),
            rl("suit.vision.mindstone.loop"),
            rl("suit.charged_beam_loop")
    );
    private static final List<ResourceLocation> ENERGY_PROJ_SOUNDS = List.of(
            rl("suit.mysterio.beam.start"),
            rl("suit.mysterio.beam.loop"),
            rl("suit.cosmic_beam_loop"),
            rl("suit.antimatter_beam_loop")
    );
    private static final List<ResourceLocation> HEAT_VISION_SOUNDS = List.of(
            rl("suit.heat_vision_loop")
    );
    private static final List<ResourceLocation> FLIGHT_LOOP_SOUNDS = List.of(
            rl("ambient.flight"),
            rl("suit.ironman.boost.loop"),
            rl("suit.mysterio.boost.loop"),
            rl("suit.atom.boost.loop"),
            rl("suit.falcon.boost.loop"),
            rl("suit.cap_sam.boost.loop"),
            rl("suit.firestorm.boost.loop"),
            rl("suit.manta.boost.loop"),
            rl("suit.black_lightning.boost.loop1"),
            rl("suit.black_lightning.boost.loop2")
    );

    private static boolean prevCharging;
    private static boolean prevShooting;
    private static boolean prevEnergyProj;
    private static boolean prevHeatVision;
    private static boolean prevFlying;
    private static FlightAmbientLoop flightLoopInstance;

    private ClientLoopSoundManager() {}

    private static ResourceLocation rl(String path) {
        return new ResourceLocation("fiskheroes", path);
    }

    public static void tick(Minecraft mc, LocalPlayer player, IHeroData data) {
        SoundManager sm = mc.getSoundManager();
        boolean charging = data.getBoolean("fiskheroes:beam_charging");
        boolean shooting = data.getBoolean("fiskheroes:beam_shooting");
        boolean energyProj = data.getBoolean("fiskheroes:energy_projection");
        boolean heatVision = data.getBoolean("fiskheroes:heat_vision");
        boolean flying = data.getBoolean("fiskheroes:flying");

        if (prevCharging && !charging) {
            stopAll(sm, CHARGE_SOUNDS);
        }
        if (prevShooting && !shooting) {
            stopAll(sm, CHARGED_BEAM_SOUNDS);
        }
        if (prevEnergyProj && !energyProj) {
            stopAll(sm, ENERGY_PROJ_SOUNDS);
        }
        if (prevHeatVision && !heatVision) {
            stopAll(sm, HEAT_VISION_SOUNDS);
        }
        if (prevFlying && !flying) {
            stopAll(sm, FLIGHT_LOOP_SOUNDS);
            if (flightLoopInstance != null) {
                flightLoopInstance.end();
                flightLoopInstance = null;
            }
        } else if (flying && (flightLoopInstance == null || flightLoopInstance.isStopped())) {
            flightLoopInstance = new FlightAmbientLoop(player);
            sm.play(flightLoopInstance);
        }

        prevCharging = charging;
        prevShooting = shooting;
        prevEnergyProj = energyProj;
        prevHeatVision = heatVision;
        prevFlying = flying;
    }

    public static void reset() {
        prevCharging = false;
        prevShooting = false;
        prevEnergyProj = false;
        prevHeatVision = false;
        prevFlying = false;
        if (flightLoopInstance != null) {
            flightLoopInstance.end();
            flightLoopInstance = null;
        }
    }

    private static void stopAll(SoundManager sm, List<ResourceLocation> ids) {
        for (ResourceLocation id : ids) {
            sm.stop(id, SoundSource.PLAYERS);
            sm.stop(id, SoundSource.AMBIENT);
        }
    }

    /** Continuous gentle flight wind loop that stays active even while hovering or flying backward. */
    private static final class FlightAmbientLoop extends AbstractTickableSoundInstance {
        private final LocalPlayer player;
        private boolean ended;

        FlightAmbientLoop(LocalPlayer player) {
            super(SoundEvent.createVariableRangeEvent(rl("ambient.flight")), SoundSource.PLAYERS, RandomSource.create());
            this.player = player;
            this.looping = true;
            this.delay = 0;
            this.volume = 0.25f;
            this.pitch = 1.0f;
            this.x = player.getX();
            this.y = player.getY();
            this.z = player.getZ();
        }

        void end() {
            this.ended = true;
            this.stop();
        }

        @Override
        public void tick() {
            if (ended || player.isRemoved() || !player.isAlive()) {
                this.stop();
                return;
            }
            this.x = player.getX();
            this.y = player.getY();
            this.z = player.getZ();
            float speed = (float) player.getDeltaMovement().length();
            this.volume = Math.min(0.65f, 0.20f + speed * 0.35f);
            this.pitch = Math.min(1.35f, 0.85f + speed * 0.25f);
        }
    }
}
