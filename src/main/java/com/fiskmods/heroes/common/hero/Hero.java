package com.fiskmods.heroes.common.hero;

import net.minecraft.world.item.ItemStack;
import com.fiskmods.heroes.common.augment.Augments;
import com.fiskmods.heroes.common.data.HeroDataManagerProxy;
import com.fiskmods.heroes.common.data.HeroEntityProxy;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public class Hero {

    @FunctionalInterface
    public interface TickHandler {
        void tick(HeroEntityProxy entity, HeroDataManagerProxy manager);
    }

    @FunctionalInterface
    public interface ModifierPredicate {
        boolean isEnabled(HeroEntityProxy entity, ModifierEntry modifier);
    }

    @FunctionalInterface
    public interface KeyBindPredicate {
        boolean isEnabled(HeroEntityProxy entity, String keyBind);
    }

    @FunctionalInterface
    public interface KeyBindAction {
        boolean onPress(HeroEntityProxy player, HeroDataManagerProxy manager);
    }

    @FunctionalInterface
    public interface StringPredicate {
        boolean test(HeroEntityProxy entity, String key);
    }

    @FunctionalInterface
    public interface TierOverride {
        int getTier(HeroEntityProxy entity);
    }

    @FunctionalInterface
    public interface ProfileSelector {
        @Nullable
        String select(HeroEntityProxy entity);
    }

    @FunctionalInterface
    public interface SuppliedFunction {
        @Nullable
        Object invoke(HeroEntityProxy entity);
    }

    private final ResourceLocation id;
    private final String name;
    @Nullable
    private final String version;
    private final List<String> aliases;
    private final int tier;
    private final boolean hidden;
    private final float defaultScale;

    @Nullable
    private final String helmet;
    @Nullable
    private final String chestplate;
    @Nullable
    private final String leggings;
    @Nullable
    private final String boots;

    private final List<ResourceLocation> powers;
    private final List<String> equipment;
    private final List<PrimaryWeapon> weapons;
    private final List<AttributeEntry> baseAttributes;
    private final Map<String, AttributeProfile> attributeProfiles;
    private final Map<String, DamageProfile> damageProfiles;
    private final List<KeyBindDef> keyBinds;
    private final Map<String, KeyBindAction> keyBindActions;
    private final Map<String, Object> soundEvents;
    private final Map<String, Object> soundOverrides;

    @Nullable
    private final TickHandler tickHandler;
    @Nullable
    private final ModifierPredicate modifierEnabled;
    @Nullable
    private final KeyBindPredicate keyBindEnabled;
    @Nullable
    private final StringPredicate hasProperty;
    @Nullable
    private final StringPredicate hasPermission;
    @Nullable
    private final TierOverride tierOverride;
    @Nullable
    private final ProfileSelector attributeProfileSelector;
    @Nullable
    private final ProfileSelector damageProfileSelector;
    private final Map<String, SuppliedFunction> suppliedFunctions;

    public Hero(
            ResourceLocation id,
            String name,
            @Nullable String version,
            List<String> aliases,
            int tier,
            boolean hidden,
            float defaultScale,
            @Nullable String helmet,
            @Nullable String chestplate,
            @Nullable String leggings,
            @Nullable String boots,
            List<ResourceLocation> powers,
            List<String> equipment,
            List<PrimaryWeapon> weapons,
            List<AttributeEntry> baseAttributes,
            Map<String, AttributeProfile> attributeProfiles,
            Map<String, DamageProfile> damageProfiles,
            List<KeyBindDef> keyBinds,
            Map<String, KeyBindAction> keyBindActions,
            Map<String, Object> soundEvents,
            Map<String, Object> soundOverrides,
            @Nullable TickHandler tickHandler,
            @Nullable ModifierPredicate modifierEnabled,
            @Nullable KeyBindPredicate keyBindEnabled,
            @Nullable StringPredicate hasProperty,
            @Nullable StringPredicate hasPermission,
            @Nullable TierOverride tierOverride,
            @Nullable ProfileSelector attributeProfileSelector,
            @Nullable ProfileSelector damageProfileSelector,
            Map<String, SuppliedFunction> suppliedFunctions
    ) {
        this.id = id;
        this.name = name;
        this.version = version;
        this.aliases = Collections.unmodifiableList(aliases);
        this.tier = tier;
        this.hidden = hidden;
        this.defaultScale = defaultScale;
        this.helmet = helmet;
        this.chestplate = chestplate;
        this.leggings = leggings;
        this.boots = boots;
        this.powers = Collections.unmodifiableList(powers);
        this.equipment = Collections.unmodifiableList(equipment);
        this.weapons = Collections.unmodifiableList(weapons);
        this.baseAttributes = Collections.unmodifiableList(baseAttributes);
        this.attributeProfiles = Collections.unmodifiableMap(attributeProfiles);
        this.damageProfiles = Collections.unmodifiableMap(damageProfiles);
        this.keyBinds = Collections.unmodifiableList(keyBinds);
        this.keyBindActions = Collections.unmodifiableMap(keyBindActions);
        this.soundEvents = Collections.unmodifiableMap(soundEvents);
        this.soundOverrides = Collections.unmodifiableMap(soundOverrides);
        this.tickHandler = tickHandler;
        this.modifierEnabled = modifierEnabled;
        this.keyBindEnabled = keyBindEnabled;
        this.hasProperty = hasProperty;
        this.hasPermission = hasPermission;
        this.tierOverride = tierOverride;
        this.attributeProfileSelector = attributeProfileSelector;
        this.damageProfileSelector = damageProfileSelector;
        this.suppliedFunctions = Collections.unmodifiableMap(suppliedFunctions);
    }

    /** The suit this is a variant of (original {@code HeroIteration}), if it is one. */
    private Hero base;
    private String variantKey;
    private String variantName;
    private boolean vanity;

    /**
     * A look of this suit: everything is shared but the id (which picks the renderer and icon), the piece names and
     * the name of the variant.
     */
    public Hero variant(String key, String variantName, Map<EquipmentSlot, String> pieces, boolean vanity) {
        Hero hero = new Hero(new ResourceLocation(id.getNamespace(), id.getPath() + "_" + key), name, version,
                List.of(), tier, hidden, defaultScale,
                helmet == null ? null : pieces.getOrDefault(EquipmentSlot.HEAD, helmet),
                chestplate == null ? null : pieces.getOrDefault(EquipmentSlot.CHEST, chestplate),
                leggings == null ? null : pieces.getOrDefault(EquipmentSlot.LEGS, leggings),
                boots == null ? null : pieces.getOrDefault(EquipmentSlot.FEET, boots),
                powers, equipment, weapons, baseAttributes, attributeProfiles, damageProfiles, keyBinds, keyBindActions,
                soundEvents, soundOverrides, tickHandler, modifierEnabled, keyBindEnabled, hasProperty, hasPermission,
                tierOverride, attributeProfileSelector, damageProfileSelector, suppliedFunctions);
        hero.base = this;
        hero.variantKey = key;
        hero.variantName = variantName;
        hero.vanity = vanity;
        return hero;
    }

    /** As scripts name the suit: the original's {@code domain:hero}, or {@code domain:hero/variant}. */
    public String suitName() { return base != null ? base.id + "/" + variantKey : id.toString(); }

    /** The suit itself; {@code this} unless a variant. */
    public Hero base() { return base != null ? base : this; }
    public boolean isVariant() { return base != null; }
    @Nullable public String getVariantKey() { return variantKey; }
    @Nullable public String getVariantName() { return variantName; }
    /** A variant that is a reward in the original. */
    public boolean isVanity() { return vanity; }

    public ResourceLocation getId() { return id; }
    public String getName() { return name; }
    @Nullable public String getVersion() { return version; }
    public List<String> getAliases() { return aliases; }
    public int getTier() { return tier; }
    public boolean isHidden() { return hidden; }
    public float getDefaultScale() { return defaultScale; }
    @Nullable public String getHelmet() { return helmet; }
    @Nullable public String getChestplate() { return chestplate; }
    @Nullable public String getLeggings() { return leggings; }
    @Nullable public String getBoots() { return boots; }
    public List<ResourceLocation> getPowers() { return powers; }
    public List<String> getEquipment() { return equipment; }
    public List<PrimaryWeapon> getWeapons() { return weapons; }
    public List<AttributeEntry> getBaseAttributes() { return baseAttributes; }
    public Map<String, AttributeProfile> getAttributeProfiles() { return attributeProfiles; }
    public Map<String, DamageProfile> getDamageProfiles() { return damageProfiles; }
    public List<KeyBindDef> getKeyBinds() { return keyBinds; }
    public Map<String, KeyBindAction> getKeyBindActions() { return keyBindActions; }
    public Map<String, Object> getSoundEvents() { return soundEvents; }
    public Map<String, Object> getSoundOverrides() { return soundOverrides; }
    @Nullable public TickHandler getTickHandler() { return tickHandler; }
    @Nullable public ModifierPredicate getModifierEnabled() { return modifierEnabled; }
    @Nullable public KeyBindPredicate getKeyBindEnabled() { return keyBindEnabled; }
    @Nullable public StringPredicate getHasProperty() { return hasProperty; }
    @Nullable public StringPredicate getHasPermission() { return hasPermission; }
    @Nullable public TierOverride getTierOverride() { return tierOverride; }
    @Nullable public ProfileSelector getAttributeProfileSelector() { return attributeProfileSelector; }
    @Nullable public ProfileSelector getDamageProfileSelector() { return damageProfileSelector; }
    public Map<String, SuppliedFunction> getSuppliedFunctions() { return suppliedFunctions; }

    @Nullable
    public String getPieceKey(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> helmet;
            case CHEST -> chestplate;
            case LEGS -> leggings;
            case FEET -> boots;
            default -> null;
        };
    }

    public List<EquipmentSlot> getRequiredSlots() {
        List<EquipmentSlot> slots = new ArrayList<>(4);
        if (helmet != null) slots.add(EquipmentSlot.HEAD);
        if (chestplate != null) slots.add(EquipmentSlot.CHEST);
        if (leggings != null) slots.add(EquipmentSlot.LEGS);
        if (boots != null) slots.add(EquipmentSlot.FEET);
        return slots;
    }

    public int resolveTier(HeroEntityProxy entity) {
        if (tierOverride != null && entity != null) {
            return tierOverride.getTier(entity);
        }
        return tier;
    }

    public boolean isModifierEnabled(HeroEntityProxy entity, ModifierEntry entry) {
        if (modifierEnabled == null || entity == null) {
            return true;
        }
        return modifierEnabled.isEnabled(entity, entry);
    }

    public boolean isKeyBindEnabled(HeroEntityProxy entity, String keyBindId) {
        if (keyBindEnabled == null || entity == null) {
            return true;
        }
        return keyBindEnabled.isEnabled(entity, keyBindId);
    }

    /** The attributes in force for a wearer, the Suit Augmentor's upgrades included. */
    public List<AttributeEntry> resolveAttributes(@Nullable HeroEntityProxy entity) {
        List<AttributeEntry> attributes = profileAttributes(activeProfile(entity));
        return entity == null ? attributes : Augments.augment(this, attributes, augmentCore(entity));
    }

    /** The piece whose upgrades count, empty while the active profile revokes augments. */
    public ItemStack augmentCore(HeroEntityProxy entity) {
        AttributeProfile profile = activeProfile(entity);
        return profile != null && profile.isRevokeAugments() ? ItemStack.EMPTY
                : Augments.core(entity.getBridge().entity(), this);
    }

    @Nullable
    private AttributeProfile activeProfile(@Nullable HeroEntityProxy entity) {
        if (attributeProfileSelector == null || entity == null) {
            return null;
        }
        String profileName = attributeProfileSelector.select(entity);
        return profileName == null ? null : attributeProfiles.get(profileName);
    }

    private List<AttributeEntry> profileAttributes(@Nullable AttributeProfile profile) {
        if (profile == null) {
            return baseAttributes;
        }
        if (!profile.isInheritDefaults()) {
            return profile.getAttributes();
        }
        List<AttributeEntry> merged = new ArrayList<>(baseAttributes);
        merged.addAll(profile.getAttributes());
        return merged;
    }
}
