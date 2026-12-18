package com.fiskmods.heroes.common.hero.modifier.movement;

import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Shared configuration, sound, keybind, and raycast helpers for movement modifiers.
 */
public final class MovementHelper {
    public static final String NAMESPACE = "fiskheroes";

    private MovementHelper() {
    }

    public static ResourceLocation id(String path) {
        return java.util.Objects.requireNonNull(ResourceLocation.tryParse(NAMESPACE + ":" + path));
    }

    public static boolean matchesKey(@Nullable ModifierEntry entry, @Nullable String keyBindId, String... defaultKeys) {
        if (keyBindId == null || keyBindId.isEmpty()) {
            return false;
        }
        if (entry != null) {
            JsonObject cfg = entry.getConfig();
            if (cfg.has("key") && cfg.get("key").isJsonPrimitive()) {
                if (keyBindId.equals(cfg.get("key").getAsString())) {
                    return true;
                }
            }
        }
        for (String def : defaultKeys) {
            if (keyBindId.equals(def)) {
                return true;
            }
        }
        return false;
    }

    public static int getInt(@Nullable JsonObject cfg, String key, int defaultValue) {
        if (cfg != null && cfg.has(key) && cfg.get(key).isJsonPrimitive()) {
            try {
                return cfg.get(key).getAsInt();
            } catch (NumberFormatException ignored) {
                return defaultValue;
            }
        }
        return defaultValue;
    }

    public static float getFloat(@Nullable JsonObject cfg, String key, float defaultValue) {
        if (cfg != null && cfg.has(key) && cfg.get(key).isJsonPrimitive()) {
            try {
                return cfg.get(key).getAsFloat();
            } catch (NumberFormatException ignored) {
                return defaultValue;
            }
        }
        return defaultValue;
    }

    public static double getDouble(@Nullable JsonObject cfg, String key, double defaultValue) {
        if (cfg != null && cfg.has(key) && cfg.get(key).isJsonPrimitive()) {
            try {
                return cfg.get(key).getAsDouble();
            } catch (NumberFormatException ignored) {
                return defaultValue;
            }
        }
        return defaultValue;
    }

    public static boolean getBoolean(@Nullable JsonObject cfg, String key, boolean defaultValue) {
        if (cfg != null && cfg.has(key) && cfg.get(key).isJsonPrimitive()) {
            return cfg.get(key).getAsBoolean();
        }
        return defaultValue;
    }

    /**
     * Resolves sound event IDs configured under {@code soundEvents.<eventKey>} on the modifier
     * or overridden on the hero.
     */
    public static List<String> resolveSoundIds(@Nullable Hero hero, @Nullable ModifierEntry entry, String eventKey) {
        if (eventKey == null || eventKey.isEmpty()) {
            return Collections.emptyList();
        }
        if (entry != null && entry.getConfig().has("soundEvents") && entry.getConfig().get("soundEvents").isJsonObject()) {
            JsonObject sounds = entry.getConfig().getAsJsonObject("soundEvents");
            if (sounds.has(eventKey)) {
                return extractSoundStrings(sounds.get(eventKey));
            }
        }
        if (hero != null && hero.getSoundEvents().containsKey(eventKey)) {
            return extractSoundObjectStrings(hero.getSoundEvents().get(eventKey));
        }
        return Collections.emptyList();
    }

    private static List<String> extractSoundStrings(JsonElement element) {
        if (element == null || element.isJsonNull()) {
            return Collections.emptyList();
        }
        if (element.isJsonPrimitive()) {
            String s = element.getAsString();
            return s.isEmpty() ? Collections.emptyList() : List.of(s);
        }
        if (element.isJsonArray()) {
            JsonArray arr = element.getAsJsonArray();
            List<String> out = new ArrayList<>(arr.size());
            for (JsonElement item : arr) {
                if (item != null && item.isJsonPrimitive()) {
                    String s = item.getAsString();
                    if (!s.isEmpty()) {
                        out.add(s);
                    }
                }
            }
            return out;
        }
        return Collections.emptyList();
    }

    private static List<String> extractSoundObjectStrings(@Nullable Object raw) {
        if (raw == null) {
            return Collections.emptyList();
        }
        if (raw instanceof String s) {
            return s.isEmpty() ? Collections.emptyList() : List.of(s);
        }
        if (raw instanceof Iterable<?> iter) {
            List<String> out = new ArrayList<>();
            for (Object item : iter) {
                if (item != null) {
                    String s = String.valueOf(item);
                    if (!s.isEmpty()) {
                        out.add(s);
                    }
                }
            }
            return out;
        }
        return Collections.emptyList();
    }

    public static void playSoundEvent(@Nullable LivingEntity entity, @Nullable Hero hero, @Nullable ModifierEntry entry, String eventKey) {
        if (entity == null || entity.level() == null || entity.level().isClientSide()) {
            return;
        }
        List<String> soundIds = resolveSoundIds(hero, entry, eventKey);
        SoundSource source = entity instanceof Player ? SoundSource.PLAYERS : SoundSource.NEUTRAL;
        for (String soundId : soundIds) {
            ResourceLocation rl = ResourceLocation.tryParse(soundId);
            if (rl == null) continue;
            SoundEvent event = SoundEvent.createVariableRangeEvent(rl);
            entity.level().playSound(null, entity.getX(), entity.getY(), entity.getZ(), event, source, 1.0f, 1.0f);
        }
    }

    @Nullable
    public static BlockHitResult raycastBlock(@Nullable LivingEntity entity, double range, boolean includeFluids) {
        if (entity == null || entity.level() == null || range <= 0.0) {
            return null;
        }
        Vec3 eyePos = entity.getEyePosition(1.0f);
        Vec3 endPos = eyePos.add(entity.getLookAngle().scale(range));
        ClipContext.Fluid fluidMode = includeFluids ? ClipContext.Fluid.ANY : ClipContext.Fluid.NONE;
        return entity.level().clip(new ClipContext(eyePos, endPos, ClipContext.Block.COLLIDER, fluidMode, entity));
    }
}
