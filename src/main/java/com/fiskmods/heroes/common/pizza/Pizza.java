package com.fiskmods.heroes.common.pizza;

import com.fiskmods.heroes.common.bullet.TutridiumPoison;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Original {@code Pizza} and {@code PizzaRecipes}: each topping sets flavour bits, clears those it masks and doubles the
 * ones it amplifies; an ingredient's effect applies while all the bits it asks for are set.
 */
public final class Pizza {
    private static final String TAG = "Pizza";

    private static final class Meal {
        int hunger = 3;
        float saturation = 0.4f;
    }

    private interface Effect {
        void eat(Player player, Meal meal, int amplified);

        Component describe(int amplified);
    }

    private record Wanted(int bits, Effect effect) {}

    public static final class Ingredient {
        final int flavor, mask, amplifier;
        final List<Wanted> effects = new ArrayList<>();

        Ingredient(int flavor, int mask, int amplifier) {
            this.flavor = flavor;
            this.mask = mask;
            this.amplifier = amplifier;
        }

        Ingredient add(int bits, Effect effect) {
            effects.add(new Wanted(bits, effect));
            return this;
        }
    }

    private static final Map<ResourceLocation, Ingredient> INGREDIENTS = new HashMap<>();

    private final Set<Ingredient> ingredients = new LinkedHashSet<>();
    private int flavor, amplifiers;

    private Pizza(Iterable<ResourceLocation> toppings) {
        for (ResourceLocation id : toppings) {
            Ingredient ingredient = INGREDIENTS.get(id);
            if (ingredient != null) {
                flavor &= ~ingredient.mask;
                flavor |= ingredient.flavor;
                amplifiers |= ingredient.amplifier;
                ingredients.add(ingredient);
            }
        }
    }

    /** The toppings the original's achievement frowns upon. */
    public boolean bad() {
        return (flavor & 198104) > 0;
    }

    public static boolean isTopping(ItemStack stack) {
        return !stack.isEmpty() && INGREDIENTS.containsKey(ForgeRegistries.ITEMS.getKey(stack.getItem()));
    }

    /** Writes the toppings onto {@code stack}. */
    public static ItemStack of(ItemStack stack, List<ItemStack> toppings) {
        ListTag list = new ListTag();
        for (ItemStack topping : toppings) {
            if (!topping.isEmpty()) {
                list.add(StringTag.valueOf(ForgeRegistries.ITEMS.getKey(topping.getItem()).toString()));
            }
        }
        stack.getOrCreateTag().put(TAG, list);
        return stack;
    }

    public static ListTag toppings(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag == null ? new ListTag() : tag.getList(TAG, 8).copy();
    }

