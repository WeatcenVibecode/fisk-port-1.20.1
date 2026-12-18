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
        @Nullable String shootSound
) {
    public record ProjectileDef(
            String type,
            int count,
            float spread,
            float range,
            float speed,
            @Nullable String impactType,
            float impactRadius,
            int maxArcs,
            boolean piercing
    ) {}

    public float primaryRange() {
        if (projectiles.isEmpty()) return 64.0f;
        return projectiles.get(0).range() > 0 ? projectiles.get(0).range() : 64.0f;
    }
}
