package com.fiskmods.heroes.common.hero;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public class DamageProfile {
    private final String name;
    private final double damage;
    private final Map<String, Double> types;
    private final Map<String, Object> properties;

    public DamageProfile(String name, double damage, Map<String, Double> types, Map<String, Object> properties) {
        this.name = name;
        this.damage = damage;
        this.types = Collections.unmodifiableMap(types);
        this.properties = Collections.unmodifiableMap(properties);
    }

    public static DamageProfile fromMap(String name, Map<?, ?> map) {
        double dmg = 0.0;
        if (map.get("damage") instanceof Number n) {
            dmg = n.doubleValue();
        }
        Map<String, Double> types = new HashMap<>();
        if (map.get("types") instanceof Map<?, ?> tMap) {
            for (Map.Entry<?, ?> e : tMap.entrySet()) {
                if (e.getValue() instanceof Number n) {
                    types.put(String.valueOf(e.getKey()), n.doubleValue());
                }
            }
        }
        Map<String, Object> props = new HashMap<>();
        if (map.get("properties") instanceof Map<?, ?> pMap) {
            for (Map.Entry<?, ?> e : pMap.entrySet()) {
                props.put(String.valueOf(e.getKey()), e.getValue());
            }
        }
        return new DamageProfile(name, dmg, types, props);
    }

    public static DamageProfile fromJson(String name, JsonObject json) {
        double dmg = json.has("damage") ? json.get("damage").getAsDouble() : 0.0;
        Map<String, Double> types = new HashMap<>();
        if (json.has("types") && json.get("types").isJsonObject()) {
            for (Map.Entry<String, JsonElement> e : json.getAsJsonObject("types").entrySet()) {
                if (e.getValue().isJsonPrimitive() && e.getValue().getAsJsonPrimitive().isNumber()) {
                    types.put(e.getKey(), e.getValue().getAsDouble());
                }
            }
        }
        Map<String, Object> props = new HashMap<>();
        if (json.has("properties") && json.get("properties").isJsonObject()) {
            for (Map.Entry<String, JsonElement> e : json.getAsJsonObject("properties").entrySet()) {
                props.put(e.getKey(), e.getValue().toString());
            }
        }
        return new DamageProfile(name, dmg, types, props);
    }

    public String getName() {
        return name;
    }

    public double getDamage() {
        return damage;
    }

    public Map<String, Double> getTypes() {
        return types;
    }

    public Map<String, Object> getProperties() {
        return properties;
    }
}
