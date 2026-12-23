package com.fiskmods.heroes.common.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Optional;
import java.util.UUID;

/**
 * Umbrakinesis shadow sphere entity that blinds and darkens hostile entities inside
 * its expanding/dissolving spherical radius while empowering its caster.
 */
public class ShadowDomeEntity extends Entity {
    public static final float DEFAULT_RADIUS = 24.0f;
    public static final int DEFAULT_DURATION_TICKS = 1200;
    public static final int DEFAULT_TRANSITION_TICKS = 20;

    private static final EntityDataAccessor<Optional<UUID>> DATA_OWNER_UUID =
            SynchedEntityData.defineId(ShadowDomeEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Float> DATA_RADIUS =
            SynchedEntityData.defineId(ShadowDomeEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_DURATION =
            SynchedEntityData.defineId(ShadowDomeEntity.class, EntityDataSerializers.INT);

    /** The age at which it began to fade, -1 while it holds. */
    private static final EntityDataAccessor<Integer> DATA_DISSOLVE =
            SynchedEntityData.defineId(ShadowDomeEntity.class, EntityDataSerializers.INT);

    public ShadowDomeEntity(EntityType<? extends ShadowDomeEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public ShadowDomeEntity(Level level, @Nullable LivingEntity owner, Vec3 center, float radius, int durationTicks) {
        this(EntitiesWorldModule.SHADOW_DOME.get(), level);
        this.setPos(center.x, center.y, center.z);
        if (owner != null) {
            setOwnerUuid(owner.getUUID());
        }
        setMaxRadius(radius);
        setDurationTicks(durationTicks);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_OWNER_UUID, Optional.empty());
        this.entityData.define(DATA_RADIUS, DEFAULT_RADIUS);
        this.entityData.define(DATA_DURATION, DEFAULT_DURATION_TICKS);
        this.entityData.define(DATA_DISSOLVE, -1);
    }

    @Nullable
    public UUID getOwnerUuid() {
        return this.entityData.get(DATA_OWNER_UUID).orElse(null);
    }

    public void setOwnerUuid(@Nullable UUID uuid) {
        this.entityData.set(DATA_OWNER_UUID, Optional.ofNullable(uuid));
    }

    public float getMaxRadius() {
        return this.entityData.get(DATA_RADIUS);
    }

    public void setMaxRadius(float radius) {
        this.entityData.set(DATA_RADIUS, Math.max(1.0f, radius));
    }

    public int getDurationTicks() {
        return this.entityData.get(DATA_DURATION);
    }

    public void setDurationTicks(int durationTicks) {
        this.entityData.set(DATA_DURATION, Math.max(20, durationTicks));
    }

    public void dissolve() {
        if (this.entityData.get(DATA_DISSOLVE) < 0) {
            this.entityData.set(DATA_DISSOLVE, this.tickCount);
        }
    }

    /** Original {@code getCastTimer}: forms and fades at half a block of radius a tick. */
    public float castTimer(float partialTick) {
        float step = 0.5f / getMaxRadius();
        float age = this.tickCount + partialTick - 1.0f;
        int faded = this.entityData.get(DATA_DISSOLVE);
        float cast = Math.min(Math.max(age, 0.0f) * step, 1.0f);
        if (faded >= 0) {
            cast = Math.min(cast, Math.min(faded * step, 1.0f) - (age - faded) * step);
        }
        return Math.max(cast, 0.0f);
    }

    public float getCurrentRadius() {
        return computeEffectiveRadius(getMaxRadius(), this.tickCount, getDurationTicks(), DEFAULT_TRANSITION_TICKS);
    }

    public static float computeEffectiveRadius(float maxRadius, int ageTicks, int durationTicks, int transitionTicks) {
        return EntityKinematics.computeEffectiveRadius(maxRadius, ageTicks, durationTicks, transitionTicks);
    }

    public static boolean isPointInsideDome(Vec3 center, float radius, Vec3 point) {
        return EntityKinematics.isPointInsideSphere(center, radius, point);
    }

    public static boolean isBoxIntersectingDome(Vec3 center, float radius, AABB box) {
        return EntityKinematics.isBoxIntersectingSphere(center, radius, box);
    }

    public boolean isInsideDome(Vec3 point) {
        return isPointInsideDome(this.position(), getCurrentRadius(), point);
    }

    public boolean isOwner(@Nullable Entity entity) {
        UUID ownerUuid = getOwnerUuid();
        return entity != null && ownerUuid != null && ownerUuid.equals(entity.getUUID());
    }

    @Override
    public void tick() {
        super.tick();
        int duration = getDurationTicks();
        if (!this.level().isClientSide) {
            if (this.tickCount >= duration) {
                dissolve();
            }
            int faded = this.entityData.get(DATA_DISSOLVE);
            if (faded >= 0 && this.tickCount > faded && castTimer(1.0f) <= 0.0f) {
                this.discard();
                return;
            }
        }

        if (!this.level().isClientSide && this.tickCount % 10 == 0) {
            float effectiveRadius = getCurrentRadius();
            if (effectiveRadius > 0.5f) {
                AABB bounds = AABB.ofSize(this.position(), effectiveRadius * 2.0, effectiveRadius * 2.0, effectiveRadius * 2.0);
                for (LivingEntity target : this.level().getEntitiesOfClass(LivingEntity.class, bounds)) {
                    if (!isBoxIntersectingDome(this.position(), effectiveRadius, target.getBoundingBox())) {
                        continue;
                    }
                    if (isOwner(target)) {
                        target.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 60, 0, true, false));
                    } else {
                        target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 50, 0, true, false));
                        target.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 50, 0, true, false));
                    }
                }
            }
        }
    }

    @Override
    protected void readAdditionalSaveData(@Nonnull CompoundTag tag) {
        if (tag.hasUUID("OwnerUUID")) {
            setOwnerUuid(tag.getUUID("OwnerUUID"));
        }
        if (tag.contains("MaxRadius")) {
            setMaxRadius(tag.getFloat("MaxRadius"));
        }
        if (tag.contains("DurationTicks")) {
            setDurationTicks(tag.getInt("DurationTicks"));
        }
        this.tickCount = tag.getInt("AgeTicks");
    }

    @Override
    protected void addAdditionalSaveData(@Nonnull CompoundTag tag) {
        UUID ownerUuid = getOwnerUuid();
        if (ownerUuid != null) {
            tag.putUUID("OwnerUUID", ownerUuid);
        }
        tag.putFloat("MaxRadius", getMaxRadius());
        tag.putInt("DurationTicks", getDurationTicks());
        tag.putInt("AgeTicks", this.tickCount);
    }

    @Nonnull
    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
