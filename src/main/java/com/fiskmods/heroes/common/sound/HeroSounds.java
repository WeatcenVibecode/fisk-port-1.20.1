package com.fiskmods.heroes.common.sound;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.Power;
import com.fiskmods.heroes.common.hero.PowerRegistry;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Which sound events a suit or a modifier plays for a trigger. A suit's sound profile (heropack {@code alts}) replaces the
 * defaults with the entry of {@code addSoundOverrides}. Every sound of an entry plays, not one of them.
 */
public final class HeroSounds {
    private static Map<String, String> profiles;

    /** Forget what was read, after the hero packs changed. */
    public static void forget() {
        profiles = null;
    }

    private HeroSounds() {
    }

    /** Sounds of the suit itself: {@code addSoundEvent}. */
    public static List<String> suit(@Nullable Hero hero, String trigger) {
        if (hero == null) {
            return List.of();
        }
        Map<?, ?> override = override(hero);
        Object replaced = override == null ? null : child(override.get("suit"), trigger);
        return strings(replaced != null ? replaced : hero.getSoundEvents().get(trigger));
    }

    /** Sounds of one modifier: {@code soundEvents} of its power, unless the suit's profile replaces them. */
    public static List<String> modifier(@Nullable Hero hero, ModifierEntry entry, String trigger) {
        Map<?, ?> override = hero == null ? null : override(hero);
        if (override != null && override.get("powers") instanceof Map<?, ?> powers) {
            for (Object power : powers.values()) {
                Object replaced = child(child(power, entry.getFullKey()), trigger);
                if (replaced != null) {
                    return strings(replaced);
                }
            }
        }
        return fromConfig(entry.getConfig(), trigger);
    }

    /** As {@link #modifier} for callers that only hold the config of one of the wearer's modifiers. */
    public static List<String> modifier(LivingEntity entity, JsonObject config, String trigger) {
        Hero hero = HeroHelper.getHero(entity);
        if (hero != null) {
            for (ResourceLocation id : hero.getPowers()) {
                Power power = PowerRegistry.get(id);
                if (power == null) {
                    continue;
                }
                for (ModifierEntry entry : power.getModifiers()) {
                    if (entry.getConfig() == config) {
                        return modifier(hero, entry, trigger);
                    }
                }
            }
        }
        return fromConfig(config, trigger);
    }

    /** The wearer's enabled modifiers of the given types, e.g. {@code "controlled_flight"}. */
    public static List<String> modifiers(LivingEntity entity, @Nullable Hero hero, String trigger, String... types) {
        List<String> out = new ArrayList<>();
        IHeroData data = HeroDataProvider.get(entity).orElse(null);
        if (hero == null || data == null) {
            return out;
        }
        for (ModifierEntry entry : HeroHelper.getActiveModifiers(hero, HeroHelper.createProxy(entity, data))) {
            for (String type : types) {
                if (entry.getBaseId().getPath().equals(type)) {
                    out.addAll(modifier(hero, entry, trigger));
                }
            }
        }
        return out;
    }

    private static List<String> fromConfig(JsonObject config, String trigger) {
        if (config.get("soundEvents") instanceof JsonObject events) {
            JsonElement element = events.get(trigger);
            if (element != null && element.isJsonPrimitive()) {
                return List.of(element.getAsString());
            }
            if (element instanceof JsonArray array) {
                List<String> out = new ArrayList<>(array.size());
                array.forEach(item -> out.add(item.getAsString()));
                return out;
            }
        }
        return List.of();
    }

    @Nullable
    private static Map<?, ?> override(Hero hero) {
        if (profiles == null) {
            profiles = loadProfiles();
        }
        String profile = profiles.get(hero.getId().toString());
        return profile != null && hero.getSoundOverrides().get(profile) instanceof Map<?, ?> map ? map : null;
    }

    @Nullable
    private static Object child(@Nullable Object map, String key) {
        return map instanceof Map<?, ?> m ? m.get(key) : null;
    }

    private static List<String> strings(@Nullable Object raw) {
        if (raw instanceof CharSequence) {
            return List.of(raw.toString());
        }
        List<String> out = new ArrayList<>();
        if (raw instanceof Iterable<?> iterable) {
            iterable.forEach(item -> out.add(String.valueOf(item)));
        } else if (raw instanceof Object[] array) {
            for (Object item : array) {
                out.add(String.valueOf(item));
            }
        }
        return out;
    }

    private static Map<String, String> loadProfiles() {
        Map<String, String> out = new HashMap<>();
        for (JsonObject root : com.fiskmods.heroes.pack.ExternalPacks.heropacks()) {
            try {
                JsonObject alts = root.has("alts") ? root.getAsJsonObject("alts") : new JsonObject();
                for (var entry : alts.entrySet()) {
                    for (var alt : entry.getValue().getAsJsonObject().entrySet()) {
                        // Variants are heroes of their own, "<suit>_<key>"
                        String id = "$DEFAULT".equals(alt.getKey()) ? entry.getKey() : entry.getKey() + "_" + alt.getKey();
                        if (alt.getValue().isJsonObject() && alt.getValue().getAsJsonObject().has("soundProfile")) {
                            out.put(id, alt.getValue().getAsJsonObject().get("soundProfile").getAsString());
                        }
                    }
                }
            } catch (Exception e) {
                com.fiskmods.heroes.FiskHeroesMod.LOGGER.warn("[FiskHeroes] Could not read heropack.json: {}", e.toString());
            }
        }
        return out;
    }
}
