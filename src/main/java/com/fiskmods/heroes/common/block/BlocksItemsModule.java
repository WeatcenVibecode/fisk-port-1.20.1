package com.fiskmods.heroes.common.block;

import java.util.stream.IntStream;
import net.minecraft.world.flag.FeatureFlags;
import com.fiskmods.heroes.common.item.SuitUpgradeItem;
import com.fiskmods.heroes.common.container.SuitAugmentorMenu;
import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.client.gui.fabricator.FabricatorClientScreens;
import com.fiskmods.heroes.common.container.DisplayStandMenu;
import com.fiskmods.heroes.common.container.FabricatorActionPacket;
import com.fiskmods.heroes.common.container.SuitFabricatorMenu;
import com.fiskmods.heroes.common.item.weapons.BallisticGunItem;
import com.fiskmods.heroes.common.item.weapons.CapsShieldItem;
import com.fiskmods.heroes.common.item.weapons.ChronosRifleItem;
import com.fiskmods.heroes.common.item.weapons.ColdGunItem;
import com.fiskmods.heroes.common.item.weapons.CompoundBowItem;
import com.fiskmods.heroes.common.item.weapons.DualWieldSwordItem;
import com.fiskmods.heroes.common.item.weapons.FlashRingItem;
import com.fiskmods.heroes.common.item.weapons.GrapplingGunItem;
import com.fiskmods.heroes.common.item.weapons.HeatGunItem;
import com.fiskmods.heroes.common.item.weapons.QuiverItem;
import com.fiskmods.heroes.common.item.weapons.TacticalTonfaItem;
import com.fiskmods.heroes.common.recipe.FabricatorRecipeRegistry;
import com.fiskmods.heroes.common.recipe.SuitFabricatorRecipe;
import com.fiskmods.heroes.common.tileentity.DisplayStandBlockEntity;
import com.fiskmods.heroes.common.tileentity.SuitFabricatorBlockEntity;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;
import java.util.Optional;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * Central registration module for Workstream 3: blocks, ores, materials, weapons,
 * block entities, container menus, custom fabricator recipes, and client screens.
 */
