package com.fiskmods.heroes.pack;

import com.fiskmods.heroes.common.hero.PrimaryWeapon;
import com.fiskmods.heroes.common.hero.AttributeEntry;
import com.fiskmods.heroes.common.hero.AttributeProfile;
import com.fiskmods.heroes.common.hero.DamageProfile;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroAttribute;
import com.fiskmods.heroes.common.hero.KeyBindDef;
import net.minecraft.resources.ResourceLocation;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.Function;
import org.mozilla.javascript.NativeArray;
import org.mozilla.javascript.Scriptable;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class HeroBuilder {
    private final ResourceLocation id;
    private final Scriptable scope;

    private String name = "";
    @Nullable
    private String version = null;
    private final List<String> aliases = new ArrayList<>();
    private int tier = 1;
    private boolean hidden = false;
    private float defaultScale = 1.0f;

    @Nullable
    private String helmet = null;
    @Nullable
    private String chestplate = null;
    @Nullable
    private String leggings = null;
    @Nullable
    private String boots = null;

    private final List<ResourceLocation> powers = new ArrayList<>();
    private final List<String> equipment = new ArrayList<>();
    private final List<PrimaryWeapon> weapons = new ArrayList<>();
    private final List<AttributeEntry> baseAttributes = new ArrayList<>();
    private final Map<String, AttributeProfile> attributeProfiles = new LinkedHashMap<>();
    private final Map<String, DamageProfile> damageProfiles = new LinkedHashMap<>();
    private final List<KeyBindDef> keyBinds = new ArrayList<>();
    private final Map<String, Hero.KeyBindAction> keyBindActions = new LinkedHashMap<>();
    private final Map<String, Object> soundEvents = new LinkedHashMap<>();
    private final Map<String, Object> soundOverrides = new LinkedHashMap<>();

    @Nullable
    private Hero.TickHandler tickHandler;
    @Nullable
    private Hero.ModifierPredicate modifierEnabled;
    @Nullable
    private Hero.KeyBindPredicate keyBindEnabled;
    @Nullable
    private Hero.StringPredicate hasProperty;
    @Nullable
    private Hero.StringPredicate hasPermission;
    @Nullable
    private Hero.TierOverride tierOverride;
    @Nullable
    private Hero.ProfileSelector attributeProfileSelector;
    @Nullable
    private Hero.ProfileSelector damageProfileSelector;
    private final Map<String, Hero.SuppliedFunction> suppliedFunctions = new LinkedHashMap<>();

    public HeroBuilder(ResourceLocation id, Scriptable scope) {
        this.id = id;
        this.scope = scope;
        this.name = "hero." + id.getNamespace() + "." + id.getPath() + ".name";
    }

    public void setName(String name) {
        this.name = name;
    }

    public void setVersion(String version) {
        this.version = version;
    }

    public void setAliases(Object... args) {
        for (Object arg : args) {
            if (arg instanceof NativeArray arr) {
                for (Object item : arr) {
                    if (item != null) aliases.add(Context.toString(item));
                }
            } else if (arg != null) {
                aliases.add(Context.toString(arg));
            }
        }
    }

    public void setTier(int tier) {
        this.tier = tier;
    }

    public void hide() {
        this.hidden = true;
    }

    public void setDefaultScale(double scale) {
        this.defaultScale = (float) scale;
    }

    public void setHelmet(String key) {
        this.helmet = key;
    }

    public void setChestplate(String key) {
        this.chestplate = key;
    }

    public void setLeggings(String key) {
        this.leggings = key;
    }

    public void setBoots(String key) {
        this.boots = key;
    }

    public void addPowers(Object... args) {
        for (Object arg : args) {
            if (arg instanceof NativeArray arr) {
                for (Object item : arr) {
                    if (item != null) powers.add(parseLocation(Context.toString(item)));
                }
            } else if (arg != null) {
                powers.add(parseLocation(Context.toString(arg)));
            }
        }
    }

    public void addAttribute(String attributeName, double amount, int operation) {
        baseAttributes.add(new AttributeEntry(HeroAttribute.fromName(attributeName), amount, operation));
    }

    public void addAttributeProfile(String profileName, Function configurator) {
        AttributeProfile profile = new AttributeProfile(profileName);
        if (configurator != null) {
            HeroScriptEngine.callWithCurrentOrNewContext((cx, s) -> {
                configurator.call(cx, s, s, new Object[]{Context.javaToJS(profile, s)});
                return null;
            }, scope);
        }
        attributeProfiles.put(profileName, profile);
    }

    public void addDamageProfile(String profileName, Object rawProfile) {
        if (rawProfile instanceof Map<?, ?> map) {
            damageProfiles.put(profileName, DamageProfile.fromMap(profileName, map));
        } else {
            damageProfiles.put(profileName, new DamageProfile(profileName, 0.0, Map.of(), Map.of()));
        }
    }

    // Methods of the original's JSHero that packs may still call

    /** Deprecated in the original too: fabricator recipes took its place. */
    public void setCosmic() {}

    /** Deprecated form of {@code addPrimaryEquipment}: the only primary weapon. */
    public void setPrimaryEquipment(String itemSpec) {
        weapons.clear();
        addPrimaryEquipment(itemSpec, true);
    }

    /** Accepted so that the pack loads; the port has no hook for it. */
    public void setOnToggleMask(Function fn) {}

    /** Accepted so that the pack loads; the port has no per-wearer game rules. */
    public void setRuleValueModifier(Function fn) {}

    public void addEquipment(String id, int metadata) {
        addEquipment(id);
    }

    public void addEquipment(String id, String nbt) {
        addEquipment(id);
    }

    public void addEquipment(String id, int metadata, String nbt) {
        addEquipment(id);
    }

    public void supplyFunction(String functionName, String value) {
        if (functionName != null) {
            suppliedFunctions.put(functionName, entity -> value);
        }
    }

    public void supplyFunction(String functionName, double value) {
        if (functionName != null) {
            suppliedFunctions.put(functionName, entity -> value);
        }
    }

    public void addEquipment(String itemSpec) {
        if (itemSpec != null) {
            equipment.add(itemSpec);
        }
    }

    public void addEquipment(String itemSpec, boolean ignoredFlag) {
        addEquipment(itemSpec);
    }

    public void addPrimaryEquipment(String itemSpec, boolean included) {
        addPrimaryEquipment(itemSpec, included, null);
    }

    public void addPrimaryEquipment(String itemSpec, boolean included, Function predicate) {
        if (itemSpec != null) {
            weapons.add(new PrimaryWeapon(itemSpec, included, predicate == null
                    ? stack -> true : HeroScriptEngine.wrapItemPredicate(scope, predicate)));
            equipment.add(itemSpec);
        }
    }

    public void addKeyBind(String keyId, String translationKey, int slot) {
        keyBinds.add(new KeyBindDef(keyId, translationKey, slot));
    }

    public void addKeyBindFunc(String keyId, Function action, String translationKey, int slot) {
        keyBinds.add(new KeyBindDef(keyId, translationKey, slot));
        if (action != null) {
            keyBindActions.put(keyId, HeroScriptEngine.wrapKeyBindAction(scope, action));
        }
    }

    public void addSoundEvent(String eventKey, Object soundObj) {
        soundEvents.put(eventKey, soundObj);
    }

    public void addSoundOverrides(String overrideKey, Object overrideObj) {
        soundOverrides.put(overrideKey, overrideObj);
    }

    public void setTickHandler(Function fn) {
        this.tickHandler = fn == null ? null : HeroScriptEngine.wrapTickHandler(scope, fn);
    }

    public void setModifierEnabled(Function fn) {
        this.modifierEnabled = fn == null ? null : HeroScriptEngine.wrapModifierPredicate(scope, fn);
    }

    public void setKeyBindEnabled(Function fn) {
        this.keyBindEnabled = fn == null ? null : HeroScriptEngine.wrapKeyBindPredicate(scope, fn);
    }

    public void setHasProperty(Function fn) {
        this.hasProperty = fn == null ? null : HeroScriptEngine.wrapStringPredicate(scope, fn);
    }

    public void setHasPermission(Function fn) {
        this.hasPermission = fn == null ? null : HeroScriptEngine.wrapStringPredicate(scope, fn);
    }

    public void setTierOverride(Function fn) {
        this.tierOverride = fn == null ? null : HeroScriptEngine.wrapTierOverride(scope, fn);
    }

    public void setAttributeProfile(Function fn) {
        this.attributeProfileSelector = fn == null ? null : HeroScriptEngine.wrapProfileSelector(scope, fn);
    }

    public void setDamageProfile(Function fn) {
        this.damageProfileSelector = fn == null ? null : HeroScriptEngine.wrapProfileSelector(scope, fn);
    }

    /** A function given as a constant, e.g. {@code supplyFunction("canAim", true)}. */
    public void supplyFunction(String functionName, boolean value) {
        if (functionName != null) {
            suppliedFunctions.put(functionName, entity -> value);
        }
    }

    public void supplyFunction(String functionName, Function fn) {
        if (functionName != null && fn != null) {
            suppliedFunctions.put(functionName, HeroScriptEngine.wrapSuppliedFunction(scope, fn));
        }
    }

    public Hero build() {
        return new Hero(
                id, name, version, aliases, tier, hidden, defaultScale,
                helmet, chestplate, leggings, boots,
                powers, equipment, weapons,
                baseAttributes, attributeProfiles, damageProfiles,
                keyBinds, keyBindActions, soundEvents, soundOverrides,
                tickHandler, modifierEnabled, keyBindEnabled, hasProperty, hasPermission,
                tierOverride, attributeProfileSelector, damageProfileSelector, suppliedFunctions
        );
    }

    private static ResourceLocation parseLocation(String raw) {
        return raw.contains(":") ? new ResourceLocation(raw) : new ResourceLocation("fiskheroes", raw);
    }
}
