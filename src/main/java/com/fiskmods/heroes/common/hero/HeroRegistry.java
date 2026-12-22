package com.fiskmods.heroes.common.hero;

import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.List;
import java.util.Map;

public final class HeroRegistry {
    private static volatile Map<ResourceLocation, Hero> HEROES = Collections.emptyMap();
    private static volatile Map<ResourceLocation, Hero> VARIANTS = Map.of();
    private static volatile Map<String, Hero> ALIASES = Collections.emptyMap();

    private HeroRegistry() {}

    public static synchronized void replaceAll(Map<ResourceLocation, Hero> newHeroes) {
        Map<ResourceLocation, Hero> copy = new LinkedHashMap<>(newHeroes);
        Map<String, Hero> aliases = new LinkedHashMap<>();
        for (Hero hero : copy.values()) {
            aliases.put(hero.getId().toString().toLowerCase(Locale.ROOT), hero);
            aliases.put(hero.getId().getPath().toLowerCase(Locale.ROOT), hero);
            for (String alias : hero.getAliases()) {
                aliases.putIfAbsent(alias.toLowerCase(Locale.ROOT), hero);
            }
        }
        HEROES = Collections.unmodifiableMap(copy);
        VARIANTS = Map.of();
        ALIASES = Collections.unmodifiableMap(aliases);
    }

    /** Adds the variants of the registered suits; {@link #getAll} lists only the suits themselves. */
    public static synchronized void replaceVariants(Collection<Hero> variants) {
        Map<ResourceLocation, Hero> byId = new java.util.LinkedHashMap<>();
        Map<String, Hero> aliases = new java.util.HashMap<>(ALIASES);
        for (Hero variant : variants) {
            if (HEROES.containsKey(variant.getId())) {
                continue;
            }
            byId.put(variant.getId(), variant);
            aliases.put(variant.getId().toString(), variant);
            aliases.put(variant.getId().getPath(), variant);
            aliases.put(variant.base().getId().getPath() + "/" + variant.getVariantKey(), variant);
        }
        VARIANTS = Collections.unmodifiableMap(byId);
        ALIASES = Collections.unmodifiableMap(aliases);
    }

    /** The suit and then its variants, in heropack order. */
    public static List<Hero> looks(Hero hero) {
        List<Hero> looks = new java.util.ArrayList<>();
        Hero base = hero.base();
        looks.add(base);
        for (Hero variant : VARIANTS.values()) {
            if (variant.base() == base) {
                looks.add(variant);
            }
        }
        return looks;
    }

    public static Collection<Hero> getVariants() {
        return VARIANTS.values();
    }

    @Nullable
    public static Hero get(ResourceLocation id) {
        if (id == null) {
            return null;
        }
        Hero hero = HEROES.get(id);
        return hero != null ? hero : VARIANTS.get(id);
    }

    @Nullable
    public static Hero findByNameOrAlias(String query) {
        if (query == null || query.isBlank()) {
            return null;
        }
        return ALIASES.get(query.trim().toLowerCase(Locale.ROOT));
    }

    public static Collection<Hero> getAll() {
        return HEROES.values();
    }

    public static int size() {
        return HEROES.size();
    }
}
