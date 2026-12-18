package com.fiskmods.heroes.common.projectile;

import com.fiskmods.heroes.common.entity.EntitiesWorldModule;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/**
 * Web-line / grappling hook tether projectile supporting both zip-pulling and
 * pendulum web-swinging constraints between the anchor and its owner.
 */
public class GrapplingHookEntity extends ThrowableProjectile {
    public enum GrappleState {
        FLYING,
        LATCHED_BLOCK,
        LATCHED_ENTITY,
        RETRACTING
    }

    private static final EntityDataAccessor<Integer> DATA_STATE =
            SynchedEntityData.defineId(GrapplingHookEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_COLOR =
            SynchedEntityData.defineId(GrapplingHookEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_SWING_MODE =
            SynchedEntityData.defineId(GrapplingHookEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_LATCHED_ENTITY_ID =
            SynchedEntityData.defineId(GrapplingHookEntity.class, EntityDataSerializers.INT);

    private float maxLength = 48.0f;
    private float pullSpeed = 1.4f;
    private double ropeLength = 12.0;

    public GrapplingHookEntity(EntityType<? extends GrapplingHookEntity> type, Level level) {
        super(type, level);
    }

    public GrapplingHookEntity(Level level, LivingEntity shooter, boolean swingMode) {
        super(EntitiesWorldModule.GRAPPLE_HOOK.get(), shooter, level);
        setSwingMode(swingMode);
        setColor(swingMode ? 0xF3F4F6 : 0x52525B);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_STATE, GrappleState.FLYING.ordinal());
        this.entityData.define(DATA_COLOR, 0x52525B);
        this.entityData.define(DATA_SWING_MODE, false);
        this.entityData.define(DATA_LATCHED_ENTITY_ID, -1);
    }

    public GrappleState getGrappleState() {
        int idx = this.entityData.get(DATA_STATE);
        GrappleState[] values = GrappleState.values();
        return (idx >= 0 && idx < values.length) ? values[idx] : GrappleState.FLYING;
    }

    public void setGrappleState(GrappleState state) {
        this.entityData.set(DATA_STATE, state.ordinal());
    }

    public int getColor() {
        return this.entityData.get(DATA_COLOR);
    }

    public void setColor(int rgb) {
        this.entityData.set(DATA_COLOR, rgb & 0xFFFFFF);
    }

    public boolean isSwingMode() {
        return this.entityData.get(DATA_SWING_MODE);
    }

    public void setSwingMode(boolean swingMode) {
        this.entityData.set(DATA_SWING_MODE, swingMode);
    }

    public float getMaxLength() {
        return maxLength;
    }

    public void setMaxLength(float maxLength) {
        this.maxLength = Math.max(2.0f, maxLength);
    }

    public float getPullSpeed() {
        return pullSpeed;
    }

    public void setPullSpeed(float pullSpeed) {
        this.pullSpeed = Math.max(0.1f, pullSpeed);
    }

    public double getRopeLength() {
        return ropeLength;
    }

    public void setRopeLength(double ropeLength) {
        this.ropeLength = Math.max(1.0, ropeLength);
    }

    @Nullable
    public Entity getLatchedEntity() {
        int id = this.entityData.get(DATA_LATCHED_ENTITY_ID);
        return id >= 0 ? this.level().getEntity(id) : null;
    }

    public static Vec3 computePullVelocity(Vec3 moverPos, Vec3 anchorPos, double pullSpeed) {
        return ProjectilePhysics.computeGrapplePullVelocity(moverPos, anchorPos, pullSpeed);
    }

    public static Vec3 computePendulumConstraint(Vec3 ownerPos, Vec3 ownerVel, Vec3 anchorPos, double ropeLength) {
        return ProjectilePhysics.computePendulumConstraint(ownerPos, ownerVel, anchorPos, ropeLength);
    }

    @Override
    protected float getGravity() {
        return getGrappleState() == GrappleState.FLYING ? 0.02f : 0.0f;
    }

    @Override
    public void tick() {
        Entity owner = this.getOwner();
        if (!this.level().isClientSide && (owner == null || !owner.isAlive())) {
            this.discard();
            return;
        }

        GrappleState state = getGrappleState();
        if (state == GrappleState.FLYING) {
            super.tick();
            if (!this.level().isClientSide && owner != null && this.distanceTo(owner) > maxLength) {
                setGrappleState(GrappleState.RETRACTING);
            }
            return;
        }

        this.baseTick();
        if (owner == null) {
            return;
        }

        if (state == GrappleState.LATCHED_ENTITY) {
            Entity target = getLatchedEntity();
            if (target == null || !target.isAlive()) {
                setGrappleState(GrappleState.RETRACTING);
            } else {
                this.setPos(target.getX(), target.getY() + target.getBbHeight() * 0.5, target.getZ());
                if (!this.level().isClientSide) {
                    Vec3 pull = computePullVelocity(target.position(), owner.position(), pullSpeed * 0.8);
                    target.setDeltaMovement(pull);
                    target.hurtMarked = true;
                }
            }
        } else if (state == GrappleState.LATCHED_BLOCK) {
            this.setDeltaMovement(Vec3.ZERO);
            if (!this.level().isClientSide) {
                if (isSwingMode()) {
                    Vec3 nextVel = computePendulumConstraint(owner.position(), owner.getDeltaMovement(), this.position(), ropeLength);
                    owner.setDeltaMovement(nextVel);
                    owner.fallDistance = 0.0f;
                    owner.hurtMarked = true;
                } else {
                    Vec3 pull = computePullVelocity(owner.position(), this.position(), pullSpeed);
                    owner.setDeltaMovement(pull);
                    owner.fallDistance = 0.0f;
                    owner.hurtMarked = true;
                    if (owner.distanceTo(this) < 2.2) {
                        this.discard();
                    }
                }
            }
        } else if (state == GrappleState.RETRACTING) {
            Vec3 back = computePullVelocity(this.position(), owner.getEyePosition(), pullSpeed * 1.8);
            this.setPos(this.getX() + back.x, this.getY() + back.y, this.getZ() + back.z);
            if (!this.level().isClientSide && (this.distanceTo(owner) < 1.8 || this.tickCount > 120)) {
                this.discard();
            }
        }
    }

    @Override
    protected void onHitBlock(@Nonnull BlockHitResult result) {
        super.onHitBlock(result);
        this.setDeltaMovement(Vec3.ZERO);
        this.setPos(result.getLocation());
        setGrappleState(GrappleState.LATCHED_BLOCK);
        Entity owner = this.getOwner();
        if (owner != null) {
            this.ropeLength = Math.max(2.0, owner.position().distanceTo(this.position()));
        }
    }

    @Override
    protected void onHitEntity(@Nonnull EntityHitResult result) {
        super.onHitEntity(result);
        Entity hit = result.getEntity();
        if (hit == this.getOwner()) {
            return;
        }
        this.entityData.set(DATA_LATCHED_ENTITY_ID, hit.getId());
        setGrappleState(GrappleState.LATCHED_ENTITY);
    }

    public void retract() {
        setGrappleState(GrappleState.RETRACTING);
    }

    @Override
    protected void addAdditionalSaveData(@Nonnull CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("GrappleState", getGrappleState().name());
        tag.putInt("Color", getColor());
        tag.putBoolean("SwingMode", isSwingMode());
        tag.putFloat("MaxLength", maxLength);
        tag.putFloat("PullSpeed", pullSpeed);
        tag.putDouble("RopeLength", ropeLength);
    }

    @Override
    protected void readAdditionalSaveData(@Nonnull CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("GrappleState")) {
            try {
                setGrappleState(GrappleState.valueOf(tag.getString("GrappleState")));
            } catch (IllegalArgumentException ignored) {
                setGrappleState(GrappleState.FLYING);
            }
        }
        if (tag.contains("Color")) setColor(tag.getInt("Color"));
        setSwingMode(tag.getBoolean("SwingMode"));
        if (tag.contains("MaxLength")) setMaxLength(tag.getFloat("MaxLength"));
        if (tag.contains("PullSpeed")) setPullSpeed(tag.getFloat("PullSpeed"));
        if (tag.contains("RopeLength")) setRopeLength(tag.getDouble("RopeLength"));
    }

    @Nonnull
    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