    public static Pizza read(ListTag list) {
        List<ResourceLocation> ids = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            ResourceLocation id = ResourceLocation.tryParse(list.getString(i));
            if (id != null) {
                ids.add(id);
            }
        }
        return new Pizza(ids);
    }

    /** One bite. */
    public void eat(Player player) {
        Meal meal = new Meal();
        for (Ingredient ingredient : ingredients) {
            for (Wanted wanted : ingredient.effects) {
                if ((flavor & wanted.bits) == wanted.bits) {
                    wanted.effect.eat(player, meal, (amplifiers & wanted.bits) > 0 ? 1 : 0);
                }
            }
        }
        player.getFoodData().eat(Math.max(meal.hunger, 0), meal.saturation);
    }

    public void describe(List<Component> tooltip) {
        Set<String> seen = new LinkedHashSet<>();
        for (Ingredient ingredient : ingredients) {
            for (Wanted wanted : ingredient.effects) {
                if ((flavor & wanted.bits) == wanted.bits) {
                    Component line = wanted.effect.describe((amplifiers & wanted.bits) > 0 ? 1 : 0);
                    if (seen.add(line.toString())) {
                        tooltip.add(line);
                    }
                }
            }
        }
    }

    // ----- effects -----

    private static Effect potion(java.util.function.Supplier<MobEffect> potion, int duration, int level) {
        return new Effect() {
            @Override
            public void eat(Player player, Meal meal, int amplified) {
                MobEffectInstance old = player.getEffect(potion.get());
                int time = duration * (1 + amplified) + (old == null ? 0 : old.getDuration());
                player.addEffect(new MobEffectInstance(potion.get(), time, level));
            }

            @Override
            public Component describe(int amplified) {
                MutableComponent name = Component.translatable(potion.get().getDescriptionId());
                if (level > 0) {
                    name.append(" ").append(Component.translatable("potion.potency." + level));
                }
                int seconds = duration * (1 + amplified) / 20;
                name.append(String.format(" (%d:%02d)", seconds / 60, seconds % 60));
                return name.withStyle(potion.get().isBeneficial() ? ChatFormatting.GRAY : ChatFormatting.RED);
            }
        };
    }

    private static Effect potion(MobEffect potion, int duration) {
        return potion(() -> potion, duration, 0);
    }

    private static Component line(String key, double value, ChatFormatting color) {
        String number = value == Math.rint(value) ? Long.toString((long) value) : Double.toString(Math.round(value * 10) / 10.0);
        return Component.translatable("tooltip.pizza.effects." + key, number).withStyle(color);
    }

    private interface Action {
        void eat(Player player, int times);
    }

    private static Effect act(String key, double amount, ChatFormatting color, Action action) {
        return new Effect() {
            @Override
            public void eat(Player player, Meal meal, int amplified) {
                action.eat(player, 1 + amplified);
            }

            @Override
            public Component describe(int amplified) {
                return line(key, amount * (1 + amplified), color);
            }
        };
    }

    private static Effect ignite(int seconds) {
        return act("ignite", seconds, ChatFormatting.RED, (p, a) -> p.setSecondsOnFire(seconds * a));
    }

    private static Effect explode(float size) {
        return act("explode", size, ChatFormatting.RED, (p, a) -> p.level().explode(null, p.getX(), p.getEyeY(),
                p.getZ(), 1.0f + size * a, Level.ExplosionInteraction.NONE));
    }

    private static Effect teleport(float range) {
        return act("teleport", range, ChatFormatting.LIGHT_PURPLE, (p, a) -> {
            if (p.level().isClientSide()) {
                return;
            }
            for (int i = 0; i < 7; i++) {
                double reach = range * a;
                if (p.randomTeleport(p.getX() + (p.getRandom().nextDouble() - 0.5) * reach,
                        p.getY() + (p.getRandom().nextDouble() - 0.5) * reach,
                        p.getZ() + (p.getRandom().nextDouble() - 0.5) * reach, true)) {
                    break;
                }
            }
        });
    }

    private static Effect food(int hunger, float saturation) {
        return new Effect() {
            @Override
            public void eat(Player player, Meal meal, int amplified) {
                meal.hunger += hunger * (1 + amplified);
                meal.saturation *= 1.0f + saturation * (1 + amplified);
            }

            @Override
            public Component describe(int amplified) {
                float value = hunger != 0 ? hunger : saturation * 100;
                String key = (hunger != 0 ? "food" : "saturation") + (value < 0 ? ".minus" : "");
                return line(key, Math.abs(value) * (1 + amplified), value < 0 ? ChatFormatting.RED : ChatFormatting.GRAY);
            }
        };
    }

    private static Ingredient add(String id, int flavor, int mask, int amplifier) {
        Ingredient ingredient = new Ingredient(flavor, mask, amplifier);
        INGREDIENTS.put(new ResourceLocation(id), ingredient);
        return ingredient;
    }

    static {
        Effect blindness = potion(MobEffects.BLINDNESS, 100);
        Effect nausea = potion(MobEffects.CONFUSION, 140);
        Effect poison = potion(MobEffects.POISON, 100);
        Effect hunger2 = potion(() -> MobEffects.HUNGER, 100, 1);
        Effect speed = potion(MobEffects.MOVEMENT_SPEED, 100);
        Effect slowness = potion(MobEffects.MOVEMENT_SLOWDOWN, 100);
        Effect strength = potion(MobEffects.DAMAGE_BOOST, 100);
        Effect tutPoison = potion(TutridiumPoison.EFFECT, 100, 0);
        Effect heal1 = act("heal", 1.0, ChatFormatting.GREEN, (p, a) -> p.heal(a));
        Effect heal05 = act("heal", 0.5, ChatFormatting.GREEN, (p, a) -> p.heal(0.5f * a));
        Effect dmg4 = act("damage", 4.0, ChatFormatting.RED, (p, a) -> p.hurt(p.damageSources().magic(), 4.0f * a));

        add("minecraft:cooked_beef", 12288, 1, 2).add(4096, food(1, 0)).add(8192, food(0, 0.2f));
        add("minecraft:cooked_porkchop", 4096, 128, 0).add(4096, food(0, 0.2f));
        add("minecraft:sugar", 2049, 12, 0).add(1, speed).add(2048, slowness);
        add("minecraft:rotten_flesh", 520, 65536, 16).add(8, hunger2);
        add("minecraft:slime_ball", 2176, 33280, 0).add(128, potion(MobEffects.JUMP, 100)).add(2048, slowness);
        add("minecraft:magma_cream", 260, 1024, 0).add(4, ignite(5)).add(256, potion(MobEffects.FIRE_RESISTANCE, 100));
        add("minecraft:glass", 32768, 0, 512).add(32768, potion(MobEffects.WEAKNESS, 100)).add(32768, dmg4);
        add("minecraft:wither_skeleton_skull", 32784, 4, 65536).add(16, potion(MobEffects.WITHER, 200));
        add("minecraft:enchanted_golden_apple", 33, 16, 0).add(32, potion(() -> MobEffects.REGENERATION, 500, 4))
                .add(32, potion(MobEffects.DAMAGE_RESISTANCE, 500)).add(32, potion(MobEffects.FIRE_RESISTANCE, 500));
        add("minecraft:music_disc_11", 32784, 4096, 8).add(16, blindness);
        add("minecraft:blaze_powder", 516, 1024, 64).add(4, strength).add(4, ignite(5));
        add("minecraft:cod", 130, 1, 131072);
        add("minecraft:tropical_fish", 135168, 256, 1).add(4096, heal05);
        add("minecraft:pufferfish", 65664, 4, 0).add(65536, poison).add(128, potion(MobEffects.WATER_BREATHING, 100));
        add("minecraft:red_mushroom", 65664, 2, 8).add(65536, poison).add(128, nausea);
        add("minecraft:brown_mushroom", 8192, 69632, 2048);
        add("minecraft:firework_rocket", 64, 131072, 32768).add(64, explode(0.1f));
        add("minecraft:gunpowder", 576, 2048, 4).add(64, explode(0.5f));
        add("minecraft:snowball", 132096, 16388, 0);
        add("minecraft:cobweb", 512, 32768, 512).add(512, potion(MobEffects.DIG_SLOWDOWN, 100));
        add("minecraft:ender_pearl", 73728, 32, 0).add(65536, teleport(20));
        add("fiskheroes:captain_americas_shield", 32768, 262208, 32768)
                .add(32768, potion(() -> MobEffects.DAMAGE_RESISTANCE, 100, 1)).add(32768, strength);
        add("fiskheroes:pizza_dough", 18432, 262144, 0).add(2048, slowness).add(16384, potion(MobEffects.DIG_SLOWDOWN, 100));
        add("minecraft:cake", 2065, 32, 16).add(1, potion(() -> MobEffects.MOVEMENT_SPEED, 100, 1));
        add("fiskheroes:tutridium_gem", 32768, 64, 0).add(32768, tutPoison);
        add("minecraft:dirt", 520, 8192, 0).add(8, nausea);
        add("minecraft:nether_wart", 73728, 512, 8).add(65536, nausea);
        add("minecraft:apple", 270337, 2056, 4096);
        add("minecraft:golden_pickaxe", 32776, 0, 0).add(32768, potion(() -> MobEffects.DIG_SPEED, 100, 1));
        add("minecraft:anvil", 51200, 262177, 32768).add(32768, potion(() -> MobEffects.MOVEMENT_SLOWDOWN, 100, 4))
                .add(2048, potion(MobEffects.DAMAGE_RESISTANCE, 100));
        add("minecraft:cactus", 8192, 65536, 32768);
        add("minecraft:ghast_tear", 131088, 4, 0).add(131072, potion(MobEffects.REGENERATION, 100));
        add("minecraft:cookie", 2049, 8192, 512).add(1, potion(MobEffects.DIG_SPEED, 100)).add(1, speed).add(2048, nausea);
        add("minecraft:glistering_melon_slice", 8193, 0, 1024).add(8192, heal1);
        add("minecraft:obsidian", 32768, 64, 0).add(32768, slowness);
        add("minecraft:bone", 33280, 131072, 0);
        add("minecraft:dead_bush", 512, 0, 0);
        add("minecraft:golden_carrot", 262176, 2, 4096).add(262144, food(0, 0.5f)).add(32, potion(MobEffects.NIGHT_VISION, 100));
        add("minecraft:fermented_spider_eye", 73728, 1, 0).add(65536, poison).add(8192, potion(MobEffects.INVISIBILITY, 100));
        add("minecraft:ink_sac", 131200, 1, 2).add(128, blindness);
        add("minecraft:spider_eye", 65538, 256, 8).add(65536, poison);
        add("fiskheroes:tomato", 8193, 49152, 262144);
        add("fiskheroes:rotten_tomato", 136, 262146, 65536).add(8, hunger2).add(128, nausea);
        add("fiskheroes:nexus_soil", 516, 131072, 32).add(4, ignite(5));
        add("fiskheroes:eternium_shard", 32800, 16, 0).add(32, potion(() -> MobEffects.REGENERATION, 100, 1));
        add("minecraft:egg", 262400, 16896, 128);
        add("minecraft:ender_eye", 18, 0, 8192).add(2, blindness).add(16, teleport(100));
        add("minecraft:lapis_lazuli", 512, 128, 0);
        add("minecraft:quartz", 32768, 16, 16384);
        for (String color : new String[]{"white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
                "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"}) {
            add("minecraft:" + color + "_wool", 512, 131072, 4).add(4, ignite(3));
        }
        add("minecraft:clay_ball", 131584, 0, 256).add(512, food(-1, 0));
        add("minecraft:redstone", 514, 4096, 0).add(2, blindness);
        add("fiskheroes:radiant_olivine_dust", 65538, 0, 1).add(2, potion(MobEffects.NIGHT_VISION, 100));
        add("fiskheroes:lunar_soil", 66048, 2, 8).add(65536, poison);
        add("fiskheroes:moonshroom", 1152, 768, 0);
        add("fiskheroes:heart_shaped_herb", 5, 1024, 2).add(2, strength);
    }
}
