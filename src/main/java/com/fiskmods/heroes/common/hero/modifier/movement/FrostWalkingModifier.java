package com.fiskmods.heroes.common.hero.modifier.movement;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.modifier.IHeroModifier;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

import java.util.ArrayList;
import java.util.List;

/**
 * Cryogenic frost-walking modifier ({@code fiskheroes:frost_walking}).
 * Freezes nearby water surface blocks into {@link Blocks#FROSTED_ICE} while not sneaking,
 * and grants immunity to hot-floor (magma) damage.
 */
public class FrostWalkingModifier implements IHeroModifier {
    public static final ResourceLocation ID = MovementHelper.id("frost_walking");
    public static final String DATA_FROST_WALKING = "fiskheroes:frost_walking";
    public static final String DATA_DISABLED = "fiskheroes:frost_walking_disabled";

    private static final int DEFAULT_RADIUS = 2;

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        if (data == null) return;

        boolean disabled = data.getBoolean(DATA_DISABLED);
        boolean sneaking = entity != null && entity.isShiftKeyDown();
        boolean active = !disabled && !sneaking;
        if (data.getBoolean(DATA_FROST_WALKING) != active) {
            data.set(DATA_FROST_WALKING, active, false);
        }

        if (!active || entity == null || entity.level() == null || entity.level().isClientSide()) {
            return;
        }

        Level level = entity.level();
        int radius = entry != null ? Math.max(1, Math.min(6, MovementHelper.getInt(entry.getConfig(), "radius", DEFAULT_RADIUS))) : DEFAULT_RADIUS;
        BlockPos feetBelow = BlockPos.containing(entity.getX(), entity.getY() - 0.5, entity.getZ());

        for (int[] offset : getFrostWalkOffsets(radius)) {
            BlockPos target = feetBelow.offset(offset[0], 0, offset[1]);
            freezeWaterAt(level, entity, target);
        }
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (!pressed || data == null) return;
        if (MovementHelper.matchesKey(entry, keyBindId, "FROST_WALKING")) {
            boolean nextDisabled = !data.getBoolean(DATA_DISABLED);
            data.set(DATA_DISABLED, nextDisabled, false);
            data.set(DATA_FROST_WALKING, !nextDisabled, true);
        }
    }

    @Override
    public float modifyIncomingDamage(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data, DamageSource source, float amount) {
        if (data != null && data.getBoolean(DATA_FROST_WALKING) && source != null && source.is(DamageTypes.HOT_FLOOR)) {
            return 0.0f;
        }
        return amount;
    }

    /**
     * Returns all horizontal {@code [dx, dz]} offsets within the circular frost-walk radius.
     */
    public static List<int[]> getFrostWalkOffsets(int radius) {
        int r = Math.max(1, radius);
        List<int[]> offsets = new ArrayList<>();
        int rSq = r * r;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (dx * dx + dz * dz <= rSq) {
                    offsets.add(new int[]{dx, dz});
                }
            }
        }
        return offsets;
    }

    private static void freezeWaterAt(Level level, LivingEntity entity, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        FluidState fluid = state.getFluidState();
        if (!fluid.is(FluidTags.WATER) || !fluid.isSource()) {
            return;
        }
        BlockState above = level.getBlockState(pos.above());
        if (!above.isAir() && above.blocksMotion()) {
            return;
        }
        BlockState frostedIce = Blocks.FROSTED_ICE.defaultBlockState();
        if (frostedIce.canSurvive(level, pos) && level.setBlockAndUpdate(pos, frostedIce)) {
            level.scheduleTick(pos, Blocks.FROSTED_ICE, Mth.nextInt(entity.getRandom(), 60, 120));
        }
    }
}
