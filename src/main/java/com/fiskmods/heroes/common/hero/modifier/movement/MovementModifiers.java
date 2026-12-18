package com.fiskmods.heroes.common.hero.modifier.movement;

import com.fiskmods.heroes.common.hero.modifier.ModifierRegistry;

/**
 * Central registration entrypoint for all Workstream 1 Movement &amp; Physics modifiers.
 */
public final class MovementModifiers {
    private MovementModifiers() {
    }

    public static void registerAll() {
        ModifierRegistry.register(new WebSwingingModifier());
        ModifierRegistry.register(new WebZipModifier());
        ModifierRegistry.register(new WallCrawlingModifier());
        ModifierRegistry.register(new LeapingModifier());
        ModifierRegistry.register(new SizeManipulationModifier());
        ModifierRegistry.register(new IntangibilityModifier());
        ModifierRegistry.register(new TeleportationModifier());
        ModifierRegistry.register(new SlowMotionModifier());
        ModifierRegistry.register(new FrostWalkingModifier());
    }
}
