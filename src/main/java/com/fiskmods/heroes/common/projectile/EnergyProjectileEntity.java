package com.fiskmods.heroes.common.projectile;

import com.fiskmods.heroes.common.entity.EntitiesWorldModule;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Locale;

/**
 * Configurable superhero energy projectile supporting beams, bolts, blasts,
 * repulsors, fireballs, icicles, sonic waves, and lightning arcs.
 */
public class EnergyProjectileEntity extends ThrowableProjectile {
    public enum Kind {
        BEAM(0xFF3B30, 7.0f, 0.0f, 0.25f, 0.0f, 32.0f, 0, 0),
        BOLT(0x00D4FF, 10.5f, 1.8f, 0.4f, 0.0f, 48.0f, 0, 0),
        BLAST(0xA855F7, 10.5f, 2.5f, 0.8f, 0.0f, 48.0f, 0, 0),
        REPULSOR(0xFFC462, 12.0f, 0.5f, 1.0f, 0.0f, 48.0f, 0, 0),
        FIREBALL(0xFF6B00, 6.0f, 2.5f, 0.5f, 0.01f, 40.0f, 4, 0),
        ICICLE(0x7DD3FC, 4.0f, 0.0f, 0.2f, 0.02f, 36.0f, 0, 80),
        SONIC_WAVE(0xC084FC, 7.0f, 3.0f, 1.1f, 0.0f, 24.0f, 0, 0),
        LIGHTNING(0x60A5FA, 9.0f, 1.5f, 0.3f, 0.0f, 40.0f, 0, 0);

        public final int defaultColor;
        public final float defaultDamage;
        public final float defaultAoeRadius;
        public final float defaultKnockback;
        public final float defaultGravity;
        public final float defaultRange;
        public final int defaultIgniteSeconds;
        public final int defaultSlowTicks;

        Kind(int defaultColor, float defaultDamage, float defaultAoeRadius, float defaultKnockback,
             float defaultGravity, float defaultRange, int defaultIgniteSeconds, int defaultSlowTicks) {
            this.defaultColor = defaultColor;
            this.defaultDamage = defaultDamage;
            this.defaultAoeRadius = defaultAoeRadius;
            this.defaultKnockback = defaultKnockback;
            this.defaultGravity = defaultGravity;
            this.defaultRange = defaultRange;
            this.defaultIgniteSeconds = defaultIgniteSeconds;
            this.defaultSlowTicks = defaultSlowTicks;
        }

        public static Kind byName(@Nullable String name) {
            if (name == null || name.isBlank()) {
                return BOLT;
            }
            try {
                return valueOf(name.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                return BOLT;
            }
        }
    }

