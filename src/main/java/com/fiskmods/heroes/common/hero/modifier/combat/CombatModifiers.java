package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.hero.modifier.IHeroModifier;
import com.fiskmods.heroes.common.hero.modifier.ModifierRegistry;

import java.util.List;

/**
 * Single registration entrypoint for all 31 Combat, Beams &amp; Summons modifiers
 * from Workstream 2.
 */
public final class CombatModifiers {
    public static final ChargedBeamModifier CHARGED_BEAM = new ChargedBeamModifier();
    public static final HeatVisionModifier HEAT_VISION = new HeatVisionModifier();
    public static final EnergyProjectionModifier ENERGY_PROJECTION = new EnergyProjectionModifier();
    public static final EnergyBlastModifier ENERGY_BLAST = new EnergyBlastModifier();
    public static final EnergyBoltModifier ENERGY_BOLT = new EnergyBoltModifier();
    public static final RepulsorBlastModifier REPULSOR_BLAST = new RepulsorBlastModifier();
    public static final FlameBlastModifier FLAME_BLAST = new FlameBlastModifier();
    public static final LightningCastModifier LIGHTNING_CAST = new LightningCastModifier();
    public static final SonicWavesModifier SONIC_WAVES = new SonicWavesModifier();
    public static final ChargedPunchModifier CHARGED_PUNCH = new ChargedPunchModifier();
    public static final BladeModifier BLADE = new BladeModifier();
    public static final ShieldModifier SHIELD = new ShieldModifier();
    public static final ShieldThrowingModifier SHIELD_THROWING = new ShieldThrowingModifier();
    public static final ArcheryModifier ARCHERY = new ArcheryModifier();
    public static final ArrowCatchingModifier ARROW_CATCHING = new ArrowCatchingModifier();
    public static final EquipmentModifier EQUIPMENT = new EquipmentModifier();
    public static final TentaclesModifier TENTACLES = new TentaclesModifier();
    public static final TelekinesisModifier TELEKINESIS = new TelekinesisModifier();
    public static final GravityManipulationModifier GRAVITY_MANIPULATION = new GravityManipulationModifier();
    public static final ShadowDomeModifier SHADOWDOME = new ShadowDomeModifier();
    public static final ShadowFormModifier SHADOWFORM = new ShadowFormModifier();
    public static final ShapeShiftingModifier SHAPE_SHIFTING = new ShapeShiftingModifier();
    public static final SpellcastingModifier SPELLCASTING = new SpellcastingModifier();
    public static final GroundSmashModifier GROUND_SMASH = new GroundSmashModifier();
    public static final EarthquakeModifier EARTHQUAKE = new EarthquakeModifier();
    public static final SpikeBurstModifier SPIKE_BURST = new SpikeBurstModifier();
    public static final CryoChargeModifier CRYO_CHARGE = new CryoChargeModifier();
    public static final IciclesModifier ICICLES = new IciclesModifier();
    public static final FireballModifier FIREBALL = new FireballModifier();
    public static final SentryModeModifier SENTRY_MODE = new SentryModeModifier();
    public static final SpeedDisintegrationModifier SPEED_DISINTEGRATION = new SpeedDisintegrationModifier();

    private static final List<IHeroModifier> ALL = List.of(
            CHARGED_BEAM,
            HEAT_VISION,
            ENERGY_PROJECTION,
            ENERGY_BLAST,
            ENERGY_BOLT,
            REPULSOR_BLAST,
            FLAME_BLAST,
            LIGHTNING_CAST,
            SONIC_WAVES,
            CHARGED_PUNCH,
            BLADE,
            SHIELD,
            SHIELD_THROWING,
            ARCHERY,
            ARROW_CATCHING,
            EQUIPMENT,
            TENTACLES,
            TELEKINESIS,
            GRAVITY_MANIPULATION,
            SHADOWDOME,
            SHADOWFORM,
            SHAPE_SHIFTING,
            SPELLCASTING,
            GROUND_SMASH,
            EARTHQUAKE,
            SPIKE_BURST,
            CRYO_CHARGE,
            ICICLES,
            FIREBALL,
            SENTRY_MODE,
            SPEED_DISINTEGRATION
    );

    private CombatModifiers() {}

    public static void registerAll() {
        for (IHeroModifier modifier : ALL) {
            ModifierRegistry.register(modifier);
        }
    }

    public static List<IHeroModifier> all() {
        return ALL;
    }
}
