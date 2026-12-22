package com.fiskmods.heroes.common.projectile;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.function.Consumer;

/**
 * Port of the original {@code ProjectileRay} and {@code Projectile.simulate}: a shot is not an entity but a short glowing
 * segment that runs along a ray, traced against blocks when fired and against entities every tick. Server and clients
 * simulate it alike.
 */
public final class ShotRay {
    public final Vec3 origin;
    public final Vec3 target;
    /** Ticks needed to reach the target. */
    public final double duration;
    public final double radius;
    /** How many ticks of travel the visible segment is long. */
    public final int trail;
    public double progress;
    public double prevProgress;
    /** Where the shot stopped; negative while it is still flying. */
    public double maxProgress = -1.0;

    public ShotRay(Vec3 origin, Vec3 target, double duration, double radius, int trail) {
        this.origin = origin;
        this.target = target;
        this.duration = Math.max(1.0e-3, duration);
        this.radius = radius;
        this.trail = trail;
    }

    /** Original {@code ProjectileRay.castFrom}: from the eyes along {@code direction}, cut short by blocks. */
    public static ShotRay cast(Entity shooter, Vec3 direction, double range, double speed, double radius, float spread,
            int trail) {
        Vec3 origin = shooter.getEyePosition();
        Vec3 look = direction.normalize();
        if (spread != 0.0f) {
            double flat = Math.sqrt(look.x * look.x + look.z * look.z);
            float pitch = (float) -Math.toDegrees(Math.atan2(look.y, flat));
            float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
            look = Vec3.directionFromRotation(pitch + spread * (float) (Math.random() * 2.0 - 1.0),
                    yaw + spread * (float) (Math.random() * 2.0 - 1.0));
        }
        Vec3 target = origin.add(look.scale(range));
        HitResult hit = shooter.level().clip(new ClipContext(origin, target, ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE, shooter));
        if (hit.getType() == HitResult.Type.BLOCK) {
            target = hit.getLocation();
        }
        return new ShotRay(origin, target, origin.distanceTo(target) / Math.max(1.0e-3, speed), radius, trail);
    }

    /** The point {@code offset} ticks ahead of the shot, on the line from {@code from} to the target. */
    public Vec3 position(Vec3 from, double offset, float partialTick) {
        double at = partialTick == 1.0f ? progress : Mth.lerp((double) partialTick, prevProgress, progress);
        double t = Mth.clamp(at + offset, 0.0, maxProgress >= 0.0 ? maxProgress : duration);
        return from.lerp(target, t / duration);
    }

    /**
     * Advances the shot by one tick, reporting the first entity in its way.
     *
     * @return false once nothing of the shot is left
     */
    public boolean tick(Level level, @Nullable Entity shooter, Consumer<Entity> onHit) {
        prevProgress = progress++;
        if (maxProgress >= 0.0) {
            return progress <= maxProgress + trail + 1.0;
        }

        Vec3 from = position(origin, -1.0, 1.0f);
        Vec3 to = position(origin, 0.0, 1.0f);
        Entity hit = null;
        double nearest = Double.MAX_VALUE;
        for (Entity entity : level.getEntities(shooter, new AABB(from, to).inflate(radius + 1.0),
                e -> e.isPickable() && e.isAlive())) {
            AABB box = entity.getBoundingBox().inflate(entity.getPickRadius() + radius);
            double distance = box.contains(from) ? 0.0
                    : box.clip(from, to).map(from::distanceTo).orElse(Double.MAX_VALUE);
            if (distance < nearest) {
                nearest = distance;
                hit = entity;
            }
        }

        if (hit != null) {
            onHit.accept(hit);
            double speed = origin.distanceTo(target) / duration;
            progress -= 1.0 - (nearest + 0.4) / speed;
            maxProgress = progress;
            return trail > 0;
        }
        if (progress > duration) {
            maxProgress = duration;
            return trail > 0;
        }
        return true;
    }
}
