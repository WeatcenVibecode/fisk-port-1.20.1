package com.fiskmods.heroes.common.entity;

import com.fiskmods.heroes.common.network.ModNetwork;
import com.fiskmods.heroes.common.network.ShotRayPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

import java.util.EnumSet;

/** Original {@code EntityCreetle.attackEntityWithGun}: the one that found a Desert Eagle uses it. */
class CreetleGunGoal extends Goal {
    private static final double RANGE = 75.0;
    private final CreetleEntity creetle;
    private int cooldown;

    CreetleGunGoal(CreetleEntity creetle) {
        this.creetle = creetle;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return creetle.hasGun() && creetle.getTarget() != null && creetle.getTarget().isAlive();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        LivingEntity target = creetle.getTarget();
        if (target == null) {
            return;
        }
        creetle.getLookControl().setLookAt(target, 30.0f, 30.0f);
        boolean seen = creetle.getSensing().hasLineOfSight(target);
        if (seen && creetle.distanceToSqr(target) < 256.0) {
            creetle.getNavigation().stop();
        } else {
            creetle.getNavigation().moveTo(target, 1.0);
        }
        if (cooldown > 0) {
            cooldown--;
        } else if (seen && creetle.distanceToSqr(target) < RANGE * RANGE) {
            shoot(target);
            cooldown = 16 + creetle.getRandom().nextInt(10);
        }
    }

    private void shoot(LivingEntity target) {
        Vec3 eye = creetle.getEyePosition();
        Vec3 aim = target.position().add(0, target.getBbHeight() * 0.6, 0).subtract(eye).normalize()
                .add(creetle.getRandom().nextGaussian() * 0.04, creetle.getRandom().nextGaussian() * 0.04,
                        creetle.getRandom().nextGaussian() * 0.04).normalize();
        Vec3 end = eye.add(aim.scale(RANGE));
        HitResult wall = creetle.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, creetle));
        if (wall.getType() != HitResult.Type.MISS) {
            end = wall.getLocation();
        }
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(creetle.level(), creetle, eye, end,
                new AABB(eye, end).inflate(1.0), entity -> entity instanceof LivingEntity && entity != creetle);
        if (hit != null) {
            end = hit.getLocation();
            hit.getEntity().hurt(creetle.damageSources().mobProjectile(creetle, creetle), 8.0f);
        }
        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> creetle),
                new ShotRayPacket(creetle.getId(), eye, end, (float) (eye.distanceTo(end) / 25.0), -1.0f, 2));
        creetle.playSound(SoundEvent.createVariableRangeEvent(new ResourceLocation("fiskheroes", "item.gun.deagle_shoot")),
                4.0f, 1.0f / (creetle.getRandom().nextFloat() * 0.3f + 0.7f));
    }
}
