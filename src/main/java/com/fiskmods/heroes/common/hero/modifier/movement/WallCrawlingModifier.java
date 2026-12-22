package com.fiskmods.heroes.common.hero.modifier.movement;

import com.fiskmods.heroes.common.flight.CeilingCrawl;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.modifier.IHeroModifier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Wall-crawling modifier ({@code fiskheroes:wall_crawling}).
 * Detects adjacent solid walls, updates {@code fiskheroes:wall_crawling}, resets fall distance,
 * and applies vertical climb/cling motion.
 */
public class WallCrawlingModifier implements IHeroModifier {
    public static final ResourceLocation ID = MovementHelper.id("wall_crawling");
    public static final String DATA_WALL_CRAWLING = "fiskheroes:wall_crawling";
    public static final String DATA_DISABLED = "fiskheroes:wall_crawling_disabled";

    private static final double CLIMB_SPEED = 0.24;

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        if (data == null) return;
        if (entity == null) return;

        if (data.getBoolean(DATA_DISABLED)) {
            CeilingCrawl.set(data, false);
        } else {
            CeilingCrawl.serverTick(entity, data);
        }
        if (data.getBoolean(DATA_DISABLED) || CeilingCrawl.isCrawling(data) || entity.isInWater() || data.getBoolean("fiskheroes:flying")) {
            if (data.getBoolean(DATA_WALL_CRAWLING)) {
                data.set(DATA_WALL_CRAWLING, false, true);
            }
            return;
        }

        boolean touchingWall = entity.horizontalCollision || isAdjacentToSolidWall(entity);
        if (touchingWall) {
            if (!data.getBoolean(DATA_WALL_CRAWLING)) {
                data.set(DATA_WALL_CRAWLING, true, true);
            }
            entity.fallDistance = 0.0f;

            if (!(entity instanceof net.minecraft.world.entity.player.Player)) {
                Vec3 nextVel = computeWallClimbMotion(
                        entity.getDeltaMovement(),
                        entity.getXRot(),
                        entity.zza,
                        entity.isShiftKeyDown()
                );
                entity.setDeltaMovement(nextVel);
                entity.hurtMarked = true;
            }
        } else if (data.getBoolean(DATA_WALL_CRAWLING)) {
            data.set(DATA_WALL_CRAWLING, false, true);
        }
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (!pressed || data == null) return;
        if (MovementHelper.matchesKey(entry, keyBindId, "WALL_CRAWLING")) {
            boolean nextDisabled = !data.getBoolean(DATA_DISABLED);
            data.set(DATA_DISABLED, nextDisabled, false);
            if (nextDisabled && data.getBoolean(DATA_WALL_CRAWLING)) {
                data.set(DATA_WALL_CRAWLING, false, true);
            }
        }
    }

    /**
     * Computes vertical climbing/clinging velocity along a wall.
     */
    public static Vec3 computeWallClimbMotion(Vec3 currentVel, float xRotDegrees, float forwardInput, boolean sneaking) {
        if (sneaking) {
            // Cling stationary to the wall
            return new Vec3(currentVel.x * 0.4, 0.0, currentVel.z * 0.4);
        }
        if (forwardInput > 0.05f) {
            double vy = xRotDegrees > 35.0f ? -CLIMB_SPEED : CLIMB_SPEED;
            return new Vec3(currentVel.x, vy, currentVel.z);
        }
        // Hold steady when near-stationary against a wall
        double clampedY = Math.max(currentVel.y, -0.04);
        return new Vec3(currentVel.x, clampedY, currentVel.z);
    }

    private static boolean isAdjacentToSolidWall(LivingEntity entity) {
        Level level = entity.level();
        if (level == null) return false;

        int bx = Mth.floor(entity.getX());
        int by = Mth.floor(entity.getY() + 0.5);
        int bz = Mth.floor(entity.getZ());
        BlockPos center = new BlockPos(bx, by, bz);

        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos adj = center.relative(dir);
            BlockState state = level.getBlockState(adj);
            if (!state.isAir() && state.blocksMotion()) {
                double dx = Math.abs(entity.getX() - (adj.getX() + 0.5));
                double dz = Math.abs(entity.getZ() - (adj.getZ() + 0.5));
                double threshold = (entity.getBbWidth() * 0.5) + 0.65;
                if (dx <= threshold && dz <= threshold) {
                    return true;
                }
            }
        }
        return false;
    }
}
