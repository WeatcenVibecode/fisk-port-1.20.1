package com.fiskmods.heroes.common.projectile;

import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.item.weapons.GrapplingGunItem;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

/**
 * Original {@code EntityGrapplingHook} and {@code EntityGrapplingPair}: a hook on a rope that bites into a block or a
 * body. It draws the shooter to the block, or the body to the shooter; fired again while holding a body, the second hook
 * ties that body to whatever it lands on.
 */
public class GrapplingHookEntity extends Projectile {
    private static final EntityDataAccessor<Boolean> STUCK =
            SynchedEntityData.defineId(GrapplingHookEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> HOOKED =
            SynchedEntityData.defineId(GrapplingHookEntity.class, EntityDataSerializers.INT);
    /** The body at the near end of the rope, if it is not the shooter. */
    private static final EntityDataAccessor<Integer> ANCHOR =
            SynchedEntityData.defineId(GrapplingHookEntity.class, EntityDataSerializers.INT);

    /** Forge's spawn packet does not carry the owner: the client learns it from here. */
    private static final EntityDataAccessor<Integer> SHOOTER =
            SynchedEntityData.defineId(GrapplingHookEntity.class, EntityDataSerializers.INT);

    public float grapple;
    public float prevGrapple;

    public GrapplingHookEntity(EntityType<? extends GrapplingHookEntity> type, Level level) {
        super(type, level);
        noCulling = true;
    }

    /** The use button of the gun. */
    public static void fire(Player player) {
        Level level = player.level();
        Entity held = null;
        for (GrapplingHookEntity other : level.getEntitiesOfClass(GrapplingHookEntity.class,
                player.getBoundingBox().inflate(256.0), hook -> hook.getOwner() == player)) {
            if (other.anchor() == player && other.hooked() != null) {
                held = other.hooked();
            }
            other.discard();
        }
        GrapplingHookEntity hook = new GrapplingHookEntity(GadgetEntities.GRAPPLING_HOOK.get(), level);
        hook.setOwner(player);
        hook.entityData.set(SHOOTER, player.getId());
        hook.setPos(player.getX(), player.getEyeY() - 0.1, player.getZ());
        hook.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0f, 4.0f, 1.0f);
        if (held != null) {
            hook.entityData.set(ANCHOR, held.getId());
        }
        level.addFreshEntity(hook);
    }

    @Override
    @javax.annotation.Nullable
    public Entity getOwner() {
        return level().isClientSide ? level().getEntity(entityData.get(SHOOTER)) : super.getOwner();
    }

    public Entity anchor() {
        int id = entityData.get(ANCHOR);
        return id < 0 ? getOwner() : level().getEntity(id);
    }

    public Entity hooked() {
        int id = entityData.get(HOOKED);
        return id < 0 ? null : level().getEntity(id);
    }

    public boolean isStuck() {
        return entityData.get(STUCK);
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(SHOOTER, -1);
        entityData.define(STUCK, false);
        entityData.define(HOOKED, -1);
        entityData.define(ANCHOR, -1);
    }

    @Override
    public void tick() {
        super.tick();
        Entity owner = getOwner();
        if (!level().isClientSide && !keeps(owner)) {
            discard();
            return;
        }
        prevGrapple = grapple;
        Entity hooked = hooked();
        if ((isStuck() || hooked != null) && grapple < 1.0f) {
            grapple = Math.min(grapple + 0.2f, 1.0f);
        }
        if (hooked != null) {
            if (!level().isClientSide && !hooked.isAlive()) {
                entityData.set(HOOKED, -1);
            }
            setPos(hooked.getX(), hooked.getY() + hooked.getBbHeight() / 2.0, hooked.getZ());
        } else if (!isStuck()) {
            fly();
        } else if (!level().isClientSide && level().getBlockState(blockPosition()).isAir()
                && level().noCollision(getBoundingBox().inflate(0.1))) {
            entityData.set(STUCK, false); // what it bit into is gone
        }
        if (isStuck() || hooked != null) {
            pull(hooked);
        }
    }

    /** Original {@code updateAll}: the rope goes with the gun, a swing of the arm cuts it. */
    private boolean keeps(Entity owner) {
        if (!(owner instanceof Player player) || !player.isAlive() || tickCount > 6000 || player.level() != level()) {
            return false;
        }
        if (!(player.getMainHandItem().getItem() instanceof GrapplingGunItem) || player.swinging && player.swingTime == 1) {
            return false;
        }
        boolean gliding = HeroDataProvider.get(player).map(d -> d.getBoolean("fiskheroes:gliding")).orElse(false);
        return !gliding && GrapplingGunItem.mayUse(player);
    }

    private void fly() {
        Vec3 motion = getDeltaMovement();
        if (!level().isClientSide) {
            HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
            if (hit.getType() != HitResult.Type.MISS) {
                onHit(hit);
                if (isStuck() || hooked() != null) {
                    return;
                }
            }
        }
        setPos(getX() + motion.x, getY() + motion.y, getZ() + motion.z);
        updateRotation();
        setDeltaMovement(motion.scale(0.99).add(0.0, -0.02, 0.0));
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return entity != getOwner() && entity != anchor() && entity instanceof LivingEntity && super.canHitEntity(entity);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        entityData.set(HOOKED, hit.getEntity().getId());
        setDeltaMovement(Vec3.ZERO);
        playSound(SoundEvents.ARROW_HIT, 1.0f, 1.2f);
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        Vec3 at = hit.getLocation();
        setPos(at.x, at.y, at.z);
        setDeltaMovement(Vec3.ZERO);
        entityData.set(STUCK, true);
        playSound(SoundEvents.ARROW_HIT, 1.0f, 1.2f);
    }

    /** A player's motion is their client's to change, everything else the server's. */
    private void pull(Entity hooked) {
        Entity anchor = anchor();
        if (anchor == null) {
            return;
        }
        Entity moved = hooked != null ? hooked : anchor;
        boolean mine = moved instanceof Player player ? level().isClientSide && player.isLocalPlayer() : !level().isClientSide;
        if (!mine) {
            return;
        }
        Vec3 way = position().subtract(anchor.position()).normalize();
        if (hooked != null && entityData.get(ANCHOR) >= 0) {
            way = anchor.position().subtract(hooked.position()).normalize();
        }
        double strength = 0.35 * (hooked != null && entityData.get(ANCHOR) < 0 ? -0.7 : hooked != null ? 0.7 : 1.0);
        way = way.scale(Math.min(distanceTo(anchor) / 4.0f, 1.0f) * strength);
        Vec3 motion = moved.getDeltaMovement().scale(0.9).add(way);
        moved.setDeltaMovement(motion);
        moved.hasImpulse = true;
        if (motion.y >= 0.0 || way.y >= 0.0) {
            moved.fallDistance = 0.0f;
        }
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 128.0 * 128.0;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
