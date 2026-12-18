package com.fiskmods.heroes;

import com.fiskmods.heroes.common.block.BlocksItemsCatalog;
import com.fiskmods.heroes.common.data.HeroDataImpl;
import com.fiskmods.heroes.common.hero.HeroRegistry;
import com.fiskmods.heroes.common.item.weapons.AbstractEnergyGunItem;
import com.fiskmods.heroes.common.item.weapons.BallisticGunItem;
import com.fiskmods.heroes.common.item.weapons.CapsShieldItem;
import com.fiskmods.heroes.common.item.weapons.ChronosRifleItem;
import com.fiskmods.heroes.common.item.weapons.ColdGunItem;
import com.fiskmods.heroes.common.item.weapons.CompoundBowItem;
import com.fiskmods.heroes.common.item.weapons.DualWieldSwordItem;
import com.fiskmods.heroes.common.item.weapons.FlashRingItem;
import com.fiskmods.heroes.common.item.weapons.HeatGunItem;
import com.fiskmods.heroes.common.item.weapons.TacticalTonfaItem;
import com.fiskmods.heroes.common.item.weapons.WeaponStateHelper;
import com.fiskmods.heroes.common.recipe.FabricatorNodeInfo;
import com.fiskmods.heroes.common.recipe.FabricatorRecipeRegistry;
import com.fiskmods.heroes.common.recipe.FabricatorUnlockManager;
import com.fiskmods.heroes.common.recipe.SuitFabricatorRecipe;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.netty.buffer.Unpooled;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class BlocksItemsTest {

    @BeforeAll
    static void setup() {
        FabricatorRecipeRegistry.reload();
    }

    @Test
    void moduleClassesAndEntrypointsExistAndRegisterAllCanonicalIds() throws Exception {
        ClassLoader cl = BlocksItemsTest.class.getClassLoader();
        List<String> expectedClasses = List.of(
                "com.fiskmods.heroes.common.block.BlocksItemsModule",
                "com.fiskmods.heroes.common.block.SuitFabricatorBlock",
                "com.fiskmods.heroes.common.block.CosmicSuitFabricatorBlock",
                "com.fiskmods.heroes.common.block.DisplayStandBlock",
                "com.fiskmods.heroes.common.block.DisplayCaseBlock",
                "com.fiskmods.heroes.common.tileentity.SuitFabricatorBlockEntity",
                "com.fiskmods.heroes.common.tileentity.DisplayStandBlockEntity",
                "com.fiskmods.heroes.common.container.SuitFabricatorMenu",
                "com.fiskmods.heroes.common.container.DisplayStandMenu",
                "com.fiskmods.heroes.common.container.FabricatorActionPacket",
                "com.fiskmods.heroes.common.recipe.SuitFabricatorRecipe",
                "com.fiskmods.heroes.common.recipe.FabricatorRecipeRegistry",
                "com.fiskmods.heroes.common.recipe.FabricatorUnlockManager",
                "com.fiskmods.heroes.client.gui.fabricator.SuitFabricatorScreen",
                "com.fiskmods.heroes.client.gui.fabricator.DisplayStandScreen",
                "com.fiskmods.heroes.client.gui.fabricator.FabricatorClientScreens"
        );
        for (String name : expectedClasses) {
            assertNotNull(Class.forName(name, false, cl), "Missing class: " + name);
        }

        // Verify BlocksItemsModule registers every canonical block, material, and weapon ID
        String moduleSrc = Files.readString(
                Path.of("src/main/java/com/fiskmods/heroes/common/block/BlocksItemsModule.java"), StandardCharsets.UTF_8);

        for (String id : BlocksItemsCatalog.CANONICAL_WORLDGEN_BLOCKS) {
            assertTrue(moduleSrc.contains("\"" + id + "\""), "Canonical worldgen block missing from BlocksItemsModule: " + id);
        }
        for (String id : BlocksItemsCatalog.WORKSTATION_AND_DISPLAY_BLOCKS) {
            assertTrue(moduleSrc.contains("\"" + id + "\""), "Workstation/display block missing from BlocksItemsModule: " + id);
        }
        for (String id : BlocksItemsCatalog.WEAPON_ITEMS) {
            assertTrue(moduleSrc.contains("\"" + id + "\""), "Weapon item missing from BlocksItemsModule: " + id);
        }
        assertTrue(moduleSrc.contains("public static void register(IEventBus modBus)"));
        assertTrue(moduleSrc.contains("public static void registerClientScreens()"));
        assertTrue(moduleSrc.contains("public static List<Item> getAllItems()"));
        assertTrue(moduleSrc.contains("public static void registerPackets(SimpleChannel channel, IntSupplier nextId)"));
    }

    @Test
    void fabricatorRegistryWiresAll102NodesAnd67Recipes() {
        assertEquals(102, FabricatorRecipeRegistry.nodeCount(), "Expected 102 fabricator nodes");
        assertEquals(67, FabricatorRecipeRegistry.recipeCount(), "Expected 67 suit fabricator recipes");

        SuitFabricatorRecipe capRecipe = FabricatorRecipeRegistry.getRecipeForSuit(ResourceLocation.tryBuild("fiskheroes", "captain_america"));
        assertNotNull(capRecipe);
        assertFalse(capRecipe.isCosmic());
        assertEquals(36, capRecipe.getItemCosts().get(ResourceLocation.tryBuild("fiskheroes", "tutridium_gem")));

        SuitFabricatorRecipe bpRecipe = FabricatorRecipeRegistry.getRecipeForSuit(ResourceLocation.tryBuild("fiskheroes", "black_panther"));
        assertNotNull(bpRecipe);
        assertEquals(40, bpRecipe.getItemCosts().get(ResourceLocation.tryBuild("fiskheroes", "tutridium_gem")));
        assertEquals(16, bpRecipe.getItemCosts().get(ResourceLocation.tryBuild("fiskheroes", "vibranium_ingot")));

        SuitFabricatorRecipe antiMonitor = FabricatorRecipeRegistry.getRecipeForSuit(ResourceLocation.tryBuild("fiskheroes", "anti_monitor"));
        assertNotNull(antiMonitor);
        assertTrue(antiMonitor.isCosmic());
        assertEquals(30, antiMonitor.getItemCosts().get(ResourceLocation.tryBuild("fiskheroes", "tutridium_gem")));
        assertEquals(20, antiMonitor.getItemCosts().get(ResourceLocation.tryBuild("fiskheroes", "eternium_shard")));

        FabricatorNodeInfo cosmicNode = FabricatorRecipeRegistry.getNode(ResourceLocation.tryBuild("fiskheroes", "cosmic"));
        assertNotNull(cosmicNode);
        assertTrue(cosmicNode.isCosmicRequired());
        assertEquals(3, cosmicNode.getIridGoldCost());
        assertEquals(30, cosmicNode.getXpLevelsCost());
    }

    @Test
    void fabricatorUnlockAndCosmicGatingWorksCorrectly() {
        FabricatorNodeInfo cosmicNode = FabricatorRecipeRegistry.getNode(ResourceLocation.tryBuild("fiskheroes", "cosmic"));
        assertNotNull(cosmicNode);

        Map<ResourceLocation, Integer> richPool = new LinkedHashMap<>();
        richPool.put(FabricatorUnlockManager.ITEM_TUTRIDIUM_GEM, 100);
        richPool.put(FabricatorUnlockManager.ITEM_IRIDESCENT_GOLD, 10);
        richPool.put(ResourceLocation.tryBuild("fiskheroes", "eternium_shard"), 30);

        // Cosmic node cannot be unlocked on standard Suit Fabricator
        FabricatorUnlockManager.CheckResult failNonCosmic = FabricatorUnlockManager.canUnlock(
                cosmicNode, Set.of(), richPool, 40, false, false);
        assertFalse(failNonCosmic.ok());
        assertEquals("gui.suit_database.cosmic", failNonCosmic.messageKey());

        // Succeeds on Cosmic Suit Fabricator with enough Irid Gold & XP
        FabricatorUnlockManager.CheckResult okCosmic = FabricatorUnlockManager.canUnlock(
                cosmicNode, Set.of(), richPool, 40, true, false);
        assertTrue(okCosmic.ok());

        // Prerequisites check for Captain America
        FabricatorNodeInfo capNode = FabricatorRecipeRegistry.getNode(ResourceLocation.tryBuild("fiskheroes", "captain_america"));
        assertNotNull(capNode);
        assertFalse(FabricatorUnlockManager.arePrerequisitesMet(capNode, Set.of()));
        Set<ResourceLocation> capReqs = new LinkedHashSet<>(capNode.getRequirements());
        assertTrue(FabricatorUnlockManager.arePrerequisitesMet(capNode, capReqs));

        // Cosmic suit cannot be fabricated in regular Suit Fabricator even when unlocked
        SuitFabricatorRecipe antiMonitorRecipe = FabricatorRecipeRegistry.getRecipeForSuit(ResourceLocation.tryBuild("fiskheroes", "anti_monitor"));
        FabricatorNodeInfo antiMonitorNode = FabricatorRecipeRegistry.getNode(ResourceLocation.tryBuild("fiskheroes", "anti_monitor"));
        assertNotNull(antiMonitorRecipe);
        assertNotNull(antiMonitorNode);

        Set<ResourceLocation> unlockedAll = Set.of(antiMonitorNode.getId());
        FabricatorUnlockManager.CheckResult nonCosmicCraft = FabricatorUnlockManager.canFabricate(
                antiMonitorRecipe, antiMonitorNode, unlockedAll, richPool, false, false);
        assertFalse(nonCosmicCraft.ok());
        assertEquals("gui.suit_fabricator.not_cosmic", nonCosmicCraft.messageKey());

        FabricatorUnlockManager.CheckResult cosmicCraft = FabricatorUnlockManager.canFabricate(
                antiMonitorRecipe, antiMonitorNode, unlockedAll, richPool, true, false);
        assertTrue(cosmicCraft.ok());
    }

    @Test
    void fabricatorProgressPersistsInHeroDataNbt() {
        HeroDataImpl data = new HeroDataImpl();
        ResourceLocation tier1 = ResourceLocation.tryBuild("fiskheroes", "tier1");
        ResourceLocation cap = ResourceLocation.tryBuild("fiskheroes", "captain_america");

        FabricatorUnlockManager.grantNode(data, tier1);
        FabricatorUnlockManager.grantNode(data, cap);

        CompoundTag saved = data.serializeNBT();
        HeroDataImpl restored = new HeroDataImpl();
        restored.deserializeNBT(saved);

        Set<ResourceLocation> nodes = FabricatorUnlockManager.getUnlockedNodes(restored);
        assertEquals(Set.of(tier1, cap), nodes);
    }

    @Test
    void suitFabricatorRecipeNetworkRoundTrip() {
        SuitFabricatorRecipe original = FabricatorRecipeRegistry.getRecipeForSuit(ResourceLocation.tryBuild("fiskheroes", "anti_monitor"));
        assertNotNull(original);

        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        SuitFabricatorRecipe.Serializer.INSTANCE.toNetwork(buf, original);
        SuitFabricatorRecipe decoded = SuitFabricatorRecipe.Serializer.INSTANCE.fromNetwork(original.getId(), buf);

        assertNotNull(decoded);
        assertEquals(original.getSuitId(), decoded.getSuitId());
        assertEquals(original.isCosmic(), decoded.isCosmic());
        assertEquals(original.getItemCosts(), decoded.getItemCosts());
    }

    @Test
    void weaponNbtStateBehaviorsWorkCleanly() {
        // Shield stealth & electromagnetic state
        CompoundTag shieldTag = new CompoundTag();
        assertFalse(WeaponStateHelper.getBoolean(shieldTag, CapsShieldItem.TAG_STEALTH));
        WeaponStateHelper.setBoolean(shieldTag, CapsShieldItem.TAG_STEALTH, true);
        WeaponStateHelper.setBoolean(shieldTag, CapsShieldItem.TAG_ELECTROMAGNETIC, true);
        assertTrue(WeaponStateHelper.getBoolean(shieldTag, CapsShieldItem.TAG_STEALTH));
        assertTrue(WeaponStateHelper.getBoolean(shieldTag, CapsShieldItem.TAG_ELECTROMAGNETIC));

        // Compound bow flags
        CompoundTag bowTag = new CompoundTag();
        WeaponStateHelper.setBoolean(bowTag, CompoundBowItem.TAG_HORIZONTAL, true);
        WeaponStateHelper.setBoolean(bowTag, CompoundBowItem.TAG_BROKEN, true);
        assertTrue(WeaponStateHelper.getBoolean(bowTag, CompoundBowItem.TAG_HORIZONTAL));
        assertTrue(WeaponStateHelper.getBoolean(bowTag, CompoundBowItem.TAG_BROKEN));

        // Grappling gun tether state
        CompoundTag grappleTag = new CompoundTag();
        WeaponStateHelper.setGrappleAnchor(grappleTag, new Vec3(10, 70, -5));
        assertEquals(new Vec3(10, 70, -5), WeaponStateHelper.getGrappleAnchor(grappleTag));
        WeaponStateHelper.clearGrappleAnchor(grappleTag);
        assertNull(WeaponStateHelper.getGrappleAnchor(grappleTag));

        // Cold, Heat, Chronos gun mode cycling & charge clamping
        CompoundTag coldTag = new CompoundTag();
        List<String> coldModes = List.of(ColdGunItem.MODE_BEAM, ColdGunItem.MODE_GRENADE);
        assertEquals(ColdGunItem.MODE_BEAM, WeaponStateHelper.getMode(coldTag, coldModes));
        assertEquals(ColdGunItem.MODE_GRENADE, WeaponStateHelper.cycleMode(coldTag, coldModes));
        WeaponStateHelper.setClampedInt(coldTag, AbstractEnergyGunItem.TAG_CHARGE, 150, 0, 100);
        assertEquals(100, WeaponStateHelper.getClampedInt(coldTag, AbstractEnergyGunItem.TAG_CHARGE, 100, 0, 100));

        CompoundTag heatTag = new CompoundTag();
        List<String> heatModes = List.of(HeatGunItem.MODE_STREAM, HeatGunItem.MODE_BLAST);
        assertEquals(HeatGunItem.MODE_STREAM, WeaponStateHelper.getMode(heatTag, heatModes));
        assertEquals(HeatGunItem.MODE_BLAST, WeaponStateHelper.cycleMode(heatTag, heatModes));

        CompoundTag chronosTag = new CompoundTag();
        List<String> chronosModes = List.of(ChronosRifleItem.MODE_PULSE, ChronosRifleItem.MODE_STASIS);
        assertEquals(ChronosRifleItem.MODE_PULSE, WeaponStateHelper.getMode(chronosTag, chronosModes));
        assertEquals(ChronosRifleItem.MODE_STASIS, WeaponStateHelper.cycleMode(chronosTag, chronosModes));

        // Katana, Tonfa, BallisticGun dual & electrified state
        CompoundTag swordTag = new CompoundTag();
        WeaponStateHelper.setBoolean(swordTag, DualWieldSwordItem.TAG_DUAL, true);
        assertTrue(WeaponStateHelper.getBoolean(swordTag, DualWieldSwordItem.TAG_DUAL));

        CompoundTag tonfaTag = new CompoundTag();
        WeaponStateHelper.setBoolean(tonfaTag, TacticalTonfaItem.TAG_DUAL, true);
        WeaponStateHelper.setBoolean(tonfaTag, TacticalTonfaItem.TAG_ELECTRIFIED, true);
        assertTrue(WeaponStateHelper.getBoolean(tonfaTag, TacticalTonfaItem.TAG_DUAL));
        assertTrue(WeaponStateHelper.getBoolean(tonfaTag, TacticalTonfaItem.TAG_ELECTRIFIED));

        CompoundTag gunTag = new CompoundTag();
        WeaponStateHelper.setBoolean(gunTag, BallisticGunItem.TAG_DUAL, true);
        WeaponStateHelper.setBoolean(gunTag, BallisticGunItem.TAG_BURST, true);
        assertTrue(WeaponStateHelper.getBoolean(gunTag, BallisticGunItem.TAG_DUAL));
        assertTrue(WeaponStateHelper.getBoolean(gunTag, BallisticGunItem.TAG_BURST));

        // Flash ring preset hero storage
        CompoundTag ringTag = new CompoundTag();
        ResourceLocation flashId = ResourceLocation.tryBuild("fiskheroes", "the_flash");
        assertNotNull(HeroRegistry.get(flashId));
        ringTag.putString(FlashRingItem.TAG_HERO_ID, flashId.toString());
        assertEquals(flashId.toString(), ringTag.getString(FlashRingItem.TAG_HERO_ID));
    }

    @Test
    void allBlockstatesModelsLootTablesRecipesAndLangJsonAreValid() throws IOException {
        Path resRoot = Path.of("src/main/resources/assets/fiskheroes");
        Path dataRoot = Path.of("src/main/resources/data/fiskheroes");

        JsonObject langObj = JsonParser.parseString(
                Files.readString(resRoot.resolve("lang/en_us_blocks_items.json"), StandardCharsets.UTF_8)).getAsJsonObject();

        List<String> allBlocks = new ArrayList<>();
        allBlocks.addAll(BlocksItemsCatalog.CANONICAL_WORLDGEN_BLOCKS);
        allBlocks.addAll(BlocksItemsCatalog.EXTRA_ORE_AND_STORAGE_BLOCKS);
        allBlocks.addAll(BlocksItemsCatalog.WORKSTATION_AND_DISPLAY_BLOCKS);

        for (String path : allBlocks) {
            assertTrue(Files.isRegularFile(resRoot.resolve("blockstates/" + path + ".json")), "Missing blockstate for " + path);
            assertTrue(Files.isRegularFile(resRoot.resolve("models/block/" + path + ".json")), "Missing block model for " + path);
            assertTrue(Files.isRegularFile(resRoot.resolve("models/item/" + path + ".json")), "Missing item model for block " + path);
            assertTrue(Files.isRegularFile(dataRoot.resolve("loot_tables/blocks/" + path + ".json")), "Missing loot table for " + path);
            assertTrue(langObj.has("block.fiskheroes." + path), "Missing lang key for block " + path);

            JsonElement bs = JsonParser.parseString(Files.readString(resRoot.resolve("blockstates/" + path + ".json"), StandardCharsets.UTF_8));
            assertTrue(bs.getAsJsonObject().has("variants"));
        }

        List<String> nonBlockItems = new ArrayList<>();
        nonBlockItems.addAll(BlocksItemsCatalog.MATERIAL_ITEMS);
        nonBlockItems.addAll(BlocksItemsCatalog.WEAPON_ITEMS);

        for (String path : nonBlockItems) {
            assertTrue(Files.isRegularFile(resRoot.resolve("models/item/" + path + ".json")), "Missing item model for " + path);
            assertTrue(langObj.has("item.fiskheroes." + path), "Missing lang key for item " + path);
        }

        // Verify every recipe JSON parses cleanly
        try (Stream<Path> recipeFiles = Files.list(dataRoot.resolve("recipes"))) {
            List<Path> list = recipeFiles.filter(p -> p.toString().endsWith(".json")).toList();
            assertTrue(list.size() >= 40, "Expected >= 40 recipes, found " + list.size());
            for (Path p : list) {
                JsonElement el = JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8));
                assertTrue(el.isJsonObject() && el.getAsJsonObject().has("type"), "Invalid recipe JSON: " + p);
            }
        }
    }
}
