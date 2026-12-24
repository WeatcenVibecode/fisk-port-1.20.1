package com.fiskmods.heroes.client.render;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.item.ModItems;
import com.fiskmods.heroes.common.item.SuperheroArmorItem;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Registers the {@code fiskheroes:hero_index} item model property predicate so
 * superhero armor items display per-hero inventory icons via JSON model overrides.
 */
public final class HeroItemProperties {
    public static final ResourceLocation HERO_INDEX_PROPERTY = new ResourceLocation(FiskHeroesMod.MOD_ID, "hero_index");
    private static final String INDEX_RESOURCE = "assets/fiskheroes/data/hero_item_icons.json";

    private static volatile Map<String, Integer> heroIndices = Collections.emptyMap();

    private HeroItemProperties() {}

    public static void loadIndices() {
        try (InputStream in = HeroItemProperties.class.getClassLoader().getResourceAsStream(INDEX_RESOURCE)) {
            if (in == null) {
                FiskHeroesMod.LOGGER.warn("[FiskHeroes] Missing {}", INDEX_RESOURCE);
                return;
            }
            try (InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                JsonObject obj = JsonParser.parseReader(reader).getAsJsonObject();
                Map<String, Integer> parsed = new HashMap<>();
                for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
                    parsed.put(entry.getKey(), entry.getValue().getAsInt());
                }
                // Hero pack suits follow, as their generated icons do
                int index = parsed.values().stream().mapToInt(Integer::intValue).max().orElse(0);
                for (String hero : com.fiskmods.heroes.pack.PackIcons.heroes(parsed.keySet())) {
                    parsed.put(hero, ++index);
                }
                heroIndices = Collections.unmodifiableMap(parsed);
            }
        } catch (Exception e) {
            FiskHeroesMod.LOGGER.error("[FiskHeroes] Failed loading {}", INDEX_RESOURCE, e);
        }
    }

    public static void register() {
        loadIndices();
        ItemProperties.register(com.fiskmods.heroes.common.block.BlocksItemsModule.COMPOUND_BOW.get(), new net.minecraft.resources.ResourceLocation("fiskheroes", "broken"),
                (stack, level, entity, seed) -> com.fiskmods.heroes.common.item.weapons.CompoundBowItem.isBroken(stack) ? 1.0f : 0.0f);
        ItemProperties.register(net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(
                        new net.minecraft.resources.ResourceLocation("fiskheroes", "quiver")),
                new net.minecraft.resources.ResourceLocation("fiskheroes", "auto"),
                (stack, level, entity, seed) -> com.fiskmods.heroes.common.item.weapons.QuiverItem.isAuto(stack) ? 1.0f : 0.0f);
        registerItem(ModItems.SUPERHERO_HELMET.get());
        registerItem(ModItems.SUPERHERO_CHESTPLATE.get());
        registerItem(ModItems.SUPERHERO_LEGGINGS.get());
        registerItem(ModItems.SUPERHERO_BOOTS.get());
    }

    private static void registerItem(Item item) {
        ItemProperties.register(item, HERO_INDEX_PROPERTY, (stack, level, entity, seed) -> getHeroIndex(stack));
    }

    public static float getHeroIndex(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0.0f;
        }
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(SuperheroArmorItem.TAG_HERO)) {
            return 0.0f;
        }
        String raw = tag.getString(SuperheroArmorItem.TAG_HERO);
        if (raw.isEmpty()) {
            return 0.0f;
        }
        Integer idx = heroIndices.get(raw);
        if (idx != null) {
            return idx.floatValue();
        }
        ResourceLocation parsed = ResourceLocation.tryParse(raw);
        if (parsed != null) {
            idx = heroIndices.get(parsed.toString());
            if (idx != null) {
                return idx.floatValue();
            }
        }
        return 0.0f;
    }
}
