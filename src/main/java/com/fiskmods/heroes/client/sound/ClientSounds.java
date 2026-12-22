package com.fiskmods.heroes.client.sound;

import com.fiskmods.heroes.common.sound.HeroSounds;
import com.fiskmods.heroes.common.sound.SoundRange;
import com.fiskmods.heroes.common.sound.SoundTrigger;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.List;

/** Starts sound events on the client (original {@code SoundDispatcherClient}). */
public final class ClientSounds {
    private static final List<EventSoundInstance> ACTIVE = new ArrayList<>();

    private ClientSounds() {
    }

    public static void play(int entityId, String eventId) {
        var level = Minecraft.getInstance().level;
        Entity entity = level == null ? null : level.getEntity(entityId);
        if (entity instanceof LivingEntity living) {
            play(living, eventId, false);
        }
    }

    public static void play(LivingEntity entity, Iterable<String> eventIds, SoundTrigger trigger) {
        for (String id : eventIds) {
            play(entity, id, trigger == SoundTrigger.BEAM_AMBIENT);
        }
    }

    /** The sounds of the wearer's enabled modifiers of the given types. */
    public static void dispatch(LivingEntity entity, SoundTrigger trigger, String... modifierTypes) {
        Hero hero = HeroHelper.getHero(entity);
        play(entity, HeroSounds.modifiers(entity, hero, trigger.name(), modifierTypes), trigger);
    }

    /** The sounds of the suit itself. */
    public static void dispatchSuit(LivingEntity entity, SoundTrigger trigger) {
        play(entity, HeroSounds.suit(HeroHelper.getHero(entity), trigger.name()), trigger);
    }

    public static void play(LivingEntity entity, String eventId, boolean beam) {
        Minecraft mc = Minecraft.getInstance();
        SoundEventDef def = SoundDefs.get(eventId);
        if (def == null || mc.level == null || entity.level() != mc.level) {
            return;
        }
        ResourceLocation id = def.id();
        SoundRange range = SoundRange.get(id);
        if (range.distance() <= 0.0f || !(entity == mc.player ? range.self() : range.others())) {
            return;
        }
        if (!def.shouldStart(new SoundEntity(entity))) {
            return;
        }
        EventSoundInstance sound = new EventSoundInstance(entity, def, range, beam);
        forgetFinished();
        ACTIVE.add(sound);
        if (def.delay() > 0) {
            mc.getSoundManager().playDelayed(sound, def.delay());
        } else {
            mc.getSoundManager().play(sound);
        }
    }

    /** Sound events started and not finished yet. */
    public static List<EventSoundInstance> active() {
        forgetFinished();
        return List.copyOf(ACTIVE);
    }

    /** Drops sounds that were stopped or ran to their end. */
    private static void forgetFinished() {
        SoundManager manager = Minecraft.getInstance().getSoundManager();
        ACTIVE.removeIf(sound -> sound.isStopped() || sound.ticksPlaying() > 1 && !manager.isActive(sound));
    }

    public static void reset() {
        ACTIVE.clear();
        SoundStateListeners.reset();
    }
}
