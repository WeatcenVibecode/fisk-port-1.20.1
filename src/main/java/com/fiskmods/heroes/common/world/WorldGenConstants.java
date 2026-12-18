package com.fiskmods.heroes.common.world;

import com.fiskmods.heroes.FiskHeroesMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

import java.util.List;
import java.util.Set;

/**
 * Canonical block IDs, feature resource keys, and generation parameters for
 * Fisk's Superheroes 1.20.1 data-driven ore and nexus worldgen.
 */
public final class WorldGenConstants {
    public static final String TUTRIDIUM_ORE_ID = "fiskheroes:tutridium_ore";
    public static final String DEEPSLATE_TUTRIDIUM_ORE_ID = "fiskheroes:deepslate_tutridium_ore";
    public static final String VIBRANIUM_ORE_ID = "fiskheroes:vibranium_ore";
    public static final String DEEPSLATE_VIBRANIUM_ORE_ID = "fiskheroes:deepslate_vibranium_ore";
    public static final String ETERNIUM_ORE_ID = "fiskheroes:eternium_ore";
    public static final String DEEPSLATE_ETERNIUM_ORE_ID = "fiskheroes:deepslate_eternium_ore";
    public static final String DWARF_STAR_ORE_ID = "fiskheroes:dwarf_star_ore";
    public static final String DEEPSLATE_DWARF_STAR_ORE_ID = "fiskheroes:deepslate_dwarf_star_ore";
    public static final String OLIVINE_ORE_ID = "fiskheroes:olivine_ore";
    public static final String DEEPSLATE_OLIVINE_ORE_ID = "fiskheroes:deepslate_olivine_ore";
    public static final String NEXUS_SOIL_ID = "fiskheroes:nexus_soil";

    public static final Set<String> CANONICAL_BLOCK_IDS = Set.of(
            TUTRIDIUM_ORE_ID,
            DEEPSLATE_TUTRIDIUM_ORE_ID,
            VIBRANIUM_ORE_ID,
            DEEPSLATE_VIBRANIUM_ORE_ID,
            ETERNIUM_ORE_ID,
            DEEPSLATE_ETERNIUM_ORE_ID,
            DWARF_STAR_ORE_ID,
            DEEPSLATE_DWARF_STAR_ORE_ID,
            OLIVINE_ORE_ID,
            DEEPSLATE_OLIVINE_ORE_ID,
            NEXUS_SOIL_ID
    );

    public static final List<String> FEATURE_NAMES = List.of(
            "tutridium_ore",
            "vibranium_ore",
            "eternium_ore",
            "dwarf_star_ore",
            "olivine_ore",
            "nexus_soil"
    );

    public static final ResourceLocation FEATURE_TUTRIDIUM_ORE = featureId("tutridium_ore");
    public static final ResourceLocation FEATURE_VIBRANIUM_ORE = featureId("vibranium_ore");
    public static final ResourceLocation FEATURE_ETERNIUM_ORE = featureId("eternium_ore");
    public static final ResourceLocation FEATURE_DWARF_STAR_ORE = featureId("dwarf_star_ore");
    public static final ResourceLocation FEATURE_OLIVINE_ORE = featureId("olivine_ore");
    public static final ResourceLocation FEATURE_NEXUS_SOIL = featureId("nexus_soil");

    public record OreSpec(String featureName, String stoneBlockId, String deepslateOrAltBlockId, int veinSize, int count, int minY, int maxY) {}

    public static final List<OreSpec> ORE_SPECS = List.of(
            new OreSpec("tutridium_ore", TUTRIDIUM_ORE_ID, DEEPSLATE_TUTRIDIUM_ORE_ID, 5, 4, -64, 16),
            new OreSpec("vibranium_ore", VIBRANIUM_ORE_ID, DEEPSLATE_VIBRANIUM_ORE_ID, 6, 5, -48, 48),
            new OreSpec("eternium_ore", ETERNIUM_ORE_ID, DEEPSLATE_ETERNIUM_ORE_ID, 4, 3, -64, 0),
            new OreSpec("dwarf_star_ore", DWARF_STAR_ORE_ID, DEEPSLATE_DWARF_STAR_ORE_ID, 4, 4, -64, 24),
            new OreSpec("olivine_ore", OLIVINE_ORE_ID, DEEPSLATE_OLIVINE_ORE_ID, 7, 7, -32, 48),
            new OreSpec("nexus_soil", NEXUS_SOIL_ID, NEXUS_SOIL_ID, 10, 3, -64, 48)
    );

    private WorldGenConstants() {}

    public static ResourceLocation featureId(String name) {
        return ResourceLocation.tryBuild(FiskHeroesMod.MOD_ID, name);
    }

    public static ResourceKey<ConfiguredFeature<?, ?>> configuredKey(String name) {
        return ResourceKey.create(Registries.CONFIGURED_FEATURE, featureId(name));
    }

    public static ResourceKey<PlacedFeature> placedKey(String name) {
        return ResourceKey.create(Registries.PLACED_FEATURE, featureId(name));
    }
}
