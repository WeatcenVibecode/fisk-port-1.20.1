package com.fiskmods.heroes.common.bullet;

import net.minecraft.ChatFormatting;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.util.function.Function;

/** Original {@code Bullet}: a tip, a casing and a propellant, packed into one number. */
public record Bullet(int hash) {
    /** Enum order is the original numeric id. */
    public enum Modifier {
        TUTRIDIUM(ChatFormatting.DARK_AQUA), ETERNIUM(ChatFormatting.LIGHT_PURPLE), EXPLODE(ChatFormatting.DARK_BLUE),
        DENSE(ChatFormatting.GOLD), CRUDE(ChatFormatting.WHITE), STABILIZING(ChatFormatting.GREEN),
        PIERCING(ChatFormatting.AQUA), PENETRATING(ChatFormatting.DARK_PURPLE), COUNTER_INTUITIVE(ChatFormatting.AQUA);

        public final ChatFormatting color;

        Modifier(ChatFormatting color) {
            this.color = color;
        }
    }

    public enum Tip {
        IRON(6.0f, "minecraft:iron_ingot"), GOLD(5.0f, "minecraft:gold_ingot", Modifier.DENSE),
        DIAMOND(8.0f, "minecraft:diamond", Modifier.PIERCING), EMERALD(6.0f, "minecraft:emerald", Modifier.STABILIZING),
        WOOD(4.0f, "minecraft:oak_planks"), FLINT(4.5f, "minecraft:flint"), BONE(4.0f, "minecraft:bone", Modifier.CRUDE),
        QUARTZ(5.0f, "minecraft:quartz", Modifier.PIERCING),
        TUTRIDIUM(5.0f, "fiskheroes:tutridium_gem", Modifier.TUTRIDIUM, Modifier.PENETRATING),
        TITANIUM(6.5f, "fiskheroes:titanium_ingot"), GOLD_TITANIUM(7.0f, "fiskheroes:gold_titanium_ingot"),
        VIBRANIUM(8.0f, "fiskheroes:vibranium_ingot", Modifier.PENETRATING),
        ETERNIUM(7.0f, "fiskheroes:eternium_shard", Modifier.ETERNIUM),
        DWARF_STAR(6.5f, "fiskheroes:raw_dwarf_star", Modifier.EXPLODE, Modifier.PENETRATING),
        TUTRITE(6.0f, "fiskheroes:raw_tutrite", Modifier.COUNTER_INTUITIVE);

        public final float damage;
        public final String item;
        public final Modifier[] modifiers;

        Tip(float damage, String item, Modifier... modifiers) {
            this.damage = damage;
            this.item = item;
            this.modifiers = modifiers;
        }

        public boolean has(Modifier modifier) {
            for (Modifier own : modifiers) {
                if (own == modifier) {
                    return true;
                }
            }
            return false;
        }
    }

    public enum Casing {
        IRON(2, 0.0f, 0.0f, 0.0f, "minecraft:iron_ingot"), GOLD(2, 0.2f, -0.2f, 0.1f, "minecraft:gold_ingot"),
        WOOD(1, -0.3f, -0.2f, 0.0f, "minecraft:oak_planks"), TITANIUM(3, -0.15f, 0.1f, 0.0f, "fiskheroes:titanium_ingot"),
        GOLD_TITANIUM(4, 0.15f, 0.05f, 0.0f, "fiskheroes:gold_titanium_ingot"),
        VIBRANIUM(5, 0.2f, 0.1f, -0.2f, "fiskheroes:vibranium_ingot"),
        DWARF_STAR(5, -0.05f, 0.15f, 0.1f, "fiskheroes:dwarf_star_alloy");

        public final int tolerance;
        public final float accuracy;
        public final float damage;
        public final float range;
        public final String item;

        Casing(int tolerance, float accuracy, float damage, float range, String item) {
            this.tolerance = tolerance;
            this.accuracy = accuracy + 1.0f;
            this.damage = damage + 1.0f;
            this.range = range + 1.0f;
            this.item = item;
        }
    }

