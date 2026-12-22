package com.fiskmods.heroes.common.sound;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Resolves FiskHeroes logical sound event IDs (e.g. {@code fiskheroes:iron_man_mask_open})
 * using the extracted {@code assets/<ns>/events/sounds/<path>.json} definitions into the
 * actual {@code sounds.json} event key (e.g. {@code fiskheroes:suit.ironman.maskopen}),
 * along with static default volume and pitch values.
 */
public final class FiskSoundEvents {
    private static final Map<String, ResolvedSound> CACHE = new ConcurrentHashMap<>();
    private static final ResolvedSound MISS = new ResolvedSound(null, 1.0f, 1.0f, false);

    private FiskSoundEvents() {}

    public record ResolvedSound(@Nullable ResourceLocation soundId, float volume, float pitch, boolean fromEventDef) {}

    public static void play(@Nullable LivingEntity entity, @Nullable String rawSoundId, float volume, float pitch) {
        if (entity == null || entity.level() == null || entity.level().isClientSide() || rawSoundId == null || rawSoundId.isEmpty()) {
            return;
        }
        ResolvedSound resolved = resolve(rawSoundId);
        ResourceLocation rl = resolved.soundId();
        if (rl == null) {
            return;
        }
        float finalVol = volume * (resolved.fromEventDef() ? resolved.volume() : 1.0f);
        float finalPitch = pitch * (resolved.fromEventDef() ? resolved.pitch() : 1.0f);
        SoundEvent event = SoundEvent.createVariableRangeEvent(rl);
        SoundSource source = entity instanceof Player ? SoundSource.PLAYERS : SoundSource.NEUTRAL;
        entity.level().playSound(null, entity.getX(), entity.getY(), entity.getZ(), event, source, finalVol, finalPitch);
    }

    /** A client-side only sound at the entity, for things the server does not know about. */
    public static void playLocal(LivingEntity entity, String rawSoundId, float volume, float pitch) {
        ResolvedSound resolved = resolve(rawSoundId);
        ResourceLocation rl = resolved.soundId();
        if (rl == null || !entity.level().isClientSide()) {
            return;
        }
        SoundSource source = entity instanceof Player ? SoundSource.PLAYERS : SoundSource.NEUTRAL;
        entity.level().playLocalSound(entity.getX(), entity.getY(), entity.getZ(), SoundEvent.createVariableRangeEvent(rl), source,
                volume * (resolved.fromEventDef() ? resolved.volume() : 1.0f),
                pitch * (resolved.fromEventDef() ? resolved.pitch() : 1.0f), false);
    }

    public static ResolvedSound resolve(String rawSoundId) {
        ResolvedSound cached = CACHE.get(rawSoundId);
        if (cached != null) {
            return cached;
        }
        ResolvedSound result = loadEventDef(rawSoundId, 0);
        if (result == MISS) {
            ResourceLocation direct = parseRL(rawSoundId);
            result = direct != null ? new ResolvedSound(direct, 1.0f, 1.0f, false) : MISS;
        }
        CACHE.put(rawSoundId, result);
        return result;
    }

    private static ResolvedSound loadEventDef(String id, int depth) {
        if (depth > 4 || id == null || id.isEmpty()) {
            return MISS;
        }
        ResourceLocation rl = parseRL(id);
        if (rl == null) {
            return MISS;
        }
        String resourcePath = "assets/" + rl.getNamespace() + "/events/sounds/" + rl.getPath() + ".json";
        try (InputStream in = FiskSoundEvents.class.getClassLoader().getResourceAsStream(resourcePath)) {
            if (in == null) {
                return MISS;
            }
            JsonElement parsed = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            if (!parsed.isJsonObject()) {
                return MISS;
            }
            JsonObject obj = parsed.getAsJsonObject();

            ResolvedSound parentDef = MISS;
            if (obj.has("parent") && obj.get("parent").isJsonPrimitive()) {
                String parentId = obj.get("parent").getAsString();
                if (!"fiskheroes:sound_base".equals(parentId)) {
                    parentDef = loadEventDef(parentId, depth + 1);
                }
            }

            ResourceLocation soundRl = parentDef.soundId();
            if (obj.has("sound") && obj.get("sound").isJsonPrimitive()) {
                ResourceLocation parsedSound = parseRL(obj.get("sound").getAsString());
                if (parsedSound != null) {
                    soundRl = parsedSound;
                }
            }
            if (soundRl == null) {
                return MISS;
            }

            float volume = parentDef.fromEventDef() ? parentDef.volume() : 1.0f;
            if (obj.has("volume") && obj.get("volume").isJsonPrimitive() && obj.getAsJsonPrimitive("volume").isNumber()) {
                volume = obj.get("volume").getAsFloat();
            }

            float pitch = parentDef.fromEventDef() ? parentDef.pitch() : 1.0f;
            if (obj.has("pitch") && obj.get("pitch").isJsonPrimitive() && obj.getAsJsonPrimitive("pitch").isNumber()) {
                pitch = obj.get("pitch").getAsFloat();
            }

            return new ResolvedSound(soundRl, volume, pitch, true);
        } catch (Exception ignored) {
            return MISS;
        }
    }

    @Nullable
    private static ResourceLocation parseRL(String raw) {
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        int colon = raw.indexOf(':');
        if (colon < 0) {
            return new ResourceLocation("fiskheroes", raw);
        }
        String ns = raw.substring(0, colon);
        String path = raw.substring(colon + 1);
        if (ns.isEmpty() || path.isEmpty()) {
            return null;
        }
        return new ResourceLocation(ns, path);
    }
}
