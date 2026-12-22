package com.fiskmods.heroes.client.sound;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.client.pack.RenderScriptEngine;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.sound.SoundRange;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.mozilla.javascript.Context;

/**
 * A playing sound event (original {@code MovingSoundEvent}): follows its entity, keeps looping while its condition or
 * script says so, then fades out.
 */
public final class EventSoundInstance extends AbstractTickableSoundInstance {
    private final Entity entity;
    private final SoundEventDef def;
    private final SoundRange range;
    private final boolean beam;
    private final SoundEntity view;
    private final Handle handle = new Handle();
    private int ticks;
    private int fade;
    private float volumeF = 1.0f;
    private float pitchF = 1.0f;
    private float rangeF = 1.0f;
    private boolean broken;

    EventSoundInstance(Entity entity, SoundEventDef def, SoundRange range, boolean beam) {
        super(SoundEvent.createVariableRangeEvent(def.sound()),
                entity instanceof Player ? SoundSource.PLAYERS : SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
        this.entity = entity;
        this.def = def;
        this.range = range;
        this.beam = beam;
        this.view = new SoundEntity(entity);
        this.looping = def.loop();
        this.delay = 0;
        this.attenuation = range.everywhere() ? Attenuation.NONE : Attenuation.LINEAR;
        if (def.scale() && !range.everywhere() && entity != Minecraft.getInstance().player) {
            float scale = !(entity instanceof LivingEntity living) ? 1.0f
                    : HeroDataProvider.get(living).map(d -> d.getFloat("fiskheroes:scale")).orElse(1.0f);
            if (scale > 0.0f) {
                rangeF = scale < 1.0f ? (float) Math.pow(scale, 0.6666666666666666) : scale;
            }
        }
        if (def.override() == null) {
            volumeF = def.volume(view);
            pitchF = def.pitch(view);
        }
        this.volume = def.fadeIn() > 0 ? 0.0f : volumeF;
        this.pitch = pitchF;
        updatePosition();
    }

    public SoundEventDef def() {
        return def;
    }

    public Entity entity() {
        return entity;
    }

    public float currentVolume() {
        return this.volume;
    }

    /** Unlike {@code getPitch()}, safe before the sound engine has picked the sound file. */
    public float currentPitch() {
        return this.pitch;
    }

    public int ticksPlaying() {
        return ticks;
    }

    @Override
    public WeighedSoundEvents resolve(SoundManager manager) {
        WeighedSoundEvents events = super.resolve(manager);
        if (events != null && !range.everywhere() && this.sound != SoundManager.EMPTY_SOUND) {
            Sound s = this.sound;
            this.sound = new Sound(s.getLocation().toString(), s.getVolume(), s.getPitch(), s.getWeight(), s.getType(),
                    s.shouldStream(), s.shouldPreload(), Math.max(1, Math.round(range.distance() * rangeF)));
        }
        return events;
    }

    /** Sounds that fade in start silent. */
    @Override
    public boolean canStartSilent() {
        return true;
    }

    @Override
    public void tick() {
        if (isStopped()) {
            return;
        }
        if (broken || entity.level() != Minecraft.getInstance().level || !def.isStatic() && entity.isRemoved()) {
            stop();
            return;
        }
        boolean detached = def.isStatic() && entity.isRemoved();
        ticks++;
        boolean keep;
        try {
            keep = (def.override() == null || detached || runOverride())
                    && fade == 0 && (ticks <= 1 || detached || def.shouldContinue(view));
        } catch (Exception e) {
            FiskHeroesMod.LOGGER.warn("[FiskHeroes] Sound {} stopped: {}", def.id(), e.toString());
            broken = true;
            keep = false;
        }
        if (!keep) {
            if (def.fadeOut() == 0) {
                stop();
                return;
            }
            if (fade == 0) {
                fade = def.fadeOut();
            }
        }
        if (fade > 0 && --fade == 0) {
            stop();
            return;
        }
        if (def.override() == null && !detached) {
            volumeF = def.volume(view);
            if (this.looping) {
                pitchF = def.pitch(view);
            }
        }
        this.volume = volumeF * fadeProgress();
        this.pitch = pitchF;
        if (!detached) {
            updatePosition();
        }
    }

    private boolean runOverride() {
        Context cx = RenderScriptEngine.enterContext();
        try {
            return def.override().continuePlaying(cx, view, handle);
        } finally {
            Context.exit();
        }
    }

    private float fadeProgress() {
        if (fade > 0) {
            return (float) fade / def.fadeOut();
        }
        return ticks < def.fadeIn() ? (float) ticks / def.fadeIn() : 1.0f;
    }

    private void updatePosition() {
        LivingEntity listener = Minecraft.getInstance().player;
        Vec3 pos;
        if (beam && listener != null && entity != listener) {
            // A beam is heard from its closest point to the listener
            Vec3 from = entity.getEyePosition();
            Vec3 to = from.add(entity.getLookAngle().scale(SoundEntity.beamLength(entity)));
            Vec3 line = to.subtract(from);
            double t = line.lengthSqr() < 1.0E-8 ? 0.0
                    : Math.max(0.0, Math.min(1.0, listener.getEyePosition().subtract(from).dot(line) / line.lengthSqr()));
            pos = from.add(line.scale(t));
        } else {
            pos = entity == listener ? entity.getEyePosition() : entity.position();
        }
        this.x = pos.x;
        this.y = pos.y;
        this.z = pos.z;
    }

    /** The {@code sound} of an override script (original {@code JSSound}). */
    public final class Handle {
        public String id() {
            return def.sound().toString();
        }

        public Object context() {
            return null;
        }

        public int ticksPlaying() {
            return ticks;
        }

        public double volume() {
            return EventSoundInstance.this.volume;
        }

        public double pitch() {
            return EventSoundInstance.this.pitch;
        }

        public double range() {
            return rangeF;
        }

        public double fadeProgress() {
            return EventSoundInstance.this.fadeProgress();
        }

        public void setVolume(float volume) {
            volumeF = volume;
        }

        public void setPitch(float pitch) {
            pitchF = pitch;
        }

        public void setRange(float range) {
            rangeF = range;
        }
    }
}
