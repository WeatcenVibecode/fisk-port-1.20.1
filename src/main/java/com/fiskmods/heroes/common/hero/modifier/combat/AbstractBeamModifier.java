package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.DamageProfile;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Shared base class for continuous and charged beam modifiers:
 * {@code charged_beam}, {@code heat_vision}, {@code energy_projection},
 * {@code flame_blast}, and {@code sonic_waves}.
 */
public abstract class AbstractBeamModifier extends AbstractCombatModifier {

    protected AbstractBeamModifier(String path) {
        super(path);
    }

    public static final int IMPACT_PARTICLES_PER_TICK = 2;

    protected CombatHelper.RaycastTarget fireBeamTick(LivingEntity entity, ModifierEntry entry, IHeroData data,
                                                       ParticleOptions particle, boolean canHeatBlocks) {
        JsonObject cfg = entry.getConfig();
        double range = CombatHelper.getDouble(cfg, "range", defaultRange());
        double radius = CombatHelper.getDouble(cfg, "radius", defaultRadius());
        boolean canGrief = CombatHelper.getBoolean(cfg, "canDoGriefing", true);
        DamageProfile profile = CombatHelper.getDamageProfile(cfg, id.getPath());

        Vec3 start = entity.getEyePosition();
        Vec3 look = entity.getLookAngle().normalize();

        CombatEntityHooks.ProjectileLauncher hook = CombatEntityHooks.getProjectileLauncher();
        if (hook != null && hook.launch(entity, id, profile, cfg, start, look)) {
            return new CombatHelper.RaycastTarget(start.add(look.scale(range)), null, null);
        }

        CombatHelper.RaycastTarget hit = CombatHelper.raycast(entity, range, radius);
        // The 3D beam itself is drawn client-side (BeamTrailRenderer). Spraying up to 24 particles per tick along
        // the whole beam piled up into an opaque white cloud around the camera (Iteration 3 visual bug 1), so only
        // a small impact puff is spawned at the hit point now.
        if (particle != null && (hit.entity() != null || hit.blockPos() != null)) {
            CombatHelper.spawnImpactParticles(entity.level(), particle, hit.hitPos(), IMPACT_PARTICLES_PER_TICK);
        }

        if (hit.entity() != null) {
            CombatHelper.applyDamageProfile(entity, hit.entity(), profile, defaultDamage(), 1.0f, look, defaultKnockback(cfg));
        } else if (hit.blockPos() != null && canGrief && canHeatBlocks && CombatHelper.canGrief(entity)) {
            applyThermalBlockEffect(entity.level(), hit.blockPos());
        }

        if (entity.tickCount % 5 == 0) {
            CombatHelper.playConfiguredSound(entity, cfg, "BEAM_AMBIENT", 0.7f, 1.0f);
        }

        return hit;
    }

    protected void applyThermalBlockEffect(Level level, BlockPos pos) {
        if (level.isClientSide()) return;
        BlockState state = level.getBlockState(pos);
        if (state.is(Blocks.ICE) || state.is(Blocks.FROSTED_ICE)) {
            level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
        } else if (state.is(Blocks.SNOW) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.POWDER_SNOW)) {
            level.removeBlock(pos, false);
        }
    }

    protected double defaultRange() {
        return 32.0;
    }

    protected double defaultRadius() {
        return 0.1;
    }

    protected float defaultDamage() {
        return 4.0f;
    }

    protected float defaultKnockback(JsonObject cfg) {
        return CombatHelper.getFloat(cfg, "knockback", 0.0f);
    }

    protected ParticleOptions defaultParticle() {
        return null;
    }
}
