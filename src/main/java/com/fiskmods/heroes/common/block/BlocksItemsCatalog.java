package com.fiskmods.heroes.common.block;

import java.util.List;

/**
 * Canonical block and item ID catalog for Workstream 3 (shared with worldgen and tests).
 */
public final class BlocksItemsCatalog {
    public static final List<String> CANONICAL_WORLDGEN_BLOCKS = List.of(
            "tutridium_ore",
            "deepslate_tutridium_ore",
            "vibranium_ore",
            "deepslate_vibranium_ore",
            "eternium_ore",
            "deepslate_eternium_ore",
            "dwarf_star_ore",
            "deepslate_dwarf_star_ore",
            "olivine_ore",
            "deepslate_olivine_ore",
            "nexus_soil"
    );

    public static final List<String> EXTRA_ORE_AND_STORAGE_BLOCKS = List.of(
            "titanium_ore",
            "deepslate_titanium_ore",
            "tutridium_block",
            "vibranium_block",
            "eternium_block",
            "supercharged_eternium",
            "dwarf_star_block",
            "olivine_block",
            "radiant_olivine_block",
            "titanium_block",
            "gold_titanium_block",
            "iridescent_gold_block"
    );

    public static final List<String> WORKSTATION_AND_DISPLAY_BLOCKS = List.of(
            "suit_fabricator",
            "cosmic_suit_fabricator",
            "display_stand",
            "display_case",
            "holographic_display_stand"
    );

    public static final List<String> MATERIAL_ITEMS = List.of(
            "tutridium_gem",
            "raw_tutrite",
            "vibranium_ingot",
            "vibranium_nugget",
            "raw_vibranium",
            "eternium_shard",
            "dwarf_star_alloy",
            "raw_dwarf_star",
            "olivine",
            "olivine_dust",
            "radiant_olivine_dust",
            "titanium_ingot",
            "titanium_nugget",
            "gold_titanium_ingot",
            "gold_titanium_nugget",
            "iridescent_gold",
            "suit_core",
            "subatomic_battery",
            "tachyon_battery",
            "heart_shaped_herb",
            "handle",
            "gun_base",
            "rifle_base",
            "vibranium_disc"
    );

    public static final List<String> WEAPON_ITEMS = List.of(
            "captain_americas_shield",
            "compound_bow",
            "quiver",
            "grappling_gun",
            "cold_gun",
            "heat_gun",
            "chronos_rifle",
            "rip_hunters_gun",
            "katana",
            "chokuto",
            "bo_staff",
            "scimitar",
            "ruptures_scythe",
            "tactical_tonfa",
            "desert_eagle",
            "beretta_93r",
            "flash_ring"
    );

    private BlocksItemsCatalog() {}
}
