package com.fiskmods.heroes.common.augment;

import com.fiskmods.heroes.common.hero.AttributeEntry;
import com.fiskmods.heroes.common.hero.AugmentDefinition;
import com.fiskmods.heroes.common.hero.AugmentRegistry;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroAttribute;
import com.fiskmods.heroes.common.item.SuperheroArmorItem;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Original Suit Augmentor data ({@code AugmentSet}, {@code AugmentContainer}, {@code AugmentFunc}): each suit has up to six
 * attributes that upgrades raise, and the levels sit on the suit's core piece, four bits an attribute.
 */
public final class Augments {
    public static final String TAG = "Upgrades";
    public static final int SLOTS = 6;

    /** The original {@code ArmorAttribute}s an augment can name, with their icon in the GUI texture. */
    public enum Type {
        DAMAGE_REDUCTION("damageReduction", 0, 1),
        BASE_SPEED_LEVELS("baseSpeedLevels", 4, 0),
        PUNCH_DAMAGE("punchDamage", 3, 0),
        WEAPON_DAMAGE("weaponDamage", 2, 0),
        IMPACT_DAMAGE("impactDamage", 15, 1),
        BOW_DRAWBACK("bowDrawback", 6, 1),
        BASE_SPEED("baseSpeed", 11, 1),
        JUMP_HEIGHT("jumpHeight", 5, 0),
        FALL_RESISTANCE("fallResistance", 1, 0),
        KNOCKBACK("knockback", 8, 0),
        MAX_HEALTH("maxHealth", 9, 0),
        SPRINT_SPEED("sprintSpeed", 10, 1),
        STEP_HEIGHT("stepHeight", 12, 0);

        public final String translationKey;
        public final int icon;
        public final int defaultOperator;

        Type(String name, int icon, int defaultOperator) {
            this.translationKey = "attribute.name.armor." + name;
            this.icon = icon;
            this.defaultOperator = defaultOperator;
        }

        @Nullable
        public HeroAttribute attribute() {
            return this == DAMAGE_REDUCTION ? null : HeroAttribute.valueOf(name());
        }

        /** The attribute's value at an augment level; unchanged for operators the original had no rule for. */
        public double apply(double value, int operator, int level) {
            boolean add = operator == 0;
            return switch (this) {
                case DAMAGE_REDUCTION -> add ? value : 1.0 - (1.0 - value) / (1.0 + level * 0.1);
                case BASE_SPEED_LEVELS -> add ? value + level * 0.6 : value;
                case PUNCH_DAMAGE -> value + level * (add ? 1.0 : 0.2);
                case WEAPON_DAMAGE -> value + level * (add ? 0.5 : 0.1);
                case IMPACT_DAMAGE -> value + level * (add ? 1.0 : 0.1);
                case BOW_DRAWBACK -> add ? value : value + level * 0.05;
                case BASE_SPEED, SPRINT_SPEED -> add ? value : value + level * 0.1;
                case JUMP_HEIGHT, KNOCKBACK -> value + level * (add ? 0.5 : 0.2);
                case FALL_RESISTANCE -> add ? value + level : value;
                case MAX_HEALTH -> value + level * (add ? 1.0 : 0.1);
                case STEP_HEIGHT -> add ? value + level * 0.2 : value;
            };
        }
    }

    /** One upgradable attribute of a suit: applied upgrades count up from {@code min} to {@code max}. */
    public record Augment(Type type, int index, int min, int max) {
    }

    private Augments() {
    }

    public static List<Augment> of(@Nullable Hero hero) {
        AugmentDefinition definition = hero == null ? null : AugmentRegistry.get(hero.base().getId());
        if (definition == null) {
            return List.of();
        }
        List<Augment> set = new ArrayList<>();
        for (Map.Entry<String, int[]> entry : definition.getAttributes().entrySet()) {
            int[] range = entry.getValue();
            for (Type type : Type.values()) {
                if (set.size() < SLOTS && type.name().equals(entry.getKey()) && range.length > 0) {
                    set.add(new Augment(type, set.size(), range.length > 1 ? range[0] : 0, range[range.length - 1]));
                }
            }
        }
        return set;
    }

    /** The chestplate, or the first piece of a suit without one (original {@code getCorePieceOfSet}). */
    @Nullable
    public static EquipmentSlot coreSlot(Hero hero) {
        List<EquipmentSlot> slots = hero.getRequiredSlots();
        return slots.contains(EquipmentSlot.CHEST) ? EquipmentSlot.CHEST : slots.isEmpty() ? null : slots.get(0);
    }

    public static boolean isCore(ItemStack stack) {
        Hero hero = SuperheroArmorItem.getHero(stack);
        return hero != null && stack.getItem() instanceof ArmorItem armor && armor.getEquipmentSlot() == coreSlot(hero);
    }

    public static int upgrades(ItemStack stack) {
        return stack.getTag() != null ? stack.getTag().getInt(TAG) : 0;
    }

    /** Upgrades applied to the augment at {@code index}. */
    public static int level(int upgrades, int index) {
        return upgrades >> index * 4 & 15;
    }

    public static void setLevel(ItemStack stack, int index, int level) {
        int upgrades = upgrades(stack) & ~(15 << index * 4) | (level & 15) << index * 4;
        stack.getOrCreateTag().putInt(TAG, upgrades);
    }

    public static boolean isMaxed(List<Augment> set, int upgrades) {
        return set.stream().allMatch(augment -> level(upgrades, augment.index()) >= augment.max() - augment.min());
    }

    /** The core piece the entity wears of this suit, or an empty stack. */
    public static ItemStack core(@Nullable LivingEntity entity, Hero hero) {
        EquipmentSlot slot = entity == null ? null : coreSlot(hero);
        if (slot == null) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = entity.getItemBySlot(slot);
        return SuperheroArmorItem.getHero(stack) == hero ? stack : ItemStack.EMPTY;
    }

    /** The attributes with the core piece's upgrades; augmented attributes a suit lacks start from zero. */
    public static List<AttributeEntry> augment(Hero hero, List<AttributeEntry> entries, ItemStack core) {
        int upgrades = upgrades(core);
        List<Augment> set = upgrades == 0 ? List.of() : of(hero);
        if (set.isEmpty()) {
            return entries;
        }
        List<AttributeEntry> result = new ArrayList<>(entries);
        for (Augment augment : set) {
            HeroAttribute attribute = augment.type().attribute();
            int level = level(upgrades, augment.index());
            if (attribute == null || level <= 0) {
                continue;
            }
            boolean present = false;
            for (int i = 0; i < result.size(); i++) {
                AttributeEntry entry = result.get(i);
                if (entry.attribute() == attribute) {
                    present = true;
                    result.set(i, new AttributeEntry(attribute,
                            augment.type().apply(entry.amount(), entry.operation(), level), entry.operation()));
                }
            }
            if (!present) {
                int operator = augment.type().defaultOperator;
                result.add(new AttributeEntry(attribute, augment.type().apply(0.0, operator, level), operator));
            }
        }
        return result;
    }

    /** The share of damage the suit's tier stops, raised by the core piece's upgrades. */
    public static double protection(Hero hero, double protection, ItemStack core) {
        int upgrades = upgrades(core);
        if (upgrades != 0) {
            for (Augment augment : of(hero)) {
                if (augment.type() == Type.DAMAGE_REDUCTION) {
                    return augment.type().apply(protection, 1, level(upgrades, augment.index()));
                }
            }
        }
        return protection;
    }
}
