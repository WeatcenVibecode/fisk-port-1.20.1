package com.fiskmods.heroes.client.sound;

import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.sound.SoundTrigger;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The original's data variable listeners: every client starts the sounds of a wearer by watching its synced state change,
 * so a sound that loops is started once and ends on its own when its condition does.
 */
public final class SoundStateListeners {
    /** Ticks a newly seen entity gets to receive its state before changes count. */
    private static final int SETTLE_TICKS = 10;

    private static final List<Watch> WATCHES = new ArrayList<>();
    private static final Map<Integer, State> STATES = new HashMap<>();

    static {
        toggle("fiskheroes:slow_motion", "slow_motion");
        toggle("fiskheroes:hovering", "hover");
        toggle("fiskheroes:shield", "shield");
        toggle("fiskheroes:blade", "blade");
        toggle("fiskheroes:punchmode", "charged_punch");
        toggle("fiskheroes:gliding", "gliding");
        toggle("fiskheroes:web_swinging", "web_swinging");
        toggle("fiskheroes:flying", "controlled_flight");
        toggle("fiskheroes:horizontal_bow", "archery");
        toggle("fiskheroes:speeding", "super_speed");
        toggle("fiskheroes:gravity_manip", "gravity_manipulation");
        toggle("fiskheroes:intangible", "intangibility");
        toggle("fiskheroes:invisible", "invisibility");
        toggle("fiskheroes:shadowform", "shadowform");
        flag("fiskheroes:shield_blocking", SoundTrigger.BLOCK_START, SoundTrigger.BLOCK_STOP, "shield");
        flag("fiskheroes:cryo_charging", SoundTrigger.CHARGE, null, "cryo_charge");
        flag("fiskheroes:beam_charging", SoundTrigger.CHARGE, SoundTrigger.SHOOT_STOP, "charged_beam");
        flag("fiskheroes:energy_charging", SoundTrigger.CHARGE, null, "energy_manipulation");
        flag("fiskheroes:sonic_waves", SoundTrigger.SHOOT, SoundTrigger.SHOOT_STOP, "sonic_waves");
        flag("fiskheroes:punch_charged", SoundTrigger.CHARGED, null, "charged_punch");
        flag("fiskheroes:tentacles", SoundTrigger.ENABLE, null, "tentacles");
        flag("fiskheroes:tentacles_retracting", SoundTrigger.DISABLE, null, "tentacles");
        beam("fiskheroes:heat_vision", "heat_vision");
        beam("fiskheroes:energy_projection", "energy_projection");

        // Charged beam: shooting starts when its progress leaves zero
        watch("fiskheroes:beam_shoot_progress", (entity, prev, value) -> {
            if (value > 0 && prev <= 0) {
                ClientSounds.dispatch(entity, SoundTrigger.SHOOT, "charged_beam");
                ClientSounds.dispatch(entity, SoundTrigger.BEAM_AMBIENT, "charged_beam");
            }
        });
        watch("fiskheroes:punch_charge", (entity, prev, value) -> {
            if (value > 0 && prev <= 0) {
                ClientSounds.dispatch(entity, SoundTrigger.CHARGE, "charged_punch");
            }
        });
        boost("fiskheroes:jetpacking_timer", "propelled_flight", "gliding");
        boost("fiskheroes:flight_boost_timer", "controlled_flight");
        watch("fiskheroes:barrel_roll_timer", (entity, prev, value) -> {
            if (prev == 0 && value != 0) {
                ClientSounds.dispatch(entity, SoundTrigger.ROLL, "controlled_flight");
            }
        });
        watch("fiskheroes:size_state", (entity, prev, value) -> ClientSounds.dispatch(entity,
                value > 0 ? SoundTrigger.GROW : value < 0 ? SoundTrigger.SHRINK
                        : prev > 0 ? SoundTrigger.GROW_STOP : SoundTrigger.SHRINK_STOP, "size_manipulation"));
        watch("fiskheroes:grab_id", (entity, prev, value) -> {
            if (prev < 0 != value < 0) {
                ClientSounds.dispatch(entity, value >= 0 ? SoundTrigger.GRAB : SoundTrigger.RELEASE, "telekinesis");
            }
        }, -1);
        watch("fiskheroes:suit_open_timer", (entity, prev, value) -> {
            if (prev == 0 && value > 0 && value <= 5) {
                ClientSounds.dispatch(entity, SoundTrigger.OPEN, "sentry_mode");
            } else if (prev == 5 && value < 5) {
                ClientSounds.dispatch(entity, SoundTrigger.CLOSE, "sentry_mode");
            }
        });
        watch("fiskheroes:mask_open", (entity, prev, value) ->
                ClientSounds.dispatchSuit(entity, value > 0 ? SoundTrigger.MASK_OPEN : SoundTrigger.MASK_CLOSE));
        watch("fiskheroes:aiming", (entity, prev, value) ->
                ClientSounds.dispatchSuit(entity, value > 0 ? SoundTrigger.AIM_START : SoundTrigger.AIM_STOP));
    }