    public enum Propellant {
        GUNPOWDER(2, 0.0f, 0.0f, 0.0f, 1.0f, "minecraft:gunpowder"),
        GLOWSTONE(1, -0.1f, 0.1f, -0.05f, 1.0f, "minecraft:glowstone_dust"),
        REDSTONE(1, -0.2f, -0.1f, -0.15f, 1.0f, "minecraft:redstone"),
        BLAZE_POWDER(3, 0.1f, 0.1f, 0.05f, 1.5f, "minecraft:blaze_powder"),
        RADIANT_OLIVINE(1, -0.2f, 0.2f, -0.05f, 1.0f, "fiskheroes:radiant_olivine_dust"),
        NEXUS_SOIL(4, 0.2f, 0.3f, 0.2f, 2.0f, "fiskheroes:nexus_soil"),
        DWARF_STAR(5, 0.3f, 0.2f, 0.15f, 1.5f, "fiskheroes:raw_dwarf_star");

        public final int power;
        public final float range;
        public final float speed;
        public final float damage;
        public final float recoil;
        public final String item;

        Propellant(int power, float range, float speed, float damage, float recoil, String item) {
            this.power = power;
            this.range = range + 1.0f;
            this.speed = speed + 1.0f;
            this.damage = damage + 1.0f;
            this.recoil = recoil;
            this.item = item;
        }
    }

    public static final Bullet DEFAULT = new Bullet(0);

    public static Bullet of(Tip tip, Casing casing, Propellant propellant) {
        return new Bullet(tip.ordinal() << 10 | casing.ordinal() << 5 | propellant.ordinal());
    }

    public Tip tip() {
        return byId(Tip.values(), hash >> 10 & 31);
    }

    public Casing casing() {
        return byId(Casing.values(), hash >> 5 & 31);
    }

    public Propellant propellant() {
        return byId(Propellant.values(), hash & 31);
    }

    private static <T> T byId(T[] values, int id) {
        return values[id < values.length ? id : 0];
    }

    /** The casing holds the propellant. */
    public boolean isStable() {
        return propellant().power <= casing().tolerance;
    }

    public float speed() {
        return propellant().speed;
    }

    public float range() {
        return propellant().range * casing().range;
    }

    public float accuracy() {
        float accuracy = casing().accuracy;
        for (Modifier modifier : tip().modifiers) {
            if (modifier == Modifier.CRUDE) {
                accuracy = 1.0f;
            } else if (modifier == Modifier.STABILIZING) {
                accuracy *= 1.0f + (speed() - 1.0f);
            }
        }
        return accuracy;
    }

    public float damage() {
        float damage = tip().damage * casing().damage * propellant().damage;
        for (Modifier modifier : tip().modifiers) {
            switch (modifier) {
                case DENSE -> damage *= 1.0f + (speed() - 1.0f);
                case CRUDE -> damage *= 1.0f + 0.8f * (casing().accuracy - 1.0f);
                case COUNTER_INTUITIVE -> damage *= 1.0f - (speed() - 1.0f);
                default -> {
                }
            }
        }
        return damage;
    }

    /** @return the component whose crafting item this is, or null. */
    @Nullable
    public static <T> T component(T[] values, Function<T, String> item, ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        for (T value : values) {
            if (new ResourceLocation(item.apply(value)).equals(id)) {
                return value;
            }
        }
        return null;
    }

    @Nullable
    public static Tip tipOf(ItemStack stack) {
        return component(Tip.values(), t -> t.item, stack);
    }

    @Nullable
    public static Casing casingOf(ItemStack stack) {
        return component(Casing.values(), c -> c.item, stack);
    }

    @Nullable
    public static Propellant propellantOf(ItemStack stack) {
        return component(Propellant.values(), p -> p.item, stack);
    }

    private static final String TAG = "Bullet";

    public static Bullet get(ItemStack stack) {
        return stack.hasTag() ? new Bullet(stack.getTag().getInt(TAG)) : DEFAULT;
    }

    public ItemStack create(Item item, int count) {
        ItemStack stack = new ItemStack(item, count);
        stack.getOrCreateTag().putInt(TAG, hash);
        return stack;
    }
}
