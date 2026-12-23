package com.fiskmods.fisktag;

import com.fiskmods.heroes.FiskHeroesMod;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import javax.annotation.Nullable;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Loads FiskTag configurations and all 11 weapon JSON definitions from {@code assets/fisktag/data/fisktag/}.
 */
public final class FiskTagConfigRegistry {
    private static final List<String> BUILTIN_WEAPONS = List.of(
            "automatic", "burst_rifle", "mortar", "pistols", "railgun",
            "rifle", "rocket_launcher", "scatter_blaster", "shotgun", "sniper", "tesla_gun"
    );
    private static final List<String> BUILTIN_CONFIGS = List.of("default", "no_alts");

    private static volatile Map<String, FiskTagWeaponDef> WEAPONS = Collections.emptyMap();
    private static volatile Map<String, GameConfig> CONFIGS = Collections.emptyMap();

    public record GameConfig(
            String id,
            int roundLengthSeconds,
            List<String> weaponIds,
            List<String> classNames,
            Map<String, Integer> gamemodeWeights
    ) {}

    public record LoadReport(int configs, int weapons, List<String> errors) {}

    private FiskTagConfigRegistry() {}

    public static synchronized LoadReport loadFromClasspath() {
        List<String> errors = new ArrayList<>();
        Map<String, FiskTagWeaponDef> weapons = new LinkedHashMap<>();
        Map<String, GameConfig> configs = new LinkedHashMap<>();

        for (String weaponId : BUILTIN_WEAPONS) {
            String path = "assets/fisktag/data/fisktag/weapons/" + weaponId + ".json";
            try {
                String json = readResource(path);
                if (json == null) {
                    errors.add("Missing weapon file: " + path);
                    continue;
                }
                weapons.put(weaponId, parseWeapon(weaponId, json));
            } catch (Exception e) {
                errors.add("Failed parsing " + path + ": " + e.getMessage());
            }
        }

        for (String cfgId : BUILTIN_CONFIGS) {
            String path = "assets/fisktag/data/fisktag/configurations/" + cfgId + ".json";
            try {
                String json = readResource(path);
                if (json == null) {
                    errors.add("Missing config file: " + path);
                    continue;
                }
                configs.put(cfgId, parseConfig(cfgId, json));
            } catch (Exception e) {
                errors.add("Failed parsing " + path + ": " + e.getMessage());
            }
        }

        loadPackWeapons(weapons, errors);
        WEAPONS = Collections.unmodifiableMap(weapons);
        CONFIGS = Collections.unmodifiableMap(configs);

        FiskHeroesMod.LOGGER.info("[FiskTag] Loaded {} configs, {} weapons ({} errors)",
                configs.size(), weapons.size(), errors.size());
        return new LoadReport(configs.size(), weapons.size(), List.copyOf(errors));
    }

    private static final Map<String, Float> MELEE = new java.util.concurrent.ConcurrentHashMap<>();

    public static float meleeDamage(String id) {
        if (WEAPONS.isEmpty()) loadFromClasspath();
        return MELEE.getOrDefault(id, 0.0f);
    }

    /** {@code data/fisktag/weapons/*.json} of the hero packs, known as {@code <domain>:<name>}. */
    private static void loadPackWeapons(Map<String, FiskTagWeaponDef> weapons, List<String> errors) {
        for (var pack : com.fiskmods.heroes.pack.ExternalPacks.packs()) {
            for (var file : pack.files().entrySet()) {
                var match = java.util.regex.Pattern.compile("^assets/([^/]+)/data/fisktag/weapons/(.+)\\.json$")
                        .matcher(file.getKey());
                if (!match.matches() || "fisktag".equals(match.group(1))) {
                    continue;
                }
                String id = match.group(1) + ":" + match.group(2);
                try {
                    String json = java.nio.file.Files.readString(file.getValue(), StandardCharsets.UTF_8);
                    weapons.put(id, parseWeapon(id, json));
                    JsonObject root = JsonParser.parseString(json).getAsJsonObject();
                    if (root.has("melee") && root.getAsJsonObject("melee").has("attackDamage")) {
                        MELEE.put(id, root.getAsJsonObject("melee").get("attackDamage").getAsFloat());
                    }
                } catch (Exception e) {
                    errors.add("Bad weapon file " + file.getKey() + ": " + e.getMessage());
                }
            }
        }
    }

