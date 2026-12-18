package com.fiskmods.heroes.common.projectile;

import com.fiskmods.heroes.common.entity.EntitiesWorldModule;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Thrown Vibranium / Captain America shield projectile with block/entity ricochet
 * and boomerang return homing back to the thrower.
 */
public class ThrownShieldEntity extends ThrowableProjectile {
    public static final double DEFAULT_CATCH_RADIUS = 1.6;
    public static final double DEFAULT_RICOCHET_SEARCH_RADIUS = 9.0;

    private static final EntityDataAccessor<Boolean> DATA_RETURNING =
            SynchedEntityData.defineId(ThrownShieldEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_BOUNCES_REMAINING =
            SynchedEntityData.defineId(ThrownShieldEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> DATA_VARIANT =
            SynchedEntityData.defineId(ThrownShieldEntity.class, EntityDataSerializers.STRING);

    private float damage = 10.0f;
    private float maxRange = 36.0f;
    private float returnSpeed = 1.35f;
    private ItemStack shieldStack = ItemStack.EMPTY;
    private Vec3 launchOrigin = Vec3.ZERO;
    private final Set<Integer> recentlyHitIds = new HashSet<>();

    public ThrownShieldEntity(EntityType<? extends ThrownShieldEntity> type, Level level) {
        super(type, level);
    }

    public ThrownShieldEntity(Level level, LivingEntity thrower) {
        super(EntitiesWorldModule.THROWN_SHIELD.get(), thrower, level);
        this.launchOrigin = thrower.getEyePosition();
    }

    public ThrownShieldEntity(Level level, LivingEntity thrower, ItemStack stack) {
        this(level, thrower);
        if (stack != null && !stack.isEmpty()) {
            this.shieldStack = stack.copy();
            this.shieldStack.setCount(1);
        }
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_RETURNING, false);
        this.entityData.define(DATA_BOUNCES_REMAINING, 4);
        this.entityData.define(DATA_VARIANT, "normal");
    }

    public boolean isReturning() {
        return this.entityData.get(DATA_RETURNING);
    }

    public void setReturning(boolean returning) {
        this.entityData.set(DATA_RETURNING, returning);
        if (returning) {
            this.noPhysics = true;
        }
    }

    public int getBouncesRemaining() {
        return this.entityData.get(DATA_BOUNCES_REMAINING);
    }

    public void setBouncesRemaining(int bounces) {
        this.entityData.set(DATA_BOUNCES_REMAINING, Math.max(0, bounces));
    }

    public String getVariant() {
        return this.entityData.get(DATA_VARIANT);
    }

    public void setVariant(String variant) {
        this.entityData.set(DATA_VARIANT, (variant == null || variant.isBlank()) ? "normal" : variant);
    }

    public float getDamage() {
        return damage;
    }

    public void setDamage(float damage) {
        this.damage = Math.max(0.0f, damage);
    }

    public float getMaxRange() {
        return maxRange;
    }

    public void setMaxRange(float maxRange) {
        this.maxRange = Math.max(4.0f, maxRange);
    }

    public float getReturnSpeed() {
        return returnSpeed;
    }

    public void setReturnSpeed(float returnSpeed) {
        this.returnSpeed = Math.max(0.2f, returnSpeed);
    }

    public ItemStack getShieldStack() {
        return shieldStack;
    }

    public static Vec3 computeReflectionVelocity(Vec3 velocity, Vec3 normal, double restitution) {
        return ProjectilePhysics.computeReflectionVelocity(velocity, normal, restitution);
    }

    public static Vec3 computeReturnVelocity(Vec3 shieldPos, Vec3 ownerTargetPos, double speed) {
        return ProjectilePhysics.computeReturnVelocity(shieldPos, ownerTargetPos, speed);
    }

    public static boolean shouldCatch(Vec3 shieldPos, Vec3 ownerTargetPos, double catchRadius) {
        return ProjectilePhysics.shouldCatch(shieldPos, ownerTargetPos, catchRadius);
    }

    @Override
    protected float getGravity() {
        return isReturning() ? 0.0f : 0.005f;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.launchOrigin.equals(Vec3.ZERO) && this.tickCount == 1) {
            this.launchOrigin = this.position();
        }

        Entity owner = this.getOwner();
        if (!this.level().isClientSide) {
            if (owner == null || !owner.isAlive()) {
                dropShieldItemIfPresent();
                this.discard();
                return;
            }

            if (!isReturning() && (this.position().distanceToSqr(this.launchOrigin) >= (double) maxRange * maxRange || this.tickCount > 60)) {
                setReturning(true);
            }

            if (isReturning()) {
                Vec3 ownerTarget = owner.position().add(0.0, owner.getBbHeight() * 0.65, 0.0);
                Vec3 vel = computeReturnVelocity(this.position(), ownerTarget, returnSpeed);
                this.setDeltaMovement(vel);
                if (shouldCatch(this.position(), ownerTarget, DEFAULT_CATCH_RADIUS) || this.tickCount > 240) {
                    onCaughtByOwner(owner);
                    this.discard();
                }
            }
        }
    }

