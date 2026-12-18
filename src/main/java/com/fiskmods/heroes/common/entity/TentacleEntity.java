package com.fiskmods.heroes.common.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.List;

/**
 * Articulated Doc Ock mechanical arm / symbiote tentacle entity attached to a
 * hero's shoulder/back socket, supporting anchor, grab, and strike states.
 */
public class TentacleEntity extends Entity {
    public static final int DEFAULT_SEGMENT_COUNT = 8;
    public static final double DEFAULT_MAX_REACH = 8.0;

    public enum TentacleMode {
        IDLE,
        EXTENDING,
        ANCHORED,
        GRABBING,
        STRIKING,
        RETRACTING
    }

    private static final EntityDataAccessor<Integer> DATA_OWNER_ID =
            SynchedEntityData.defineId(TentacleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_TENTACLE_INDEX =
            SynchedEntityData.defineId(TentacleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_MODE =
            SynchedEntityData.defineId(TentacleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_SYMBIOTE =
            SynchedEntityData.defineId(TentacleEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DATA_TIP_X =
            SynchedEntityData.defineId(TentacleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_TIP_Y =
            SynchedEntityData.defineId(TentacleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_TIP_Z =
            SynchedEntityData.defineId(TentacleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_GRABBED_ID =
            SynchedEntityData.defineId(TentacleEntity.class, EntityDataSerializers.INT);

    private double maxReach = DEFAULT_MAX_REACH;
    private float baseDamage = 8.0f;
    private float strikeDamage = 17.0f;
    private int strikeCooldown = 0;

    public TentacleEntity(EntityType<? extends TentacleEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public TentacleEntity(Level level, LivingEntity owner, int tentacleIndex, boolean symbiote) {
        this(EntitiesWorldModule.TENTACLE.get(), level);
        setOwner(owner);
        setTentacleIndex(tentacleIndex);
        setSymbiote(symbiote);
        Vec3 base = computeBasePosition(owner, tentacleIndex);
        this.setPos(base.x, base.y, base.z);
        setTipPosition(base.add(0, 1.0, 0));
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_OWNER_ID, -1);
        this.entityData.define(DATA_TENTACLE_INDEX, 0);
        this.entityData.define(DATA_MODE, TentacleMode.IDLE.ordinal());
        this.entityData.define(DATA_SYMBIOTE, false);
        this.entityData.define(DATA_TIP_X, 0.0f);
        this.entityData.define(DATA_TIP_Y, 0.0f);
        this.entityData.define(DATA_TIP_Z, 0.0f);
        this.entityData.define(DATA_GRABBED_ID, -1);
    }

    public void setOwner(@Nullable Entity owner) {
        this.entityData.set(DATA_OWNER_ID, owner != null ? owner.getId() : -1);
    }

    @Nullable
    public Entity getOwner() {
        int id = this.entityData.get(DATA_OWNER_ID);
        return id >= 0 ? this.level().getEntity(id) : null;
    }

    public int getTentacleIndex() {
        return this.entityData.get(DATA_TENTACLE_INDEX);
    }

    public void setTentacleIndex(int index) {
        this.entityData.set(DATA_TENTACLE_INDEX, Math.floorMod(index, 4));
    }

    public TentacleMode getMode() {
        int idx = this.entityData.get(DATA_MODE);
        TentacleMode[] modes = TentacleMode.values();
        return (idx >= 0 && idx < modes.length) ? modes[idx] : TentacleMode.IDLE;
    }

    public void setMode(TentacleMode mode) {
        this.entityData.set(DATA_MODE, mode.ordinal());
    }

    public boolean isSymbiote() {
        return this.entityData.get(DATA_SYMBIOTE);
    }

    public void setSymbiote(boolean symbiote) {
        this.entityData.set(DATA_SYMBIOTE, symbiote);
    }

    public Vec3 getTipPosition() {
        return new Vec3(
                this.entityData.get(DATA_TIP_X),
                this.entityData.get(DATA_TIP_Y),
                this.entityData.get(DATA_TIP_Z)
        );
    }

    public void setTipPosition(Vec3 tip) {
        Vec3 clamped = clampToReach(this.position(), tip, maxReach);
        this.entityData.set(DATA_TIP_X, (float) clamped.x);
        this.entityData.set(DATA_TIP_Y, (float) clamped.y);
        this.entityData.set(DATA_TIP_Z, (float) clamped.z);
    }

    @Nullable
    public Entity getGrabbedEntity() {
        int id = this.entityData.get(DATA_GRABBED_ID);
        return id >= 0 ? this.level().getEntity(id) : null;
    }

    public void setGrabbedEntity(@Nullable Entity target) {
        this.entityData.set(DATA_GRABBED_ID, target != null ? target.getId() : -1);
    }

    public double getMaxReach() {
        return maxReach;
    }

    public void setMaxReach(double maxReach) {
        this.maxReach = Math.max(1.0, maxReach);
    }

    public float getBaseDamage() {
        return baseDamage;
    }

    public void setBaseDamage(float baseDamage) {
        this.baseDamage = Math.max(0.0f, baseDamage);
    }

    public float getStrikeDamage() {
        return strikeDamage;
    }

    public void setStrikeDamage(float strikeDamage) {
        this.strikeDamage = Math.max(0.0f, strikeDamage);
    }

    public static Vec3 computeShoulderOffset(int tentacleIndex, float yawDegrees) {
        return EntityKinematics.computeShoulderOffset(tentacleIndex, yawDegrees);
    }

    public static Vec3 computeBasePosition(Entity owner, int tentacleIndex) {
        return owner.position().add(computeShoulderOffset(tentacleIndex, owner.getYRot()));
    }

    public static Vec3 clampToReach(Vec3 base, Vec3 desiredTip, double maxReach) {
        return EntityKinematics.clampToReach(base, desiredTip, maxReach);
    }

    public static List<Vec3> computeArticulatedSegments(Vec3 base, Vec3 tip, Vec3 midControl, int segmentCount) {
        return EntityKinematics.computeArticulatedSegments(base, tip, midControl, segmentCount);
    }

    public List<Vec3> computeCurrentSegments() {
        Vec3 base = this.position();
        Vec3 tip = getTipPosition();
        if (tip.equals(Vec3.ZERO)) {
            tip = base.add(0.0, 1.2, 0.0);
        }
        int idx = getTentacleIndex();
        double archHeight = (idx < 2) ? 1.15 : 0.45;
        Vec3 mid = base.add(tip).scale(0.5).add(0.0, archHeight, 0.0);
        return computeArticulatedSegments(base, tip, mid, DEFAULT_SEGMENT_COUNT);
    }

    @Override
    public void tick() {
        super.tick();
        if (strikeCooldown > 0) {
            strikeCooldown--;
        }

        Entity owner = getOwner();
        if (!this.level().isClientSide && (owner == null || !owner.isAlive())) {
            this.discard();
            return;
        }
        if (owner == null) {
            return;
        }

        Vec3 base = computeBasePosition(owner, getTentacleIndex());
        this.setPos(base.x, base.y, base.z);

        TentacleMode mode = getMode();
        if (mode == TentacleMode.IDLE) {
            Vec3 idleOffset = computeShoulderOffset(getTentacleIndex(), owner.getYRot()).scale(1.8)
                    .add(0.0, (getTentacleIndex() < 2 ? 0.9 : 0.25) + Math.sin((this.tickCount + getTentacleIndex() * 15) * 0.1) * 0.15, 0.0);
            setTipPosition(base.add(idleOffset));
        } else if (mode == TentacleMode.GRABBING) {
            Entity grabbed = getGrabbedEntity();
            if (grabbed == null || !grabbed.isAlive() || grabbed.distanceTo(owner) > maxReach + 2.0) {
                setGrabbedEntity(null);
                setMode(TentacleMode.RETRACTING);
            } else {
                Vec3 targetCenter = grabbed.position().add(0.0, grabbed.getBbHeight() * 0.5, 0.0);
                setTipPosition(targetCenter);
                if (!this.level().isClientSide) {
                    Vec3 holdPos = base.add(owner.getLookAngle().normalize().scale(Math.min(3.5, maxReach * 0.5)));
                    Vec3 pull = holdPos.subtract(grabbed.position()).scale(0.35);
                    grabbed.setDeltaMovement(pull);
                    grabbed.fallDistance = 0.0f;
                    grabbed.hurtMarked = true;
                }
            }
        } else if (mode == TentacleMode.STRIKING && !this.level().isClientSide && strikeCooldown == 0) {
            Vec3 tip = getTipPosition();
            AABB strikeBox = AABB.ofSize(tip, 1.5, 1.5, 1.5);
            for (LivingEntity target : this.level().getEntitiesOfClass(LivingEntity.class, strikeBox)) {
                if (target != owner) {
                    target.hurt(this.damageSources().mobAttack(owner instanceof LivingEntity l ? l : null), strikeDamage);
                    strikeCooldown = 12;
                    break;
                }
            }
        } else if (mode == TentacleMode.RETRACTING) {
            Vec3 rest = base.add(computeShoulderOffset(getTentacleIndex(), owner.getYRot()));
            Vec3 next = getTipPosition().lerp(rest, 0.35);
            setTipPosition(next);
            if (next.distanceToSqr(rest) < 0.09) {
                setMode(TentacleMode.IDLE);
            }
        }
    }

    @Override
    protected void readAdditionalSaveData(@Nonnull CompoundTag tag) {
        setTentacleIndex(tag.getInt("TentacleIndex"));
        setSymbiote(tag.getBoolean("Symbiote"));
        if (tag.contains("Mode")) {
            try {
                setMode(TentacleMode.valueOf(tag.getString("Mode")));
            } catch (IllegalArgumentException ignored) {
                setMode(TentacleMode.IDLE);
            }
        }
        if (tag.contains("MaxReach")) setMaxReach(tag.getDouble("MaxReach"));
        if (tag.contains("BaseDamage")) setBaseDamage(tag.getFloat("BaseDamage"));
        if (tag.contains("StrikeDamage")) setStrikeDamage(tag.getFloat("StrikeDamage"));
        if (tag.contains("TipX")) {
            setTipPosition(new Vec3(tag.getDouble("TipX"), tag.getDouble("TipY"), tag.getDouble("TipZ")));
        }
    }

    @Override
    protected void addAdditionalSaveData(@Nonnull CompoundTag tag) {
        tag.putInt("TentacleIndex", getTentacleIndex());
        tag.putBoolean("Symbiote", isSymbiote());
        tag.putString("Mode", getMode().name());
        tag.putDouble("MaxReach", maxReach);
        tag.putFloat("BaseDamage", baseDamage);
        tag.putFloat("StrikeDamage", strikeDamage);
        Vec3 tip = getTipPosition();
        tag.putDouble("TipX", tip.x);
        tag.putDouble("TipY", tip.y);
        tag.putDouble("TipZ", tip.z);
    }

    @Nonnull
    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
