package com.fiskmods.heroes.common.hero.modifier;

import com.fiskmods.heroes.common.hero.modifier.combat.CombatModifiers;
import com.fiskmods.heroes.common.hero.modifier.movement.MovementModifiers;
import net.minecraft.resources.ResourceLocation;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class ModifierRegistry {
    private static final Map<ResourceLocation, IHeroModifier> MODIFIERS = new LinkedHashMap<>();
    private static final Set<ResourceLocation> UNPORTED_SEEN = ConcurrentHashMap.newKeySet();

    static {
        register(new ControlledFlightModifier(new ResourceLocation("fiskheroes", "controlled_flight")));
        register(new FlightModifier(new ResourceLocation("fiskheroes", "flight")));
        register(new FlightModifier(new ResourceLocation("fiskheroes", "hover")));
        register(new FlightModifier(new ResourceLocation("fiskheroes", "propelled_flight")));
        register(new GlidingModifier());
        register(new SuperSpeedModifier());
        register(new RegenerationModifier(new ResourceLocation("fiskheroes", "healing_factor")));
        register(new RegenerationModifier(new ResourceLocation("fiskheroes", "regeneration")));
        register(new DamageDefenseModifier(new ResourceLocation("fiskheroes", "damage_resistance")));
        register(new DamageDefenseModifier(new ResourceLocation("fiskheroes", "damage_immunity")));
        register(new DamageDefenseModifier(new ResourceLocation("fiskheroes", "fire_immunity")));
        register(new DamageDefenseModifier(new ResourceLocation("fiskheroes", "fire_resistance")));
        register(new DamageDefenseModifier(new ResourceLocation("fiskheroes", "projectile_immunity")));
        register(new WaterBreathingModifier());
        register(new InvisibilityModifier());
        register(new TransformationModifier());
        register(new CooldownModifier());
        register(new MetalSkinModifier());
        register(new PotionImmunityModifier());
        register(new DamageBonusModifier());
        register(new DamageWeaknessModifier());
        register(new FireWeaknessModifier());
        register(new EterniumWeaknessModifier());
        register(new EnergyManipulationModifier());
        register(new ThornsModifier());
        register(new CactusRecruitmentModifier());
        MovementModifiers.registerAll();
        CombatModifiers.registerAll();
    }

    private ModifierRegistry() {}

    public static void register(IHeroModifier modifier) {
        MODIFIERS.put(modifier.getId(), modifier);
    }

    public static IHeroModifier get(ResourceLocation id) {
        IHeroModifier mod = MODIFIERS.get(id);
        if (mod != null) {
            return mod;
        }
        UNPORTED_SEEN.add(id);
        return new StubModifier(id);
    }

    public static Collection<IHeroModifier> getRegistered() {
        return Collections.unmodifiableCollection(MODIFIERS.values());
    }

    public static Set<ResourceLocation> getUnportedSeen() {
        return Collections.unmodifiableSet(UNPORTED_SEEN);
    }
}