    @Override
    protected void onHitEntity(@Nonnull EntityHitResult result) {
        Entity hit = result.getEntity();
        Entity owner = this.getOwner();
        if (hit == owner) {
            if (isReturning() && !this.level().isClientSide) {
                onCaughtByOwner(owner);
                this.discard();
            }
            return;
        }

        if (this.level().isClientSide) {
            return;
        }

        if (hit instanceof LivingEntity living && recentlyHitIds.add(living.getId())) {
            living.hurt(this.damageSources().thrown(this, owner), damage);
            this.level().playSound(null, getX(), getY(), getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.0f, 1.25f);
        }

        int bounces = getBouncesRemaining();
        if (!isReturning() && bounces > 0) {
            setBouncesRemaining(bounces - 1);
            LivingEntity nextTarget = findNextRicochetTarget(hit, owner);
            if (nextTarget != null) {
                Vec3 aim = nextTarget.getEyePosition().subtract(this.position()).normalize()
                        .scale(Math.max(0.9, this.getDeltaMovement().length()));
                this.setDeltaMovement(aim);
                return;
            }
        }
        setReturning(true);
    }

    @Override
    protected void onHitBlock(@Nonnull BlockHitResult result) {
        if (isReturning()) {
            return;
        }
        super.onHitBlock(result);
        if (this.level().isClientSide) {
            return;
        }

        this.level().playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_PLACE, SoundSource.NEUTRAL, 0.55f, 1.6f);
        int bounces = getBouncesRemaining();
        if (bounces > 0) {
            setBouncesRemaining(bounces - 1);
            Vec3 normal = Vec3.atLowerCornerOf(result.getDirection().getNormal());
            Vec3 reflected = computeReflectionVelocity(this.getDeltaMovement(), normal, 0.92);
            this.setDeltaMovement(reflected);
        } else {
            setReturning(true);
        }
    }

    @Nullable
    private LivingEntity findNextRicochetTarget(Entity currentHit, @Nullable Entity owner) {
        AABB area = AABB.ofSize(this.position(),
                DEFAULT_RICOCHET_SEARCH_RADIUS * 2.0,
                DEFAULT_RICOCHET_SEARCH_RADIUS * 2.0,
                DEFAULT_RICOCHET_SEARCH_RADIUS * 2.0);
        List<LivingEntity> candidates = this.level().getEntitiesOfClass(LivingEntity.class, area,
                e -> e.isAlive() && e != owner && e != currentHit && !recentlyHitIds.contains(e.getId()));
        return candidates.stream()
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(this)))
                .orElse(null);
    }

    private void onCaughtByOwner(Entity owner) {
        this.level().playSound(null, owner.getX(), owner.getY(), owner.getZ(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.6f, 1.1f);
        if (!shieldStack.isEmpty() && owner instanceof net.minecraft.world.entity.player.Player player) {
            if (!player.getInventory().add(shieldStack.copy())) {
                player.drop(shieldStack.copy(), false);
            }
        }
    }

    private void dropShieldItemIfPresent() {
        if (!shieldStack.isEmpty()) {
            this.spawnAtLocation(shieldStack.copy());
        }
    }

    @Override
    protected void addAdditionalSaveData(@Nonnull CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Returning", isReturning());
        tag.putInt("BouncesRemaining", getBouncesRemaining());
        tag.putString("Variant", getVariant());
        tag.putFloat("Damage", damage);
        tag.putFloat("MaxRange", maxRange);
        tag.putFloat("ReturnSpeed", returnSpeed);
        if (!shieldStack.isEmpty()) {
            tag.put("ShieldStack", shieldStack.save(new CompoundTag()));
        }
    }

    @Override
    protected void readAdditionalSaveData(@Nonnull CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setReturning(tag.getBoolean("Returning"));
        if (tag.contains("BouncesRemaining")) setBouncesRemaining(tag.getInt("BouncesRemaining"));
        if (tag.contains("Variant")) setVariant(tag.getString("Variant"));
        if (tag.contains("Damage")) setDamage(tag.getFloat("Damage"));
        if (tag.contains("MaxRange")) setMaxRange(tag.getFloat("MaxRange"));
        if (tag.contains("ReturnSpeed")) setReturnSpeed(tag.getFloat("ReturnSpeed"));
        if (tag.contains("ShieldStack")) {
            this.shieldStack = ItemStack.of(tag.getCompound("ShieldStack"));
        }
    }

    @Nonnull
    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