    private SoundStateListeners() {
    }

    private interface Listener {
        void changed(LivingEntity entity, double prev, double value);
    }

    private record Watch(String key, double initial, Listener listener) {
    }

    private static final class State {
        private final LivingEntity entity;
        private final ResourceLocation hero;
        private final double[] values = new double[WATCHES.size()];
        private int age;
        private boolean moving;
        private boolean sprinting;

        private State(LivingEntity entity, ResourceLocation hero) {
            this.entity = entity;
            this.hero = hero;
        }
    }

    private static void watch(String key, Listener listener) {
        watch(key, listener, 0.0);
    }

    private static void watch(String key, Listener listener, double initial) {
        WATCHES.add(new Watch(key, initial, listener));
    }

    private static void flag(String key, @Nullable SoundTrigger on, @Nullable SoundTrigger off, String... modifiers) {
        watch(key, (entity, prev, value) -> {
            if (prev > 0 != value > 0) {
                SoundTrigger trigger = value > 0 ? on : off;
                if (trigger != null) {
                    ClientSounds.dispatch(entity, trigger, modifiers);
                }
            }
        });
    }

    private static void toggle(String key, String modifier) {
        flag(key, SoundTrigger.ENABLE, SoundTrigger.DISABLE, modifier);
    }

    private static void beam(String key, String modifier) {
        watch(key, (entity, prev, value) -> {
            if (prev > 0 != value > 0) {
                ClientSounds.dispatch(entity, value > 0 ? SoundTrigger.SHOOT : SoundTrigger.SHOOT_STOP, modifier);
                if (value > 0) {
                    ClientSounds.dispatch(entity, SoundTrigger.BEAM_AMBIENT, modifier);
                }
            }
        });
    }

    /** {@code BOOST} when the timer leaves zero, {@code BOOST_STOP} when it drops from full. */
    private static void boost(String key, String... modifiers) {
        watch(key, (entity, prev, value) -> {
            if (prev == 0 && value > 0) {
                ClientSounds.dispatch(entity, SoundTrigger.BOOST, modifiers);
            } else if (prev >= 1 && value < 1) {
                ClientSounds.dispatch(entity, SoundTrigger.BOOST_STOP, modifiers);
            }
        });
    }

    private static double number(@Nullable Object value, double fallback) {
        if (value instanceof Boolean b) {
            return b ? 1.0 : 0.0;
        }
        if (value instanceof String s) {
            return s.isEmpty() ? fallback : 1.0;
        }
        return value instanceof Number n ? n.doubleValue() : fallback;
    }

    public static void tick(Minecraft mc) {
        if (mc.level == null) {
            reset();
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        Map<Integer, State> seen = new HashMap<>();
        for (var candidate : mc.level.entitiesForRendering()) {
            if (!(candidate instanceof LivingEntity entity)) {
                continue;
            }
            Hero hero = HeroHelper.getHero(entity);
            IHeroData data = hero == null ? null : HeroDataProvider.get(entity).orElse(null);
            if (data == null) {
                continue;
            }
            State state = STATES.get(entity.getId());
            if (state == null || state.entity != entity || !state.hero.equals(hero.getId())) {
                state = new State(entity, hero.getId());
            }
            seen.put(entity.getId(), state);
            update(entity, data, state);
        }
        STATES.clear();
        STATES.putAll(seen);
    }

    private static void update(LivingEntity entity, IHeroData data, State state) {
        boolean settled = state.age >= SETTLE_TICKS;
        state.age++;
        for (int i = 0; i < WATCHES.size(); i++) {
            Watch watch = WATCHES.get(i);
            double value = number(data.getRaw(watch.key), watch.initial);
            double prev = state.values[i];
            state.values[i] = value;
            if (settled && value != prev) {
                watch.listener.changed(entity, prev, value);
            }
        }
        speedster(entity, data, state, settled);
    }

    /** Original {@code SpeedsterSoundHandler}. */
    private static void speedster(LivingEntity entity, IHeroData data, State state, boolean settled) {
        if (!data.getBoolean("fiskheroes:speeding")) {
            if (state.moving && settled) {
                ClientSounds.dispatch(entity, SoundTrigger.STOP, "super_speed");
            }
            state.moving = false;
            state.sprinting = false;
            return;
        }
        boolean sprinting = data.getBoolean("fiskheroes:speed_sprinting");
        if (sprinting && !state.sprinting && settled) {
            ClientSounds.dispatch(entity, SoundTrigger.SPRINT, "super_speed");
        }
        state.sprinting = sprinting;
        boolean moving = SoundEntity.isMoving(entity);
        if (moving != state.moving && settled) {
            ClientSounds.dispatch(entity, moving ? SoundTrigger.MOVE : SoundTrigger.STOP, "super_speed");
        }
        state.moving = moving;
    }

    static void reset() {
        STATES.clear();
    }
}
