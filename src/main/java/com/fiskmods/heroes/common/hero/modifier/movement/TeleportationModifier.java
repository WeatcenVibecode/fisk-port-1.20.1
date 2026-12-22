package com.fiskmods.heroes.common.hero.modifier.movement;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.modifier.IHeroModifier;
import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * Instant spatial teleportation modifier ({@code fiskheroes:teleportation}).
 * Reads {@code range} (default 64.0) and {@code canReachMoon} from power JSON and teleports
 * the player safely along their look ray when {@code TELEPORT} is pressed.
 */
public class TeleportationModifier implements IHeroModifier {
    public static final ResourceLocation ID = MovementHelper.id("teleportation");
    public static final String DATA_COOLDOWN = "fiskheroes:teleport_cooldown";
    public static final String DATA_LAST_X = "fiskheroes:teleport_last_x";
    public static final String DATA_LAST_Y = "fiskheroes:teleport_last_y";
    public static final String DATA_LAST_Z = "fiskheroes:teleport_last_z";
    public static final String DATA_COUNT = "fiskheroes:teleport_count";
    public static final String DATA_DELAY = "fiskheroes:teleport_delay";
    private static final int TELEPORT_DELAY_TICKS = 6;

    private static final double DEFAULT_RANGE = 64.0;
    private static final int COOLDOWN_TICKS = 10;

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    public void tick(LivingEntity entity, Hero hero, ModifierEntry entry, IHeroData data) {
        if (data == null) return;
        int cd = data.getInt(DATA_COOLDOWN);
        if (cd > 0) {
            data.set(DATA_COOLDOWN, cd - 1, false);
        }

        // Original ModifierTeleportation: a 6 tick wind-up (TELEPORT_DELAY) with its animation, then the jump
        int delay = data.getInt(DATA_DELAY);
        data.incrementData("fiskheroes:teleport_timer", 5, delay > 0);
        if (delay > 0) {
            data.set(DATA_DELAY, delay - 1, true);
            if (delay == 1 && entity instanceof ServerPlayer player) {
                player.fallDistance = 0.0f;
                player.teleportTo(data.getDouble(DATA_LAST_X), data.getDouble(DATA_LAST_Y), data.getDouble(DATA_LAST_Z));
                MovementHelper.playSoundEvent(player, hero, entry, "TELEPORT");
            }
        }
    }

    @Override
    public void onKeyBind(ServerPlayer player, Hero hero, ModifierEntry entry, IHeroData data, String keyBindId, boolean pressed) {
        if (!pressed || data == null) return;
        if (!MovementHelper.matchesKey(entry, keyBindId, "TELEPORT")) return;
        if (data.getInt(DATA_COOLDOWN) > 0 || data.getInt(DATA_DELAY) > 0) return;
        if (player == null || player.level() == null) return;

        double range = getRange(entry);
        BlockHitResult hit = MovementHelper.raycastBlock(player, range, false);
        Vec3 dest = computeTeleportTarget(player.getEyePosition(1.0f), player.getLookAngle(), range, hit);

        int minY = player.level().getMinBuildHeight() + 1;
        if (dest.y < minY) {
            dest = new Vec3(dest.x, minY, dest.z);
        }

        recordTeleport(data, dest, COOLDOWN_TICKS);
        data.set(DATA_DELAY, TELEPORT_DELAY_TICKS, true);
    }

    public static double getRange(@Nullable ModifierEntry entry) {
        JsonObject cfg = entry != null ? entry.getConfig() : null;
        return Math.max(1.0, MovementHelper.getDouble(cfg, "range", DEFAULT_RANGE));
    }

    public static boolean canReachMoon(@Nullable ModifierEntry entry) {
        JsonObject cfg = entry != null ? entry.getConfig() : null;
        return MovementHelper.getBoolean(cfg, "canReachMoon", false);
    }

    public static void recordTeleport(IHeroData data, Vec3 dest, int cooldownTicks) {
        data.set(DATA_LAST_X, dest.x, false);
        data.set(DATA_LAST_Y, dest.y, false);
        data.set(DATA_LAST_Z, dest.z, false);
        data.set(DATA_COUNT, data.getInt(DATA_COUNT) + 1, false);
        data.set(DATA_COOLDOWN, Math.max(0, cooldownTicks), false);
    }

    /**
     * Computes a safe teleport landing position from an eye position, look direction, range,
     * and optional block raycast hit.
     */
    public static Vec3 computeTeleportTarget(Vec3 eyePos, Vec3 lookDir, double range, @Nullable BlockHitResult hit) {
        Vec3 dir = lookDir.lengthSqr() > 1e-6 ? lookDir.normalize() : new Vec3(0.0, 0.0, 1.0);
        if (hit != null && hit.getType() == HitResult.Type.BLOCK) {
            BlockPos safePos = hit.getBlockPos().relative(hit.getDirection());
            return new Vec3(safePos.getX() + 0.5, safePos.getY(), safePos.getZ() + 0.5);
        }
        return eyePos.add(dir.scale(range));
    }
}
