package com.fiskmods.heroes.common.hero;

import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public final class HeroRegistry {
    private static volatile Map<ResourceLocation, Hero> HEROES = Collections.emptyMap();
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
        ALIASES = Collections.unmodifiableMap(aliases);
    }

    @Nullable
    public static Hero get(ResourceLocation id) {
        return id == null ? null : HEROES.get(id);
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
