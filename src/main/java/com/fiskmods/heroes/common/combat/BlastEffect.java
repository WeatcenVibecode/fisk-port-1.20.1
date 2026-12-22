package com.fiskmods.heroes.common.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * The short beam from a caster to the point hit (original {@code EntityLightningCast} and
 * {@code EntityEnergyDischarge}), told to clients through the caster's data.
 */
public final class BlastEffect {
    public static final String KEY = "fiskheroes:blast";
    public static final int TICKS = 7;

    private BlastEffect() {
    }

    /** {@code property} names the renderer's bound beam that draws it. */
    public static void cast(LivingEntity caster, IHeroData data, String property, Vec3 target) {
        data.set(KEY, property + ";" + target.x + ";" + target.y + ";" + target.z + ";" + caster.level().getGameTime(),
                true);
    }
}
