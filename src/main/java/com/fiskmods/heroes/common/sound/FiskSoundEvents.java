package com.fiskmods.heroes.common.sound;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.fiskmods.heroes.common.network.ModNetwork;
import com.fiskmods.heroes.common.network.SoundEventPacket;
import net.minecraftforge.network.PacketDistributor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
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

    /** Forget what was read, after the hero packs changed. */
    public static void forget() {
        CACHE.clear();
    }

    public record ResolvedSound(@Nullable ResourceLocation soundId, float volume, float pitch, boolean fromEventDef) {}

    /**
     * Plays a sound at an entity. Sound events ({@code events/sounds/*.json}) are played by the clients, which loop, fade and
     * stop them as the event describes; {@code volume} and {@code pitch} only apply to plain sounds.
     */
    public static void play(@Nullable Entity entity, @Nullable String rawSoundId, float volume, float pitch) {
        if (entity == null || entity.level() == null || entity.level().isClientSide() || rawSoundId == null || rawSoundId.isEmpty()) {
            return;
        }
        ResolvedSound resolved = resolve(rawSoundId);
        ResourceLocation rl = resolved.soundId();
        if (rl == null) {
            return;
        }
        if (resolved.fromEventDef()) {
            send(entity, rawSoundId);
            return;
        }
        SoundSource source = entity instanceof Player ? SoundSource.PLAYERS : SoundSource.NEUTRAL;
        entity.level().playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvent.createVariableRangeEvent(rl),
                source, volume, pitch);
    }

    public static void play(Entity entity, Iterable<String> soundIds) {
        soundIds.forEach(id -> play(entity, id, 1.0f, 1.0f));
    }

    /** Original {@code SoundDispatcher.dispatchAtEntity} on the server: to everyone the event's range reaches. */
    private static void send(Entity entity, String eventId) {
        ResourceLocation event = parseRL(eventId);
        SoundRange range = SoundRange.get(event);
        if (range.distance() <= 0.0f) {
            return;
        }
        SoundEventPacket packet = new SoundEventPacket(entity.getId(), event.toString());
        if (range.self() && !range.others()) {
            if (entity instanceof ServerPlayer player) {
                ModNetwork.sendToPlayer(player, packet);
            }
        } else if (range.everywhere()) {
            ModNetwork.send(PacketDistributor.DIMENSION.with(() -> entity.level().dimension()), packet);
        } else {
            ModNetwork.send(PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(entity.getX(), entity.getY(),
                    entity.getZ(), range.distance() * Math.max(1.0f, entity instanceof LivingEntity living ? living.getScale() : 1.0f), entity.level().dimension())), packet);
        }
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
        try (InputStream in = com.fiskmods.heroes.pack.ExternalPacks.open(resourcePath)) {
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