public final class BlocksItemsModule {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, FiskHeroesMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, FiskHeroesMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, FiskHeroesMod.MOD_ID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, FiskHeroesMod.MOD_ID);
    public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES = DeferredRegister.create(ForgeRegistries.RECIPE_TYPES, FiskHeroesMod.MOD_ID);
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS = DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, FiskHeroesMod.MOD_ID);

    // ===== Canonical Ores & Worldgen Blocks =====
    public static final RegistryObject<Block> TUTRIDIUM_ORE = registerBlock("tutridium_ore",
            () -> new DropExperienceBlock(oreProps(MapColor.STONE, SoundType.STONE, 4.0f, 6.0f, 0), UniformInt.of(3, 7)));
    public static final RegistryObject<Block> DEEPSLATE_TUTRIDIUM_ORE = registerBlock("deepslate_tutridium_ore",
            () -> new DropExperienceBlock(oreProps(MapColor.DEEPSLATE, SoundType.DEEPSLATE, 5.5f, 6.0f, 0), UniformInt.of(3, 7)));

    public static final RegistryObject<Block> VIBRANIUM_ORE = registerBlock("vibranium_ore",
            () -> new Block(oreProps(MapColor.STONE, SoundType.STONE, 5.0f, 12.0f, 0)));
    public static final RegistryObject<Block> DEEPSLATE_VIBRANIUM_ORE = registerBlock("deepslate_vibranium_ore",
            () -> new Block(oreProps(MapColor.DEEPSLATE, SoundType.DEEPSLATE, 6.5f, 12.0f, 0)));

    public static final RegistryObject<Block> ETERNIUM_ORE = registerBlock("eternium_ore",
            () -> new DropExperienceBlock(oreProps(MapColor.STONE, SoundType.STONE, 6.0f, 10.0f, 7), UniformInt.of(5, 10)));
    public static final RegistryObject<Block> DEEPSLATE_ETERNIUM_ORE = registerBlock("deepslate_eternium_ore",
            () -> new DropExperienceBlock(oreProps(MapColor.DEEPSLATE, SoundType.DEEPSLATE, 7.5f, 10.0f, 7), UniformInt.of(5, 10)));

    public static final RegistryObject<Block> DWARF_STAR_ORE = registerBlock("dwarf_star_ore",
            () -> new Block(oreProps(MapColor.STONE, SoundType.STONE, 5.5f, 10.0f, 0)));
    public static final RegistryObject<Block> DEEPSLATE_DWARF_STAR_ORE = registerBlock("deepslate_dwarf_star_ore",
            () -> new Block(oreProps(MapColor.DEEPSLATE, SoundType.DEEPSLATE, 7.0f, 10.0f, 0)));

    public static final RegistryObject<Block> OLIVINE_ORE = registerBlock("olivine_ore",
            () -> new DropExperienceBlock(oreProps(MapColor.STONE, SoundType.STONE, 3.0f, 4.5f, 0), UniformInt.of(2, 5)));
    public static final RegistryObject<Block> DEEPSLATE_OLIVINE_ORE = registerBlock("deepslate_olivine_ore",
            () -> new DropExperienceBlock(oreProps(MapColor.DEEPSLATE, SoundType.DEEPSLATE, 4.5f, 4.5f, 0), UniformInt.of(2, 5)));

    public static final RegistryObject<Block> TITANIUM_ORE = registerBlock("titanium_ore",
            () -> new Block(oreProps(MapColor.STONE, SoundType.STONE, 3.5f, 5.0f, 0)));
    public static final RegistryObject<Block> DEEPSLATE_TITANIUM_ORE = registerBlock("deepslate_titanium_ore",
            () -> new Block(oreProps(MapColor.DEEPSLATE, SoundType.DEEPSLATE, 5.0f, 5.0f, 0)));

    public static final RegistryObject<Block> LUNAR_ROCK = registerBlock("lunar_rock",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.STONE).sound(SoundType.STONE).strength(1.5f, 10f).requiresCorrectToolForDrops()));
    public static final RegistryObject<Block> COBBLED_LUNAR_ROCK = registerBlock("cobbled_lunar_rock",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.STONE).sound(SoundType.STONE).strength(2f, 10f).requiresCorrectToolForDrops()));
    public static final RegistryObject<Block> LUNAR_SOIL = registerBlock("lunar_soil",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.STONE).sound(SoundType.GRAVEL).strength(0.6f, 0.6f)));
    public static final RegistryObject<Block> COMPACTED_LUNAR_SOIL = registerBlock("compacted_lunar_soil",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.STONE).sound(SoundType.STONE).strength(1f, 5f).requiresCorrectToolForDrops()));
    public static final RegistryObject<Block> LUNAR_IRON_ORE = registerBlock("lunar_iron_ore",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.STONE).sound(SoundType.STONE).strength(3f, 5f).requiresCorrectToolForDrops()));
    public static final RegistryObject<Block> LUNAR_TITANIUM_ORE = registerBlock("lunar_titanium_ore",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.STONE).sound(SoundType.STONE).strength(3f, 5f).requiresCorrectToolForDrops()));
    public static final RegistryObject<Block> LUNAR_REDSTONE_ORE = registerBlock("lunar_redstone_ore",
            () -> new net.minecraft.world.level.block.RedStoneOreBlock(BlockBehaviour.Properties.of().mapColor(MapColor.STONE)
                    .sound(SoundType.STONE).strength(3f, 5f).requiresCorrectToolForDrops().randomTicks()
                    .lightLevel(state -> state.getValue(net.minecraft.world.level.block.RedStoneOreBlock.LIT) ? 9 : 0)));
    public static final RegistryObject<Block> LUNAR_OLIVINE_ORE = registerBlock("lunar_olivine_ore",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.STONE).sound(SoundType.STONE).strength(3f, 5f).requiresCorrectToolForDrops()));

    public static final RegistryObject<Block> QUANTUM_MATTER = registerBlock("quantum_matter",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).sound(SoundType.METAL).strength(3.0f, 5.0f)));
    public static final RegistryObject<Block> UNSTABLE_QUANTUM_MATTER = registerBlock("unstable_quantum_matter",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GREEN).sound(SoundType.METAL)
                    .strength(3.0f, 5.0f).lightLevel(s -> 5)));
    public static final RegistryObject<Block> TACHYONIC_PARTICLE_CORE = registerBlock("tachyonic_particle_core",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).sound(SoundType.METAL)
                    .strength(3.0f, 5.0f).lightLevel(s -> 5)));
    /** The way out of the quantum realm: walked into, not mined. */
    public static final RegistryObject<Block> DENSITY_ANOMALY = registerBlock("density_anomaly",
            () -> new com.fiskmods.heroes.common.world.moon.DensityAnomalyBlock(BlockBehaviour.Properties.of()
                    .noCollission().noOcclusion().strength(-1.0f, 6000000.0f).sound(SoundType.GLASS).lightLevel(s -> 15)));

    public static final RegistryObject<Block> ALLOY_SMELTERY = registerBlock("alloy_smeltery",
            () -> new com.fiskmods.heroes.common.block.alloy.AlloySmelteryBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE).sound(SoundType.METAL).strength(5.0f, 10.0f).requiresCorrectToolForDrops()
                    .lightLevel(s -> s.getValue(com.fiskmods.heroes.common.block.alloy.AlloySmelteryBlock.LIT) ? 7 : 0)));
    public static final RegistryObject<Block> TUTRITE_ORE = registerBlock("tutrite_ore",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).strength(3.0f, 5.0f)
                    .requiresCorrectToolForDrops()));

    private static BlockBehaviour.Properties stoneLike(float hardness, float resistance) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.STONE).sound(SoundType.STONE)
                .strength(hardness, resistance).requiresCorrectToolForDrops();
    }

    private static RegistryObject<Block> decorBlock(String name, float hardness, float resistance) {
        return registerBlock(name, () -> new Block(stoneLike(hardness, resistance)));
    }

    private static RegistryObject<Block> stairBlock(String name, RegistryObject<Block> base, float hardness, float resistance) {
        return registerBlock(name, () -> new net.minecraft.world.level.block.StairBlock(
                () -> base.get().defaultBlockState(), stoneLike(hardness, resistance)));
    }

    private static RegistryObject<Block> slabBlock(String name, float hardness, float resistance) {
        return registerBlock(name, () -> new net.minecraft.world.level.block.SlabBlock(stoneLike(hardness, resistance)));
    }

    public static final RegistryObject<Block> CRYSTALLINE_TUTRITE_BLOCK = decorBlock("crystalline_tutrite_block", 5.0f, 10.0f);
    public static final RegistryObject<Block> PACKED_OLIVINE = decorBlock("packed_olivine", 2.0f, 5.0f);
    public static final RegistryObject<Block> ETERNIUM_STONE = decorBlock("eternium_stone", 5.0f, 3000.0f);
    public static final RegistryObject<Block> TUTRIDIUM_STONE = decorBlock("tutridium_stone", 3.0f, 5.0f);
    public static final RegistryObject<Block> NEXUS_BRICKS = decorBlock("nexus_bricks", 3.0f, 100.0f);
    public static final RegistryObject<Block> QUANTUM_MATTER_BRICKS = decorBlock("quantum_matter_bricks", 3.0f, 10.0f);
    public static final RegistryObject<Block> UNSTABLE_QUANTUM_MATTER_BRICKS = decorBlock("unstable_quantum_matter_bricks", 3.0f, 10.0f);
    public static final RegistryObject<Block> LUNAR_ROCK_BRICKS = decorBlock("lunar_rock_bricks", 1.5f, 10.0f);
    public static final RegistryObject<Block> POLISHED_LUNAR_ROCK = decorBlock("polished_lunar_rock", 1.5f, 10.0f);
    public static final RegistryObject<Block> CHISELED_LUNAR_ROCK_BRICKS = decorBlock("chiseled_lunar_rock_bricks", 1.5f, 10.0f);
    public static final RegistryObject<Block> NEXUS_BRICK_STAIRS = stairBlock("nexus_brick_stairs", NEXUS_BRICKS, 3.0f, 100.0f);
    public static final RegistryObject<Block> NEXUS_BRICK_SLAB = slabBlock("nexus_brick_slab", 3.0f, 100.0f);
    public static final RegistryObject<Block> QUANTUM_MATTER_BRICK_STAIRS = stairBlock("quantum_matter_brick_stairs", QUANTUM_MATTER_BRICKS, 3.0f, 10.0f);
    public static final RegistryObject<Block> QUANTUM_MATTER_BRICK_SLAB = slabBlock("quantum_matter_brick_slab", 3.0f, 10.0f);
    public static final RegistryObject<Block> LUNAR_ROCK_BRICK_STAIRS = stairBlock("lunar_rock_brick_stairs", LUNAR_ROCK_BRICKS, 1.5f, 10.0f);
    public static final RegistryObject<Block> LUNAR_ROCK_BRICK_SLAB = slabBlock("lunar_rock_brick_slab", 1.5f, 10.0f);
    public static final RegistryObject<Block> COBBLED_LUNAR_ROCK_STAIRS = stairBlock("cobbled_lunar_rock_stairs", COBBLED_LUNAR_ROCK, 2.0f, 10.0f);
    public static final RegistryObject<Block> COBBLED_LUNAR_ROCK_SLAB = slabBlock("cobbled_lunar_rock_slab", 2.0f, 10.0f);

    public static final RegistryObject<Block> HEART_SHAPED_HERB_PLANT = BLOCKS.register("heart_shaped_herb_plant",
            () -> new HeartShapedHerbBlock(BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollission()
                    .instabreak().sound(SoundType.CROP).offsetType(BlockBehaviour.OffsetType.XZ)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));

    public static final RegistryObject<Block> MOONSHROOM = registerBlock("moonshroom",
            () -> new com.fiskmods.heroes.common.world.moon.MoonshroomBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.PLANT).noCollission().instabreak().sound(SoundType.GRASS).lightLevel(s -> 7)));
    public static final RegistryObject<Block> MOONSHROOM_CAP = registerBlock("moonshroom_cap",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GREEN).sound(SoundType.WOOD).strength(0.2f, 0.2f).lightLevel(s -> 11)));
    public static final RegistryObject<Block> MOONSHROOM_STEM = registerBlock("moonshroom_stem",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GREEN).sound(SoundType.WOOD).strength(0.2f, 0.2f).lightLevel(s -> 0)));
    public static final RegistryObject<Block> MOONSHROOM_BRICKS = registerBlock("moonshroom_bricks",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GREEN).sound(SoundType.WOOD).strength(0.4f, 2.0f).lightLevel(s -> 0)));
    public static final RegistryObject<Block> MOONSHROOM_BRICK_STAIRS = registerBlock("moonshroom_brick_stairs",
            () -> new net.minecraft.world.level.block.StairBlock(() -> MOONSHROOM_BRICKS.get().defaultBlockState(),
                    BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GREEN).sound(SoundType.WOOD).strength(0.4f, 2.0f).lightLevel(s -> 0)));
    public static final RegistryObject<Block> MOONSHROOM_BRICK_SLAB = registerBlock("moonshroom_brick_slab",
            () -> new net.minecraft.world.level.block.SlabBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GREEN).sound(SoundType.WOOD).strength(0.4f, 2.0f).lightLevel(s -> 0)));

    public static final RegistryObject<Block> WEAPON_CRATE = registerBlock("weapon_crate",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.METAL)
                    .strength(4.0f, 200.0f).requiresCorrectToolForDrops()));

    public static final RegistryObject<Block> NEXUS_SOIL = registerBlock("nexus_soil",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).sound(SoundType.GRAVEL).strength(2.5f, 6.0f).lightLevel(s -> 4)));

    // ===== Storage & Special Blocks =====
    public static final RegistryObject<Block> TUTRIDIUM_BLOCK = registerBlock("tutridium_block",
            () -> new Block(metalBlockProps(MapColor.EMERALD, 6.0f, 10.0f, 0)));
    public static final RegistryObject<Block> VIBRANIUM_BLOCK = registerBlock("vibranium_block",
            () -> new Block(metalBlockProps(MapColor.COLOR_BLUE, 8.0f, 20.0f, 0)));
    public static final RegistryObject<Block> ETERNIUM_BLOCK = registerBlock("eternium_block",
            () -> new Block(metalBlockProps(MapColor.COLOR_LIGHT_BLUE, 8.0f, 15.0f, 9)));
    public static final RegistryObject<Block> SUPERCHARGED_ETERNIUM = registerBlock("supercharged_eternium",
            () -> new Block(metalBlockProps(MapColor.COLOR_CYAN, 10.0f, 20.0f, 15)));
    public static final RegistryObject<Block> DWARF_STAR_BLOCK = registerBlock("dwarf_star_block",
            () -> new Block(metalBlockProps(MapColor.COLOR_LIGHT_GRAY, 8.0f, 15.0f, 0)));
    public static final RegistryObject<Block> OLIVINE_BLOCK = registerBlock("olivine_block",
            () -> new Block(metalBlockProps(MapColor.COLOR_LIGHT_GREEN, 4.0f, 6.0f, 0)));
    public static final RegistryObject<Block> RADIANT_OLIVINE_BLOCK = registerBlock("radiant_olivine_block",
            () -> new Block(metalBlockProps(MapColor.COLOR_LIGHT_GREEN, 4.5f, 6.0f, 10)));
    public static final RegistryObject<Block> TITANIUM_BLOCK = registerBlock("titanium_block",
            () -> new Block(metalBlockProps(MapColor.METAL, 5.0f, 8.0f, 0)));
    public static final RegistryObject<Block> GOLD_TITANIUM_BLOCK = registerBlock("gold_titanium_block",
            () -> new Block(metalBlockProps(MapColor.GOLD, 5.5f, 9.0f, 0)));
    public static final RegistryObject<Block> IRIDESCENT_GOLD_BLOCK = registerBlock("iridescent_gold_block",
            () -> new Block(metalBlockProps(MapColor.GOLD, 6.0f, 10.0f, 6)));

    // ===== Workstations & Display Blocks =====
    public static final RegistryObject<Block> SUIT_AUGMENTOR = registerBlock("suit_augmentor",
            () -> new SuitAugmentorBlock(metalBlockProps(MapColor.METAL, 3.0f, 5.0f, 0)));
    public static final RegistryObject<Block> SUIT_FABRICATOR = registerFabricator("suit_fabricator",
            () -> new SuitFabricatorBlock(metalBlockProps(MapColor.METAL, 4.0f, 8.0f, 3).noOcclusion()));
    public static final RegistryObject<Block> COSMIC_SUIT_FABRICATOR = registerFabricator("cosmic_suit_fabricator",
            () -> new CosmicSuitFabricatorBlock(metalBlockProps(MapColor.COLOR_PURPLE, 5.5f, 12.0f, 8).noOcclusion()));
    public static final RegistryObject<Block> DISPLAY_STAND = registerStand("display_stand",
            MapColor.WOOL, net.minecraft.world.level.block.SoundType.WOOL);
    public static final RegistryObject<Block> GLASS_DISPLAY_STAND = registerStand("glass_display_stand",
            MapColor.NONE, net.minecraft.world.level.block.SoundType.GLASS);
    public static final RegistryObject<Block> CLAY_DISPLAY_STAND = registerStand("clay_display_stand",
            MapColor.CLAY, net.minecraft.world.level.block.SoundType.STONE);
    public static final RegistryObject<Block> WOOD_DISPLAY_STAND = registerStand("wood_display_stand",
            MapColor.WOOD, net.minecraft.world.level.block.SoundType.WOOD);

    private static RegistryObject<Block> registerStand(String name, MapColor color,
                                                       net.minecraft.world.level.block.SoundType sound) {
        RegistryObject<Block> block = BLOCKS.register(name, () -> new DisplayStandBlock(
                net.minecraft.world.level.block.state.BlockBehaviour.Properties.of().mapColor(color).strength(0.5f)
                        .sound(sound).noOcclusion(), false));
        registerItem(name, () -> new DisplayStandItem(block.get(), new Item.Properties()));
        return block;
    }
    public static final RegistryObject<Block> DISPLAY_CASE = registerBlock("display_case",
            () -> new DisplayCaseBlock(metalBlockProps(MapColor.QUARTZ, 2.5f, 5.0f, 2).noOcclusion()));
    public static final RegistryObject<Block> HOLOGRAPHIC_DISPLAY_STAND = registerBlock("holographic_display_stand",
            () -> new DisplayStandBlock(metalBlockProps(MapColor.COLOR_CYAN, 2.5f, 5.0f, 6).noOcclusion(), true));

    public static final RegistryObject<Item> MINI_SUIT = registerItem("mini_suit",
            () -> new com.fiskmods.heroes.common.item.MiniSuitItem(new Item.Properties()));

    public static final RegistryObject<Block> TREADMILL = BLOCKS.register("treadmill",
            () -> new com.fiskmods.heroes.common.treadmill.TreadmillBlock(net.minecraft.world.level.block.state.BlockBehaviour
                    .Properties.of().mapColor(MapColor.METAL).strength(5.0f, 6.0f).noOcclusion()
                    .sound(net.minecraft.world.level.block.SoundType.METAL)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));
    public static final RegistryObject<Item> TREADMILL_ITEM = registerItem("treadmill",
            () -> new com.fiskmods.heroes.common.treadmill.TreadmillItem(TREADMILL.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<com.fiskmods.heroes.common.treadmill.TreadmillBlockEntity>> TREADMILL_BE =
            BLOCK_ENTITIES.register("treadmill", () -> BlockEntityType.Builder.of(
                    com.fiskmods.heroes.common.treadmill.TreadmillBlockEntity::new, TREADMILL.get()).build(null));

    public static final RegistryObject<Block> CREETLE_JAR = BLOCKS.register("creetle_jar",
            () -> new com.fiskmods.heroes.common.creetle.CreetleJarBlock(net.minecraft.world.level.block.state.BlockBehaviour
                    .Properties.of().strength(0.3f).noOcclusion().sound(net.minecraft.world.level.block.SoundType.GLASS)));
    public static final RegistryObject<Item> CREETLE_JAR_ITEM = registerItem("creetle_jar",
            () -> new com.fiskmods.heroes.common.creetle.CreetleJarItem(CREETLE_JAR.get(), new Item.Properties().stacksTo(1)));
    public static final RegistryObject<BlockEntityType<com.fiskmods.heroes.common.creetle.CreetleJarBlockEntity>> CREETLE_JAR_BE =
            BLOCK_ENTITIES.register("creetle_jar", () -> BlockEntityType.Builder.of(
                    com.fiskmods.heroes.common.creetle.CreetleJarBlockEntity::new, CREETLE_JAR.get()).build(null));

    // ===== Pizza =====
    public static final RegistryObject<Block> TOMATO_PLANT = BLOCKS.register("tomato_plant",
            () -> new com.fiskmods.heroes.common.pizza.TomatoPlantBlock(net.minecraft.world.level.block.state.BlockBehaviour
                    .Properties.of().mapColor(MapColor.PLANT).noCollission().randomTicks().instabreak()
                    .sound(net.minecraft.world.level.block.SoundType.CROP)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));
    public static final RegistryObject<Item> TOMATO_SEEDS = registerItem("tomato_seeds",
            () -> new net.minecraft.world.item.ItemNameBlockItem(TOMATO_PLANT.get(), new Item.Properties()));
    public static final RegistryObject<Item> TOMATO = registerItem("tomato", () -> new Item(new Item.Properties()
            .food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(4).saturationMod(0.3f).build())));
    public static final RegistryObject<Item> ROTTEN_TOMATO = registerItem("rotten_tomato",
            () -> new com.fiskmods.heroes.common.pizza.RottenTomatoItem(new Item.Properties().stacksTo(16)));
    public static final RegistryObject<Item> TOMATO_SAUCE = registerItem("tomato_sauce",
            () -> new net.minecraft.world.item.BowlFoodItem(new Item.Properties().stacksTo(1)
                    .food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(5).saturationMod(0.6f).build())) {
                @Override
                public net.minecraft.world.item.UseAnim getUseAnimation(net.minecraft.world.item.ItemStack stack) {
                    return net.minecraft.world.item.UseAnim.DRINK;
                }
            });
    public static final RegistryObject<Item> PIZZA_DOUGH = registerItem("pizza_dough", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> PIZZA_BOTTOM = registerItem("pizza_bottom", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Block> MASONRY_OVEN = registerBlock("masonry_oven",
            () -> new com.fiskmods.heroes.common.pizza.MasonryOvenBlock(net.minecraft.world.level.block.state.BlockBehaviour
                    .Properties.of().mapColor(MapColor.COLOR_RED).strength(3.5f, 10.0f).requiresCorrectToolForDrops()
                    .noOcclusion().lightLevel(state -> state.getValue(
                            com.fiskmods.heroes.common.pizza.MasonryOvenBlock.LIT) ? 13 : 0)));
    public static final RegistryObject<Block> PIZZA = BLOCKS.register("pizza",
            () -> new com.fiskmods.heroes.common.pizza.PizzaBlock(net.minecraft.world.level.block.state.BlockBehaviour
                    .Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(0.5f).noOcclusion()
                    .sound(com.fiskmods.heroes.common.pizza.PizzaSounds.PIZZA)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));
    public static final RegistryObject<Item> PIZZA_ITEM = registerItem("pizza",
            () -> new com.fiskmods.heroes.common.pizza.PizzaItem(PIZZA.get(), new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Block> BOXED_PIZZA = BLOCKS.register("boxed_pizza",
            () -> new com.fiskmods.heroes.common.pizza.PizzaBoxBlock(net.minecraft.world.level.block.state.BlockBehaviour
                    .Properties.of().mapColor(MapColor.WOOD).strength(0.1f).noOcclusion()
                    .sound(net.minecraft.world.level.block.SoundType.WOOD)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));
    public static final RegistryObject<Item> BOXED_PIZZA_ITEM = registerItem("boxed_pizza",
            () -> new com.fiskmods.heroes.common.pizza.PizzaItem(BOXED_PIZZA.get(), new Item.Properties().stacksTo(4)));

    public static final RegistryObject<BlockEntityType<com.fiskmods.heroes.common.pizza.PizzaBlockEntity>> PIZZA_BE =
            BLOCK_ENTITIES.register("pizza", () -> BlockEntityType.Builder.of(
                    com.fiskmods.heroes.common.pizza.PizzaBlockEntity::new, PIZZA.get(), BOXED_PIZZA.get()).build(null));
    public static final RegistryObject<BlockEntityType<com.fiskmods.heroes.common.pizza.MasonryOvenBlockEntity>> MASONRY_OVEN_BE =
            BLOCK_ENTITIES.register("masonry_oven", () -> BlockEntityType.Builder.of(
                    com.fiskmods.heroes.common.pizza.MasonryOvenBlockEntity::new, MASONRY_OVEN.get()).build(null));

    // ===== Materials & Crafting Components =====
    public static final RegistryObject<Item> TUTRIDIUM_GEM = registerItem("tutridium_gem", () -> new Item(new Item.Properties()));
    public static final List<RegistryObject<Item>> SUIT_UPGRADES = IntStream.range(0, 5)
            .mapToObj(tier -> BlocksItemsModule.<Item>registerItem("suit_upgrade_" + tier,
                    () -> new SuitUpgradeItem(tier, new Item.Properties())))
            .toList();
    public static final RegistryObject<Item> RAW_TUTRIDIUM = registerItem("raw_tutrite", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> CRYSTALLINE_TUTRITE = registerItem("crystalline_tutrite", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> CREETLE_SHELL = registerItem("creetle_shell", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> CREETLE_CHIP = registerItem("creetle_chip", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> CREETLE_SPAWN_EGG = registerItem("creetle_spawn_egg",
            () -> new net.minecraftforge.common.ForgeSpawnEggItem(
                    com.fiskmods.heroes.common.entity.EntitiesWorldModule.CREETLE, 5915790, 5159568, new Item.Properties()));
    public static final RegistryObject<Item> MOONSHROOM_ROD = registerItem("moonshroom_rod", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> VELOCITY_NINE = registerItem("velocity_nine",
            () -> new com.fiskmods.heroes.common.speed.Velocity9.Drink(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> TACHYON_DEVICE = registerItem("tachyon_device", () -> tachyonDevice());
    public static final RegistryObject<Item> TACHYON_PROTOTYPE = registerItem("tachyon_prototype", () -> tachyonDevice());

    private static Item tachyonDevice() {
        return new com.fiskmods.heroes.common.speed.Tachyon.Device(new Item.Properties().stacksTo(1));
    }

    public static final RegistryObject<Block> BULLET_PRESS = BLOCKS.register("bullet_press",
            () -> new com.fiskmods.heroes.common.bullet.BulletPressBlock(
                    metalBlockProps(MapColor.METAL, 10.0f, 100.0f, 0).noOcclusion()));
    public static final RegistryObject<Item> BULLET_PRESS_ITEM = registerItem("bullet_press",
            () -> new net.minecraft.world.item.BlockItem(BULLET_PRESS.get(), new Item.Properties()) {
                @Override
                public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
                    consumer.accept(com.fiskmods.heroes.client.bullet.BulletClient.pressItem());
                }
            });
    public static final RegistryObject<Item> BULLET = registerItem("bullet",
            () -> new com.fiskmods.heroes.common.bullet.BulletItem(new Item.Properties()));
    public static final RegistryObject<Item> AMMO_BAG = registerItem("ammo_bag",
            () -> new com.fiskmods.heroes.common.bullet.AmmoBagItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<BlockEntityType<com.fiskmods.heroes.common.bullet.BulletPressBlockEntity>> BULLET_PRESS_BE =
            BLOCK_ENTITIES.register("bullet_press", () -> BlockEntityType.Builder.of(
                    com.fiskmods.heroes.common.bullet.BulletPressBlockEntity::new, BULLET_PRESS.get()).build(null));
    public static final RegistryObject<MenuType<com.fiskmods.heroes.common.bullet.BulletPressMenu>> BULLET_PRESS_MENU =
            MENUS.register("bullet_press", () -> new MenuType<>(com.fiskmods.heroes.common.bullet.BulletPressMenu::new,
                    FeatureFlags.DEFAULT_FLAGS));
    public static final RegistryObject<MenuType<com.fiskmods.heroes.common.bullet.AmmoBagMenu>> AMMO_BAG_MENU =
            MENUS.register("ammo_bag", () -> new MenuType<>(com.fiskmods.heroes.common.bullet.AmmoBagMenu::new,
                    FeatureFlags.DEFAULT_FLAGS));

    public static final RegistryObject<Item> VIBRANIUM_INGOT = registerItem("vibranium_ingot", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> VIBRANIUM_NUGGET = registerItem("vibranium_nugget", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> RAW_VIBRANIUM = registerItem("raw_vibranium", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ETERNIUM_SHARD = registerItem("eternium_shard", () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static final RegistryObject<Item> DWARF_STAR_ALLOY = registerItem("dwarf_star_alloy", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> RAW_DWARF_STAR = registerItem("raw_dwarf_star", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> OLIVINE = registerItem("olivine", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> OLIVINE_DUST = registerItem("olivine_dust", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Block> RADIANT_OLIVINE_SMEAR = BLOCKS.register("radiant_olivine_smear",
            () -> new OlivineSmearBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).noCollission()
                    .instabreak().replaceable().lightLevel(state -> 11).emissiveRendering((state, level, pos) -> true)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));
    public static final RegistryObject<Item> RADIANT_OLIVINE_DUST = registerItem("radiant_olivine_dust",
            () -> new net.minecraft.world.item.ItemNameBlockItem(RADIANT_OLIVINE_SMEAR.get(), new Item.Properties()));
    public static final RegistryObject<Item> TITANIUM_INGOT = registerItem("titanium_ingot", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> TITANIUM_NUGGET = registerItem("titanium_nugget", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> GOLD_TITANIUM_INGOT = registerItem("gold_titanium_ingot", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> GOLD_TITANIUM_NUGGET = registerItem("gold_titanium_nugget", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> IRIDESCENT_GOLD = registerItem("iridescent_gold", () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> SUIT_CORE = registerItem("suit_core", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> SUBATOMIC_BATTERY = registerItem("subatomic_battery", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> TACHYON_BATTERY = registerItem("tachyon_battery", () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> HEART_SHAPED_HERB_ROOT = registerItem("heart_shaped_herb_root",
            () -> new net.minecraft.world.item.ItemNameBlockItem(HEART_SHAPED_HERB_PLANT.get(), new Item.Properties()));
    public static final RegistryObject<Item> HEART_SHAPED_HERB = registerItem("heart_shaped_herb", () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> HANDLE = registerItem("handle", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> GUN_BASE = registerItem("gun_base", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> RIFLE_BASE = registerItem("rifle_base", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> VIBRANIUM_DISC = registerItem("vibranium_disc", () -> new Item(new Item.Properties()));
    /** Original {@code BlockIceLayer}: a thin sheet of ice. */
    public static final RegistryObject<Block> ICE_LAYER = registerBlock("ice_layer",
            () -> new net.minecraft.world.level.block.CarpetBlock(BlockBehaviour.Properties.of().mapColor(MapColor.ICE)
                    .strength(0.1f).friction(0.98f).sound(SoundType.GLASS).noOcclusion()));
    public static final RegistryObject<Item> VIBRANIUM_DISC_RED = registerItem("vibranium_disc_red", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> VIBRANIUM_DISC_BLUE = registerItem("vibranium_disc_blue", () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> SWORD_BLADE = registerItem("sword_blade", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> SCIMITAR_BLADE = registerItem("scimitar_blade", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> ELECTROMAGNET = registerItem("electromagnet_attachment", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> TUTRIDIUM_PICKAXE = registerItem("tutridium_pickaxe",
            () -> new net.minecraft.world.item.PickaxeItem(com.fiskmods.heroes.common.tool.Tutridium.TIER, 1, -2.8f, new Item.Properties()));
    public static final RegistryObject<Item> TUTRIDIUM_SHOVEL = registerItem("tutridium_shovel",
            () -> new net.minecraft.world.item.ShovelItem(com.fiskmods.heroes.common.tool.Tutridium.TIER, 1.5f, -3.0f, new Item.Properties()));

    public static final RegistryObject<Block> SUIT_DATABASE = registerBlock("suit_database",
            () -> new com.fiskmods.heroes.common.suitdata.SuitDatabaseBlock(metalBlockProps(MapColor.METAL, 3.0f, 6.0f, 0)));
    public static final List<RegistryObject<Item>> SUIT_DRIVES = java.util.Arrays.stream(
                    com.fiskmods.heroes.common.suitdata.SuitDriveItem.COLORS)
            .map(color -> BlocksItemsModule.<Item>registerItem("suit_data_drive_" + color,
                    () -> new com.fiskmods.heroes.common.suitdata.SuitDriveItem(new Item.Properties().stacksTo(1))))
            .toList();

    // ===== Primary Equipment Weapons =====
    public static final RegistryObject<Item> CAPTAIN_AMERICAS_SHIELD = registerItem("captain_americas_shield",
            () -> new CapsShieldItem(new Item.Properties().rarity(Rarity.RARE)));
    public static final RegistryObject<Item> COMPOUND_BOW = registerItem("compound_bow",
            () -> new CompoundBowItem(new Item.Properties()));
    public static final RegistryObject<Item> QUIVER = registerItem("quiver",
            () -> new QuiverItem(new Item.Properties()));
    public static final RegistryObject<Item> GRAPPLING_GUN = registerItem("grappling_gun",
            () -> new GrapplingGunItem(new Item.Properties()));
    public static final RegistryObject<Item> COLD_GUN = registerItem("cold_gun",
            () -> new ColdGunItem(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> HEAT_GUN = registerItem("heat_gun",
            () -> new HeatGunItem(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> CHRONOS_RIFLE = registerItem("chronos_rifle",
            () -> new ChronosRifleItem(new Item.Properties().rarity(Rarity.RARE), 32.0, 9.0f, true));
    public static final RegistryObject<Item> RIP_HUNTERS_GUN = registerItem("rip_hunters_gun",
            () -> new ChronosRifleItem(new Item.Properties().rarity(Rarity.UNCOMMON), 28.0, 6.0f, false));
    public static final RegistryObject<Item> KATANA = registerItem("katana",
            () -> new DualWieldSwordItem(Tiers.IRON, 4, -2.1f, new Item.Properties(), true, "item.katana.dual.name"));
    public static final RegistryObject<Item> CHOKUTO = registerItem("chokuto",
            () -> new DualWieldSwordItem(Tiers.IRON, 4, -2.0f, new Item.Properties(), true, "item.chokuto.dual.name"));
    public static final RegistryObject<Item> BO_STAFF = registerItem("bo_staff",
            () -> new DualWieldSwordItem(Tiers.IRON, 3, -2.0f, new Item.Properties(), false, null));
    public static final RegistryObject<Item> SCIMITAR = registerItem("scimitar",
            () -> new DualWieldSwordItem(Tiers.IRON, 4, -2.2f, new Item.Properties(), false, null));
    public static final RegistryObject<Item> RUPTURES_SCYTHE = registerItem("ruptures_scythe",
            () -> new DualWieldSwordItem(Tiers.DIAMOND, 5, -2.5f, new Item.Properties().rarity(Rarity.UNCOMMON), false, null));
    public static final RegistryObject<Item> TACTICAL_TONFA = registerItem("tactical_tonfa",
            () -> new TacticalTonfaItem(Tiers.IRON, 3, -1.9f, new Item.Properties()));
    public static final RegistryObject<Item> DESERT_EAGLE = registerItem("desert_eagle",
            () -> new BallisticGunItem(new Item.Properties(), 8, 1.2f, 75.0, 8, false, "item.desert_eagle.dual.name"));
    public static final RegistryObject<Item> BERETTA_93R = registerItem("beretta_93r",
            () -> new BallisticGunItem(new Item.Properties(), 15, 0.8f, 75.0, 5, true, "item.beretta_93r.dual.name"));
    public static final RegistryObject<Item> FLASH_RING = registerItem("flash_ring",
            () -> new FlashRingItem(new Item.Properties().rarity(Rarity.RARE)));

    // ===== BlockEntities =====
    @SuppressWarnings("ConstantConditions")
    public static final RegistryObject<BlockEntityType<SuitFabricatorBlockEntity>> SUIT_FABRICATOR_BE =
            BLOCK_ENTITIES.register("suit_fabricator", () -> BlockEntityType.Builder.of(
                    SuitFabricatorBlockEntity::new,
                    SUIT_FABRICATOR.get(),
                    COSMIC_SUIT_FABRICATOR.get()
            ).build(null));

    @SuppressWarnings("ConstantConditions")
    public static final RegistryObject<BlockEntityType<DisplayStandBlockEntity>> DISPLAY_STAND_BE =
            BLOCK_ENTITIES.register("display_stand", () -> BlockEntityType.Builder.of(
                    DisplayStandBlockEntity::new,
                    DISPLAY_STAND.get(),
                    GLASS_DISPLAY_STAND.get(),
                    CLAY_DISPLAY_STAND.get(),
                    WOOD_DISPLAY_STAND.get(),
                    DISPLAY_CASE.get(),
                    HOLOGRAPHIC_DISPLAY_STAND.get()
            ).build(null));

    @SuppressWarnings("ConstantConditions")
    public static final RegistryObject<BlockEntityType<com.fiskmods.heroes.common.block.alloy.AlloySmelteryBlockEntity>> ALLOY_SMELTERY_BE =
            BLOCK_ENTITIES.register("alloy_smeltery", () -> BlockEntityType.Builder.of(
                    com.fiskmods.heroes.common.block.alloy.AlloySmelteryBlockEntity::new,
                    ALLOY_SMELTERY.get()
            ).build(null));

    // ===== Menus =====
    public static final RegistryObject<MenuType<com.fiskmods.heroes.common.block.alloy.AlloySmelteryMenu>> ALLOY_SMELTERY_MENU =
            MENUS.register("alloy_smeltery", () -> new MenuType<>(com.fiskmods.heroes.common.block.alloy.AlloySmelteryMenu::new,
                    FeatureFlags.DEFAULT_FLAGS));
    public static final RegistryObject<MenuType<SuitFabricatorMenu>> SUIT_FABRICATOR_MENU =
            MENUS.register("suit_fabricator", () -> IForgeMenuType.create(SuitFabricatorMenu::new));

    public static final RegistryObject<MenuType<DisplayStandMenu>> DISPLAY_STAND_MENU =
            MENUS.register("display_stand", () -> IForgeMenuType.create(DisplayStandMenu::new));

    public static final RegistryObject<Block> SUIT_ITERATOR = registerBlock("suit_iterator",
            () -> new com.fiskmods.heroes.common.block.iterator.SuitIteratorBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).sound(SoundType.METAL).strength(3.0f, 5.0f).requiresCorrectToolForDrops()));
    public static final RegistryObject<MenuType<com.fiskmods.heroes.common.block.iterator.SuitIteratorMenu>> SUIT_ITERATOR_MENU =
            MENUS.register("suit_iterator", () -> new MenuType<>(
                    com.fiskmods.heroes.common.block.iterator.SuitIteratorMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static final RegistryObject<MenuType<SuitAugmentorMenu>> SUIT_AUGMENTOR_MENU =
            MENUS.register("suit_augmentor", () -> new MenuType<>(SuitAugmentorMenu::new, FeatureFlags.DEFAULT_FLAGS));

    // ===== Custom Recipe Types & Serializers =====
    public static final RegistryObject<RecipeType<SuitFabricatorRecipe>> SUIT_FABRICATOR_RECIPE_TYPE =
            RECIPE_TYPES.register("suit_fabricating", () -> SuitFabricatorRecipe.Type.INSTANCE);

    public static final RegistryObject<RecipeSerializer<SuitFabricatorRecipe>> SUIT_FABRICATOR_RECIPE_SERIALIZER =
            RECIPE_SERIALIZERS.register("suit_fabricating", () -> SuitFabricatorRecipe.Serializer.INSTANCE);

    public static final RegistryObject<RecipeSerializer<?>> BOW_REPAIR_SERIALIZER = RECIPE_SERIALIZERS.register(
            "bow_repair", () -> new net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer<>(
                    com.fiskmods.heroes.common.recipe.BowRepairRecipe::new));

    private BlocksItemsModule() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
        RECIPE_TYPES.register(modBus);
        RECIPE_SERIALIZERS.register(modBus);
        FabricatorRecipeRegistry.ensureLoaded();
    }

    public static void registerClientScreens() {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> FabricatorClientScreens::register);
    }

    private static final java.util.Map<com.fiskmods.heroes.common.projectile.TrickArrowType, RegistryObject<Item>> ARROWS =
            new java.util.EnumMap<>(com.fiskmods.heroes.common.projectile.TrickArrowType.class);

    static {
        // The original's trick arrows, in its order
        for (String id : new String[]{"normal", "explosive", "grapple", "triple", "carrot", "firework", "fire", "cactus", "boxing_glove", "torch", "vibranium", "phantom", "pufferfish", "explosive_pufferfish", "vine", "smoke", "slime", "triple_explosive", "ender_pearl", "kryptonite", "excessive", "gross", "glitch", "blaze", "emp", "detonator", "fireball", "vial"}) {
            var type = com.fiskmods.heroes.common.projectile.TrickArrowType.byName(id);
            ARROWS.put(type, registerItem("arrow_" + id,
                    () -> new com.fiskmods.heroes.common.item.weapons.TrickArrowItem(type, new Item.Properties())));
        }
    }

    /** The item of a trick arrow, null if it has none. */
    @javax.annotation.Nullable
    public static Item arrow(com.fiskmods.heroes.common.projectile.TrickArrowType type) {
        var item = ARROWS.get(type);
        return item != null && item.isPresent() ? item.get() : null;
    }

    public static List<Item> getAllItems() {
        return ITEMS.getEntries().stream()
                .filter(RegistryObject::isPresent)
                .map(RegistryObject::get)
                .toList();
    }

    public static void registerPackets(SimpleChannel channel, IntSupplier nextId) {
        channel.registerMessage(nextId.getAsInt(), FabricatorActionPacket.class,
                FabricatorActionPacket::encode, FabricatorActionPacket::decode, FabricatorActionPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    private static <T extends Block> RegistryObject<T> registerBlock(String name, Supplier<T> supplier) {
        RegistryObject<T> block = BLOCKS.register(name, supplier);
        ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
        return block;
    }

    private static RegistryObject<Block> registerFabricator(String name, Supplier<Block> supplier) {
        RegistryObject<Block> block = BLOCKS.register(name, supplier);
        ITEMS.register(name, () -> new com.fiskmods.heroes.common.item.SuitFabricatorItem(block.get(), new Item.Properties()));
        return block;
    }

    private static <T extends Item> RegistryObject<T> registerItem(String name, Supplier<T> supplier) {
        return ITEMS.register(name, supplier);
    }

    private static BlockBehaviour.Properties oreProps(MapColor color, SoundType sound, float hardness, float resistance, int light) {
        BlockBehaviour.Properties props = BlockBehaviour.Properties.of()
                .mapColor(color)
                .sound(sound)
                .strength(hardness, resistance)
                .requiresCorrectToolForDrops();
        return light > 0 ? props.lightLevel(s -> light) : props;
    }

    private static BlockBehaviour.Properties metalBlockProps(MapColor color, float hardness, float resistance, int light) {
        BlockBehaviour.Properties props = BlockBehaviour.Properties.of()
                .mapColor(color)
                .sound(SoundType.METAL)
                .strength(hardness, resistance)
                .requiresCorrectToolForDrops();
        return light > 0 ? props.lightLevel(s -> light) : props;
    }
}