    private static FiskTagWeaponDef parseWeapon(String id, String json) {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        String name = root.has("name") ? root.get("name").getAsString() : ("weapon.fisktag." + id + ".name");
        String pose = root.has("holdingPose") ? root.get("holdingPose").getAsString() : "DOUBLE";
        int cooldown = root.has("cooldown") ? root.get("cooldown").getAsInt() : 12;
        float damage = root.has("damage") ? root.get("damage").getAsFloat() : 1.0f;

        int ammoCapacity = 0;
        int reloadTicks = 20;
        if (root.has("ammo") && root.get("ammo").isJsonObject()) {
            JsonObject ammo = root.getAsJsonObject("ammo");
            ammoCapacity = ammo.has("amount") ? ammo.get("amount").getAsInt() : 10;
            reloadTicks = ammo.has("reloadTime") ? ammo.get("reloadTime").getAsInt() : 20;
        }

        float scopeZoom = 0.0f;
        boolean allowHeadshots = false;
        float headshotBonus = 0.0f;
        if (root.has("scope") && root.get("scope").isJsonObject()) {
            JsonObject scope = root.getAsJsonObject("scope");
            scopeZoom = scope.has("zoom") ? scope.get("zoom").getAsFloat() : 0.0f;
            allowHeadshots = scope.has("allowHeadshots") && scope.get("allowHeadshots").getAsBoolean();
            headshotBonus = scope.has("headshotDamageBonus") ? scope.get("headshotDamageBonus").getAsFloat() : 0.0f;
        }

        List<FiskTagWeaponDef.ProjectileDef> projectiles = new ArrayList<>();
        if (root.has("projectiles") && root.get("projectiles").isJsonArray()) {
            for (JsonElement el : root.getAsJsonArray("projectiles")) {
                if (!el.isJsonObject()) continue;
                JsonObject p = el.getAsJsonObject();
                String type = p.has("type") ? p.get("type").getAsString() : "BEAM";
                int count = p.has("amount") ? p.get("amount").getAsInt() : 1;
                float spread = p.has("spread") ? p.get("spread").getAsFloat() : 0.0f;
                float range = p.has("range") ? p.get("range").getAsFloat() : 64.0f;
                float speed = p.has("speed") ? p.get("speed").getAsFloat() : 24.0f;
                boolean piercing = p.has("piercing") && p.get("piercing").getAsBoolean();

                String impactType = null;
                float impactRadius = 0.0f;
                int maxArcs = 0;
                FiskTagWeaponDef.Arc arc = null;
                if (p.has("impact") && p.get("impact").isJsonObject()) {
                    JsonObject imp = p.getAsJsonObject("impact");
                    impactType = imp.has("type") ? imp.get("type").getAsString() : null;
                    impactRadius = imp.has("radius") ? imp.get("radius").getAsFloat()
                            : (imp.has("rangeOnHit") ? imp.get("rangeOnHit").getAsFloat() : 0.0f);
                    maxArcs = imp.has("maxArcs") ? imp.get("maxArcs").getAsInt() : 0;
                    if ("ARC".equalsIgnoreCase(impactType)) {
                        float reach = number(imp, "range", 2.0f);
                        arc = new FiskTagWeaponDef.Arc(reach, number(imp, "rangeOnHit", reach), number(imp, "speed", 4.0f),
                                (int) number(imp, "trail", 4));
                        maxArcs = imp.has("maxArcs") ? maxArcs : 3;
                    }
                }
                int trail = p.has("trail") ? p.get("trail").getAsInt() : 0;
                projectiles.add(new FiskTagWeaponDef.ProjectileDef(
                        type, count, spread, range, speed, impactType, impactRadius, maxArcs, piercing, trail, arc));
            }
        }

        String shootSound = null;
        if (root.has("soundEvents") && root.get("soundEvents").isJsonObject()) {
            JsonObject sounds = root.getAsJsonObject("soundEvents");
            if (sounds.has("SHOOT") && sounds.get("SHOOT").isJsonPrimitive()) {
                shootSound = sounds.get("SHOOT").getAsString();
            }
        }

        FiskTagWeaponDef.Activation activation = FiskTagWeaponDef.Activation.NORMAL;
        if (root.has("activation") && root.get("activation").isJsonObject()) {
            JsonObject a = root.getAsJsonObject("activation");
            activation = new FiskTagWeaponDef.Activation(
                    a.has("type") ? a.get("type").getAsString() : "NORMAL",
                    a.has("windup") ? a.get("windup").getAsInt() : 4,
                    !a.has("spinAnimation") || a.get("spinAnimation").getAsBoolean(),
                    a.has("minTime") ? a.get("minTime").getAsInt() : 0,
                    Math.max(1, a.has("maxTime") ? a.get("maxTime").getAsInt()
                            : a.has("chargeTime") ? a.get("chargeTime").getAsInt() : 1),
                    sounds(root, "START"), sounds(root, "CHARGED"), sounds(root, "STOP"),
                    a.has("rate") ? Math.max(1, a.get("rate").getAsInt()) : 3,
                    a.has("maxDuration") ? a.get("maxDuration").getAsInt() : 200,
                    number(a, "moveSlowdown", 0.8f));
        }
        FiskTagWeaponDef.Recoil recoil = FiskTagWeaponDef.Recoil.DEFAULT;
        if (root.has("recoil") && root.get("recoil").isJsonObject()) {
            JsonObject r = root.getAsJsonObject("recoil");
            recoil = new FiskTagWeaponDef.Recoil(number(r, "amount", 0), number(r, "cameraShake", 0));
        }
        FiskTagWeaponDef.Spread spreadFactors = FiskTagWeaponDef.Spread.DEFAULT;
        if (root.has("spread") && root.get("spread").isJsonObject()) {
            JsonObject sp = root.getAsJsonObject("spread");
            spreadFactors = new FiskTagWeaponDef.Spread(number(sp, "baseFactor", 1), number(sp, "movingFactor", 1),
                    number(sp, "sneakingFactor", 1), number(sp, "sprintingFactor", 1), number(sp, "fallingFactor", 1),
                    number(sp, "scopingFactor", 1));
        }

        return new FiskTagWeaponDef(id, name, pose, cooldown, damage, ammoCapacity, reloadTicks,
                scopeZoom, allowHeadshots, headshotBonus, List.copyOf(projectiles), shootSound,
                activation, recoil, spreadFactors);
    }