    private static final EntityDataAccessor<String> DATA_KIND =
            SynchedEntityData.defineId(EnergyProjectileEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> DATA_COLOR =
            SynchedEntityData.defineId(EnergyProjectileEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_DAMAGE =
            SynchedEntityData.defineId(EnergyProjectileEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_AOE_RADIUS =
            SynchedEntityData.defineId(EnergyProjectileEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_SCALE =
            SynchedEntityData.defineId(EnergyProjectileEntity.class, EntityDataSerializers.FLOAT);

    private float knockback = 0.4f;
    private float maxRange = 48.0f;
    private float gravity = 0.0f;
    private int igniteSeconds = 0;
    private int slowTicks = 0;
    private boolean explosive = false;
    private boolean piercing = false;
    private Vec3 spawnOrigin = Vec3.ZERO;

    public EnergyProjectileEntity(EntityType<? extends EnergyProjectileEntity> type, Level level) {
        super(type, level);
    }

    public EnergyProjectileEntity(Level level, LivingEntity shooter, Kind kind) {
        super(EntitiesWorldModule.ENERGY_PROJECTILE.get(), shooter, level);
        this.spawnOrigin = shooter.getEyePosition();
        configureFromKind(kind);
    }

    public EnergyProjectileEntity(Level level, double x, double y, double z, Kind kind) {
        super(EntitiesWorldModule.ENERGY_PROJECTILE.get(), x, y, z, level);
        this.spawnOrigin = new Vec3(x, y, z);
        configureFromKind(kind);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_KIND, Kind.BOLT.name());
        this.entityData.define(DATA_COLOR, Kind.BOLT.defaultColor);
        this.entityData.define(DATA_DAMAGE, Kind.BOLT.defaultDamage);
        this.entityData.define(DATA_AOE_RADIUS, Kind.BOLT.defaultAoeRadius);
        this.entityData.define(DATA_SCALE, 1.0f);
    }

    public void configureFromKind(Kind kind) {
        Kind resolved = kind != null ? kind : Kind.BOLT;
        this.entityData.set(DATA_KIND, resolved.name());
        this.entityData.set(DATA_COLOR, resolved.defaultColor);
        this.entityData.set(DATA_DAMAGE, resolved.defaultDamage);
        this.entityData.set(DATA_AOE_RADIUS, resolved.defaultAoeRadius);
        this.knockback = resolved.defaultKnockback;
        this.gravity = resolved.defaultGravity;
        this.maxRange = resolved.defaultRange;
        this.igniteSeconds = resolved.defaultIgniteSeconds;
        this.slowTicks = resolved.defaultSlowTicks;
        this.explosive = (resolved == Kind.BLAST || resolved == Kind.FIREBALL);
    }

    public Kind getKind() {
        return Kind.byName(this.entityData.get(DATA_KIND));
    }

    public int getColor() {
        return this.entityData.get(DATA_COLOR);
    }

    public void setColor(int rgb) {
        this.entityData.set(DATA_COLOR, rgb & 0xFFFFFF);
    }

    public float getDamage() {
        return this.entityData.get(DATA_DAMAGE);
    }

    public void setDamage(float damage) {
        this.entityData.set(DATA_DAMAGE, Math.max(0.0f, damage));
    }

    public float getAoeRadius() {
        return this.entityData.get(DATA_AOE_RADIUS);
    }

    public void setAoeRadius(float aoeRadius) {
        this.entityData.set(DATA_AOE_RADIUS, Math.max(0.0f, aoeRadius));
    }

    public float getRenderScale() {
        return this.entityData.get(DATA_SCALE);
    }

    public void setRenderScale(float scale) {
        this.entityData.set(DATA_SCALE, Math.max(0.1f, scale));
    }

    public void setKnockback(float knockback) {
        this.knockback = Math.max(0.0f, knockback);
    }

    public float getKnockback() {
        return knockback;
    }

    public void setMaxRange(float maxRange) {
        this.maxRange = Math.max(1.0f, maxRange);
    }

    public float getMaxRange() {
        return maxRange;
    }

    public void setGravityValue(float gravity) {
        this.gravity = Math.max(0.0f, gravity);
    }

    public void setIgniteSeconds(int igniteSeconds) {
        this.igniteSeconds = Math.max(0, igniteSeconds);
    }

    public void setSlowTicks(int slowTicks) {
        this.slowTicks = Math.max(0, slowTicks);
    }

    public void setExplosive(boolean explosive) {
        this.explosive = explosive;
    }

    public void setPiercing(boolean piercing) {
        this.piercing = piercing;
    }

    public static float computeAoeDamage(float baseDamage, double distance, float radius) {
        return ProjectilePhysics.computeAoeDamage(baseDamage, distance, radius);
    }

    public static float unpackRed(int rgb) {
        return ProjectilePhysics.unpackRed(rgb);
    }

    public static float unpackGreen(int rgb) {
        return ProjectilePhysics.unpackGreen(rgb);
    }

    public static float unpackBlue(int rgb) {
        return ProjectilePhysics.unpackBlue(rgb);
    }

    @Override
    protected float getGravity() {
        return gravity;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.spawnOrigin.equals(Vec3.ZERO) && this.tickCount == 1) {
            this.spawnOrigin = this.position();
        }
        if (!this.level().isClientSide) {
            if (this.position().distanceToSqr(this.spawnOrigin) > (double) maxRange * maxRange || this.tickCount > 200) {
                this.discard();
                return;
            }
        } else {
            spawnKindParticle();
        }
    }

    private void spawnKindParticle() {
        Kind kind = getKind();
        switch (kind) {
            case FIREBALL -> this.level().addParticle(ParticleTypes.FLAME, getX(), getY(), getZ(), 0, 0, 0);
            case ICICLE -> this.level().addParticle(ParticleTypes.SNOWFLAKE, getX(), getY(), getZ(), 0, 0, 0);
            case LIGHTNING, BOLT -> this.level().addParticle(ParticleTypes.ELECTRIC_SPARK, getX(), getY(), getZ(), 0, 0, 0);
            case REPULSOR -> {
                // Only while actually travelling, and sparsely: a parked bolt used to pile up white END_ROD sprites.
                if (this.tickCount % 3 == 0 && getDeltaMovement().lengthSqr() > 0.01) {
                    this.level().addParticle(ParticleTypes.END_ROD, getX(), getY(), getZ(), 0, 0, 0);
                }
            }
            case SONIC_WAVE -> this.level().addParticle(ParticleTypes.SONIC_BOOM, getX(), getY(), getZ(), 0, 0, 0);
            default -> this.level().addParticle(ParticleTypes.END_ROD, getX(), getY(), getZ(), 0, 0, 0);
        }
    }

    @Override
    protected void onHitEntity(@Nonnull EntityHitResult result) {
        super.onHitEntity(result);
        if (this.level().isClientSide) {
            return;
        }
        Entity hit = result.getEntity();
        Entity owner = this.getOwner();
        if (hit == owner) {
            return;
        }

        float dmg = getDamage();
        if (dmg > 0.0f) {
            hit.hurt(this.damageSources().indirectMagic(this, owner), dmg);
        }
        if (knockback > 0.0f && this.getDeltaMovement().lengthSqr() > 1e-6) {
            Vec3 dir = this.getDeltaMovement().normalize();
            hit.push(dir.x * knockback, 0.2 * knockback, dir.z * knockback);
        }
        if (igniteSeconds > 0) {
            hit.setSecondsOnFire(igniteSeconds);
        }
        if (slowTicks > 0 && hit instanceof LivingEntity living) {
            living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, slowTicks, 2));
        }

        applyImpactEffects(result.getLocation(), hit);
        if (!piercing) {
            this.discard();
        }
    }

