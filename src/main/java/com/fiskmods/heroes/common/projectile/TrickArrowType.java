package com.fiskmods.heroes.common.projectile;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Canonical trick arrow variants supported by {@link TrickArrowEntity}.
 * Includes both classic FiskHeroes arrow types and general superhero trick arrow categories.
 */
public enum TrickArrowType {
    NORMAL("normal", 2.0f, 0.0f, false, false, 0xD8C8A8),
    EXPLOSIVE("explosive", 2.5f, 2.5f, false, false, 0xE04826, "detonator_explosive"),
    FIRE("fire", 2.5f, 1.5f, false, false, 0xFF6A00, "fire_charge"),
    FROST("frost", 2.5f, 2.5f, false, false, 0x6EE7FF, "ice", "cryo", "cold"),
    SMOKE("smoke", 1.5f, 4.0f, false, false, 0x7A7E85, "smoke_bomb"),
    GRAPPLE("grapple", 1.5f, 0.0f, false, false, 0x9CA3AF, "grappling_hook"),
    EMP("emp", 2.0f, 4.5f, false, false, 0x38BDF8, "pulse", "shock"),
    KRYPTONITE("kryptonite", 3.5f, 3.0f, false, true, 0x39FF14, "tutridium"),
    SONIC("sonic", 2.5f, 4.5f, false, false, 0xC084FC, "canary"),
    TRIPLE("triple", 2.0f, 0.0f, true, false, 0x22C55E),
    TRIPLE_EXPLOSIVE("triple_explosive", 2.5f, 2.2f, true, false, 0xF97316),
    ENDER_PEARL("ender_pearl", 1.0f, 0.0f, false, false, 0x10B981, "pearl", "teleport"),
    DETONATOR("detonator", 1.5f, 3.0f, false, false, 0xEF4444),
    BOXING_GLOVE("boxing_glove", 4.0f, 0.0f, false, false, 0xDC2626, "glove"),
    VINE("vine", 1.5f, 2.0f, false, false, 0x16A34A, "snare"),
    SLIME("slime", 2.0f, 0.0f, false, false, 0x84CC16, "bounce"),
    TORCH("torch", 1.5f, 0.0f, false, false, 0xFACC15),
    VIBRANIUM("vibranium", 4.0f, 0.0f, false, true, 0x6366F1),
    CARROT("carrot", 2.0f, 0.0f, false, false, 0xF59E0B),
    FIREWORK("firework", 2.0f, 0.0f, false, false, 0xEF4444),
    CACTUS("cactus", 2.0f, 2.0f, false, false, 0x3F7D20),
    PHANTOM("phantom", 1.0f, 0.0f, false, false, 0xD1D5DB),
    PUFFERFISH("pufferfish", 1.2f, 0.0f, false, false, 0xEAB308),
    EXPLOSIVE_PUFFERFISH("explosive_pufferfish", 1.2f, 1.5f, false, false, 0xCA8A04),
    EXCESSIVE("excessive", 2.4f, 0.0f, false, false, 0x7C3AED),
    GROSS("gross", 1.5f, 0.0f, false, false, 0x65A30D),
    GLITCH("glitch", 2.0f, 0.0f, false, false, 0x22D3EE),
    BLAZE("blaze", 2.0f, 0.0f, false, false, 0xFB923C),
    FIREBALL("fireball", 2.0f, 2.0f, false, false, 0xEA580C),
    VIAL("vial", 1.0f, 0.0f, false, false, 0x8B5CF6);

    private static final Map<String, TrickArrowType> BY_NAME;

    static {
        Map<String, TrickArrowType> map = new HashMap<>();
        for (TrickArrowType type : values()) {
            map.put(type.id, type);
            map.put(type.name().toLowerCase(Locale.ROOT), type);
            for (String alias : type.aliases) {
                map.put(alias.toLowerCase(Locale.ROOT), type);
            }
        }
        BY_NAME = Collections.unmodifiableMap(map);
    }

    private final String id;
    private final float baseDamage;
    private final float effectRadius;
    private final boolean tripleVolley;
    private final boolean armorPiercing;
    private final int color;
    private final String[] aliases;

    TrickArrowType(
            String id,
            float baseDamage,
            float effectRadius,
            boolean tripleVolley,
            boolean armorPiercing,
            int color,
            String... aliases
    ) {
        this.id = id;
        this.baseDamage = baseDamage;
        this.effectRadius = effectRadius;
        this.tripleVolley = tripleVolley;
        this.armorPiercing = armorPiercing;
        this.color = color;
        this.aliases = aliases;
    }

    public String getId() {
        return id;
    }

    public float getBaseDamage() {
        return baseDamage;
    }

    public float getEffectRadius() {
        return effectRadius;
    }

    public boolean isTripleVolley() {
        return tripleVolley;
    }

    public boolean isArmorPiercing() {
        return armorPiercing;
    }

    public int getColor() {
        return color;
    }

    public boolean isExplosive() {
        return this == EXPLOSIVE || this == TRIPLE_EXPLOSIVE || this == DETONATOR;
    }

    public static TrickArrowType byName(@Nullable String name) {
        if (name == null || name.isBlank()) {
            return NORMAL;
        }
        String normalized = name.trim().toLowerCase(Locale.ROOT);
        if (normalized.startsWith("fiskheroes:")) {
            normalized = normalized.substring("fiskheroes:".length());
        }
        if (normalized.startsWith("arrow_")) {
            normalized = normalized.substring("arrow_".length());
        }
        return BY_NAME.getOrDefault(normalized, NORMAL);
    }
}
