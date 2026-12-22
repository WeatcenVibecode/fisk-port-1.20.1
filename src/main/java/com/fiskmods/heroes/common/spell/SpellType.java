package com.fiskmods.heroes.common.spell;

import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;

/** Original {@code SpellType}. The order is the original one: it picks the icon in {@code icons.png}. */
public enum SpellType {
    EARTH_SWALLOWING(800, "wwadsw", true),
    ATMOSPHERIC(20, "awds", true),
    DUPLICATION(1200, "adadaswad", false),
    WHIP(50, "wssds", true),
    BLINDNESS(100, "ssda", true),
    DRONES(600, "dwasdsa", false);

    public final int cooldown;
    public final String sequence;
    public final boolean duplicatesUse;

    SpellType(int cooldown, String sequence, boolean duplicatesUse) {
        this.cooldown = cooldown;
        this.sequence = sequence;
        this.duplicatesUse = duplicatesUse;
    }

    public String id() {
        return "fiskheroes:" + name().toLowerCase(java.util.Locale.ROOT);
    }

    public String translationKey() {
        return "spell." + id().replace(':', '.') + ".name";
    }

    public String cooldownKey() {
        return "fiskheroes:spell_cd/" + id();
    }

    @Nullable
    public static SpellType byId(String id) {
        for (SpellType type : values()) {
            if (type.id().equals(id)) {
                return type;
            }
        }
        return null;
    }
}
