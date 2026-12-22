package com.fiskmods.fisktag;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Data-driven FiskTag laser weapon definition parsed from {@code assets/fisktag/data/fisktag/weapons/*.json}.
 */
public record FiskTagWeaponDef(
        String id,
        String translationKey,
        String holdingPose,
        int cooldownTicks,
        float damage,
        int ammoCapacity,
        int reloadTimeTicks,
        float scopeZoom,
        boolean allowHeadshots,
        float headshotDamageBonus,
        List<ProjectileDef> projectiles,
        @Nullable String shootSound,
        Activation activation,
        Recoil recoil,
        Spread spread
) {
    /** {@code activation} of the weapon JSON; {@code NORMAL} when absent (original {@code ActivationAuto} defaults). */
    public record Activation(String type, int windup, boolean spinAnimation, int minTime, int chargeTime,
                             List<String> startSounds, List<String> chargedSounds, List<String> stopSounds,
                             int rate, int maxDuration, float moveSlowdown) {
        public static final Activation NORMAL = new Activation("NORMAL", 4, true, 0, 1, List.of(), List.of(), List.of(),
                3, 200, 0.8f);

        /** Fires on its own for as long as the button is held. */
        public boolean isAuto() {
            return "AUTO".equals(type);
        }

        /** Held and released (railgun), or charged first and fired by the next press (tesla gun). */
        public boolean isCharged() {
            return "CHARGED".equals(type) || "PRECHARGED".equals(type);
        }
    }

    public record Recoil(float amount, float cameraShake) {
        public static final Recoil DEFAULT = new Recoil(0.5f, 1.5f);
    }

    /** Accuracy multipliers of the original {@code Spread}, which also move the crosshair apart. */
    public record Spread(float base, float moving, float sneaking, float sprinting, float falling, float scoping) {
        public static final Spread DEFAULT = new Spread(1, 1, 1, 1, 1, 0.5f);
    }

    public boolean hasScope() {
        return scopeZoom > 0.0f;
    }

    public record ProjectileDef(
            String type,
            int count,
            float spread,
            float range,
            float speed,
            @Nullable String impactType,
            float impactRadius,
            int maxArcs,
            boolean piercing,
            int trail,
            @Nullable Arc arc
    ) {}

    /** Original {@code ImpactArc}: the shot jumps on from what it struck to the nearest body. */
    public record Arc(float range, float rangeOnHit, float speed, int trail) {}

    public float primaryRange() {
        if (projectiles.isEmpty()) return 64.0f;
        return projectiles.get(0).range() > 0 ? projectiles.get(0).range() : 64.0f;
    }
}