    private static float number(JsonObject object, String key, float fallback) {
        return object.has(key) ? object.get(key).getAsFloat() : fallback;
    }

    private static GameConfig parseConfig(String id, String json) {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        int roundLength = root.has("roundLength") ? root.get("roundLength").getAsInt() : 300;
        List<String> weaponIds = new ArrayList<>();
        if (root.has("weapons") && root.get("weapons").isJsonArray()) {
            for (JsonElement el : root.getAsJsonArray("weapons")) {
                weaponIds.add(el.getAsString());
            }
        }
        List<String> classes = new ArrayList<>();
        if (root.has("classes") && root.get("classes").isJsonArray()) {
            JsonArray arr = root.getAsJsonArray("classes");
            for (JsonElement el : arr) {
                if (el.isJsonObject() && el.getAsJsonObject().has("name")) {
                    classes.add(el.getAsJsonObject().get("name").getAsString());
                }
            }
        }
        Map<String, Integer> modes = new LinkedHashMap<>();
        if (root.has("gamemodes") && root.get("gamemodes").isJsonObject()) {
            for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("gamemodes").entrySet()) {
                modes.put(e.getKey(), e.getValue().getAsInt());
            }
        }
        return new GameConfig(id, roundLength, List.copyOf(weaponIds), List.copyOf(classes), Collections.unmodifiableMap(modes));
    }

    @Nullable
    public static FiskTagWeaponDef getWeapon(String id) {
        if (WEAPONS.isEmpty()) loadFromClasspath();
        return id == null ? null : WEAPONS.get(id);
    }

    public static Collection<FiskTagWeaponDef> getAllWeapons() {
        if (WEAPONS.isEmpty()) loadFromClasspath();
        return WEAPONS.values();
    }

    @Nullable
    public static GameConfig getConfig(String id) {
        if (CONFIGS.isEmpty()) loadFromClasspath();
        return CONFIGS.get(id);
    }

    @Nullable
    private static String readResource(String path) throws IOException {
        try (InputStream is = FiskTagConfigRegistry.class.getClassLoader().getResourceAsStream(path)) {
            return is == null ? null : new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /** A sound event's sounds; the looped ones stop by their own conditions. */
    private static List<String> sounds(JsonObject root, String trigger) {
        List<String> out = new ArrayList<>();
        if (root.has("soundEvents") && root.getAsJsonObject("soundEvents").has(trigger)) {
            var sounds = root.getAsJsonObject("soundEvents").get(trigger);
            if (sounds.isJsonArray()) {
                sounds.getAsJsonArray().forEach(s -> out.add(s.getAsString()));
            } else {
                out.add(sounds.getAsString());
            }
        }
        return out;
    }
}
