package com.fiskmods.heroes.common.hero.modifier.combat;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.DamageProfile;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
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

        // Original onShoot: these beams get through a victim's hit cooldown every few ticks
        int pierce = switch (id.getPath()) {
            case "energy_projection" -> 4;
            case "charged_beam" -> 6;
            default -> 0;
        };
        if (hit.entity() != null && pierce > 0 && entity.tickCount % pierce == 0) {
            hit.entity().invulnerableTime = 0;
        }
        if (hit.entity() != null) {
            CombatHelper.applyDamageProfile(entity, hit.entity(), profile, defaultDamage(), 1.0f, look, defaultKnockback(cfg));
        } else if (hit.blockPos() != null && canGrief && canHeatBlocks && CombatHelper.canGrief(entity)) {
            // Original Griefing.melt flags: the charged beam and heat vision also smelt, energy projection only
            // melts ice
            applyThermalBlockEffect(entity.level(), hit.blockPos(),
                    "charged_beam".equals(id.getPath()) || "heat_vision".equals(id.getPath())
                            || "flame_blast".equals(id.getPath()));
        }

        return hit;
    }

    /** Original {@code Griefing.melt}: ice turns to water, and a block that smelts into a block becomes it. */
    protected void applyThermalBlockEffect(Level level, BlockPos pos, boolean smelt) {
        if (level.isClientSide()) return;
        BlockState state = level.getBlockState(pos);
        if (state.is(Blocks.ICE) || state.is(Blocks.FROSTED_ICE)) {
            if (level.dimensionType().ultraWarm()) {
                level.removeBlock(pos, false);
            } else {
                level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
            }
            return;
        }
        if (!smelt || state.isAir() || level.getBlockEntity(pos) != null) {
            return;
        }
        level.getRecipeManager()
                .getRecipeFor(RecipeType.SMELTING, new SimpleContainer(new ItemStack(state.getBlock())), level)
                .map(recipe -> recipe.getResultItem(level.registryAccess()).getItem())
                .ifPresent(result -> {
                    if (result instanceof BlockItem block) {
                        level.setBlockAndUpdate(pos, block.getBlock().defaultBlockState());
                    }
                });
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