    @Override
    protected void onHitBlock(@Nonnull BlockHitResult result) {
        super.onHitBlock(result);
        if (!this.level().isClientSide) {
            applyImpactEffects(result.getLocation(), null);
            this.discard();
        }
    }

    private void applyImpactEffects(Vec3 pos, @Nullable Entity directHit) {
        float radius = getAoeRadius();
        Entity owner = this.getOwner();
        if (radius > 0.0f) {
            AABB area = AABB.ofSize(pos, radius * 2.0, radius * 2.0, radius * 2.0);
            for (LivingEntity target : this.level().getEntitiesOfClass(LivingEntity.class, area)) {
                if (target == owner || target == directHit) {
                    continue;
                }
                double dist = target.position().distanceTo(pos);
                float splash = computeAoeDamage(getDamage(), dist, radius);
                if (splash > 0.0f) {
                    target.hurt(this.damageSources().indirectMagic(this, owner), splash);
                    if (igniteSeconds > 0) {
                        target.setSecondsOnFire(Math.max(1, igniteSeconds / 2));
                    }
                    if (slowTicks > 0) {
                        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, slowTicks / 2, 1));
                    }
                }
            }
        }

        if (explosive && getKind() == Kind.BLAST) {
            this.level().explode(this, pos.x, pos.y, pos.z, Math.max(1.0f, radius), Level.ExplosionInteraction.NONE);
        }

        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.EXPLOSION, pos.x, pos.y, pos.z, 2, 0.1, 0.1, 0.1, 0.0);
        }
    }

    @Override
    protected void addAdditionalSaveData(@Nonnull CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("Kind", getKind().name());
        tag.putInt("Color", getColor());
        tag.putFloat("Damage", getDamage());
        tag.putFloat("AoeRadius", getAoeRadius());
        tag.putFloat("RenderScale", getRenderScale());
        tag.putFloat("Knockback", knockback);
        tag.putFloat("MaxRange", maxRange);
        tag.putFloat("Gravity", gravity);
        tag.putInt("IgniteSeconds", igniteSeconds);
        tag.putInt("SlowTicks", slowTicks);
        tag.putBoolean("Explosive", explosive);
        tag.putBoolean("Piercing", piercing);
    }

    @Override
    protected void readAdditionalSaveData(@Nonnull CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Kind")) {
            configureFromKind(Kind.byName(tag.getString("Kind")));
        }
        if (tag.contains("Color")) setColor(tag.getInt("Color"));
        if (tag.contains("Damage")) setDamage(tag.getFloat("Damage"));
        if (tag.contains("AoeRadius")) setAoeRadius(tag.getFloat("AoeRadius"));
        if (tag.contains("RenderScale")) setRenderScale(tag.getFloat("RenderScale"));
        if (tag.contains("Knockback")) this.knockback = tag.getFloat("Knockback");
        if (tag.contains("MaxRange")) this.maxRange = tag.getFloat("MaxRange");
        if (tag.contains("Gravity")) this.gravity = tag.getFloat("Gravity");
        if (tag.contains("IgniteSeconds")) this.igniteSeconds = tag.getInt("IgniteSeconds");
        if (tag.contains("SlowTicks")) this.slowTicks = tag.getInt("SlowTicks");
        this.explosive = tag.getBoolean("Explosive");
        this.piercing = tag.getBoolean("Piercing");
    }

    @Nonnull
    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
