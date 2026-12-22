package com.fiskmods.heroes.common.projectile;

import com.fiskmods.heroes.common.entity.EntitiesWorldModule;
import com.fiskmods.heroes.common.hero.modifier.combat.CombatHelper;
import com.fiskmods.heroes.common.hero.DamageProfile;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.entity.IEntityAdditionalSpawnData;
import net.minecraftforge.fml.DistExecutor;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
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
public class EnergyProjectileEntity extends ThrowableProjectile implements IEntityAdditionalSpawnData {
    public enum Kind {
        BEAM(0xFF3B30, 7.0f, 0.0f, 0.25f, 0.0f, 32.0f, 0, 0),
        BOLT(0xFF0000, 10.5f, 0.0f, 0.0f, 0.001f, 48.0f, 0, 0),
        BLAST(0xA855F7, 10.5f, 2.5f, 0.8f, 0.0f, 48.0f, 0, 0),
        REPULSOR(0xFFC462, 12.0f, 0.5f, 1.0f, 0.0f, 48.0f, 0, 0),
        FIREBALL(0xFF6B00, 6.0f, 2.5f, 0.0f, 0.01f, 40.0f, 0, 0),
        ICICLE(0x7DD3FC, 4.0f, 0.0f, 0.0f, 0.025f, 36.0f, 0, 0),
        SONIC_WAVE(0xC084FC, 7.0f, 3.0f, 1.1f, 0.0f, 24.0f, 0, 0),
        LIGHTNING(0x60A5FA, 9.0f, 1.5f, 0.3f, 0.0f, 40.0f, 0, 0),
        SPIKE(0x5A7D2A, 1.5f, 0.0f, 0.0f, 0.0175f, 18.0f, 0, 0);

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

        /** Initial speed in blocks per tick (original {@code getVelocity} of each thrown entity). */
        public float speed() {
            return switch (this) {
                case BOLT, ICICLE -> 4.0f;
                case SPIKE -> 4.5f;
                case FIREBALL -> 1.5f;
                default -> 1.65f;
            };
        }

        /** Ticks after which the original entities give up. */
        public int lifetime() {
            return switch (this) {
                case BOLT -> 120;
                case FIREBALL -> 1200;
                default -> 200;
            };
        }

        /** The kinds ported from their own original entity, which flies until it hits something. */
        public boolean fliesUntilHit() {
            return this == BOLT || this == FIREBALL || this == ICICLE || this == SPIKE;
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
    @Nullable
    private DamageProfile profile;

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
        this.explosive = resolved == Kind.BLAST;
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

    public void setDamageProfile(@Nullable DamageProfile profile) {
        this.profile = profile;
    }

    /** Sends the projectile off the way the original thrown entities leave their thrower. */
    public void launch(Vec3 direction, float inaccuracy) {
        this.shoot(direction.x, direction.y, direction.z, getKind().speed(), inaccuracy);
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
        double px = getX();
        double py = getY();
        double pz = getZ();
        super.tick();
        if (this.spawnOrigin.equals(Vec3.ZERO) && this.tickCount == 1) {
            this.spawnOrigin = this.position();
        }
        Kind kind = getKind();
        if (!this.level().isClientSide) {
            if (this.tickCount > kind.lifetime() || !kind.fliesUntilHit()
                    && this.position().distanceToSqr(this.spawnOrigin) > (double) maxRange * maxRange) {
                this.discard();
            }
        } else if (kind == Kind.FIREBALL) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.fiskmods.heroes.client.particle.ThrownShotParticles
                    .fireTrail(this, this.getOwner(), px, py, pz));
        }
    }

    /** Hurts {@code hit} through the ability's damage profile when there is one. */
    private boolean damage(Entity hit, float multiplier) {
        Entity owner = this.getOwner();
        if (profile != null && hit instanceof LivingEntity target && owner instanceof LivingEntity attacker) {
            return CombatHelper.applyDamageProfile(attacker, target, profile, getDamage(), multiplier,
                    this.getDeltaMovement().normalize(), 0.0f);
        }
        return hit.hurt(this.damageSources().indirectMagic(this, owner), getDamage() * multiplier);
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
        switch (getKind()) {
            case BOLT -> {
                hit.invulnerableTime = 0;
                damage(hit, 1.0f);
                boltImpact(result.getLocation());
            }
            case ICICLE -> {
                if (random.nextBoolean()) {
                    hit.invulnerableTime = 0;
                }
                damage(hit, 1.0f);
                shatter(result.getLocation());
            }
            case SPIKE -> {
                if (random.nextBoolean()) {
                    hit.invulnerableTime = 0;
                }
                if (!damage(hit, 1.0f)) {
                    return; // flies on past whatever it cannot hurt
                }
            }
            case FIREBALL -> fireExplosion(result.getLocation(), hit);
            default -> {
                damage(hit, 1.0f);
                applyImpactEffects(result.getLocation(), hit);
            }
        }
        if (!piercing) {
            this.discard();
        }
    }

    @Override
    protected void onHitBlock(@Nonnull BlockHitResult result) {
        super.onHitBlock(result);
        if (this.level().isClientSide) {
            return;
        }
        switch (getKind()) {
            case BOLT -> boltImpact(result.getLocation());
            case ICICLE -> shatter(result.getLocation());
            case SPIKE -> {
            }
            case FIREBALL -> fireExplosion(result.getLocation(), null);
            default -> applyImpactEffects(result.getLocation(), null);
        }
        this.discard();
    }

    private void boltImpact(Vec3 pos) {
        if (explosive) {
            this.level().explode(this.getOwner(), pos.x, pos.y, pos.z, 1.25f, Level.ExplosionInteraction.NONE);
        } else if (this.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.SMOKE, pos.x, pos.y, pos.z, 8, 0.0, 0.0, 0.0, 0.03);
        }
    }

    private void shatter(Vec3 pos) {
        if (this.level() instanceof ServerLevel level) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState()),
                    pos.x, pos.y, pos.z, 8, 0.05, 0.05, 0.05, 0.05);
        }
        sound("entity.icicle.impact", pos, 1.0f, 0.9f + random.nextFloat() * 0.1f);
    }

    /** Original {@code EntityFireBlast.onImpact}: everything around takes damage falling off with distance. */
    private void fireExplosion(Vec3 pos, @Nullable Entity direct) {
        Entity owner = this.getOwner();
        float radius = getAoeRadius();
        float base = getDamage();
        if (direct != null) {
            damage(direct, 1.0f);
        }
        for (Entity entity : this.level().getEntities(this, AABB.ofSize(pos, radius * 2.0, radius * 2.0, radius * 2.0),
                e -> e != owner && e != direct && e instanceof LivingEntity)) {
            double distance = pos.distanceTo(entity.getBoundingBox().getCenter());
            if (distance < radius && base > 0.0f) {
                float scaled = (float) ((radius - distance) / radius);
                damage(entity, Math.max(base * scaled, 1.0f) / base);
            }
        }
        if (this.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.FLAME, pos.x, pos.y, pos.z, 60, 0.4, 0.4, 0.4, 0.08);
            level.sendParticles(ParticleTypes.EXPLOSION, pos.x, pos.y, pos.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
        sound("entity.fireball.explode", pos, 1.5f, 0.9f);
    }

    private void sound(String name, Vec3 pos, float volume, float pitch) {
        this.level().playSound(null, pos.x, pos.y, pos.z,
                SoundEvent.createVariableRangeEvent(new ResourceLocation("fiskheroes", name)), SoundSource.PLAYERS, volume, pitch);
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
                }
            }
        }
        if (explosive) {
            this.level().explode(this, pos.x, pos.y, pos.z, Math.max(1.0f, radius), Level.ExplosionInteraction.NONE);
        }
        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.EXPLOSION, pos.x, pos.y, pos.z, 2, 0.1, 0.1, 0.1, 0.0);
        }
    }

    /** Clients fly the shot from its spawn data; the motion packet caps each axis at 3.9 blocks per tick. */
    @Override
    public void lerpMotion(double x, double y, double z) {
        Vec3 own = this.getDeltaMovement();
        if (Math.abs(x - Mth.clamp(own.x, -3.9, 3.9)) < 0.01 && Math.abs(y - Mth.clamp(own.y, -3.9, 3.9)) < 0.01
                && Math.abs(z - Mth.clamp(own.z, -3.9, 3.9)) < 0.01) {
            return;
        }
        super.lerpMotion(x, y, z);
    }

    @Override
    public void writeSpawnData(FriendlyByteBuf buf) {
        Entity owner = this.getOwner();
        buf.writeVarInt(owner == null ? -1 : owner.getId());
        // The vanilla spawn and motion packets cap speed at 3.9 per axis, below that of the bolts
        Vec3 motion = this.getDeltaMovement();
        buf.writeDouble(motion.x);
        buf.writeDouble(motion.y);
        buf.writeDouble(motion.z);
    }

    @Override
    public void readSpawnData(FriendlyByteBuf buf) {
        Entity owner = this.level().getEntity(buf.readVarInt());
        if (owner != null) {
            this.setOwner(owner);
        }
        this.setDeltaMovement(buf.readDouble(), buf.readDouble(), buf.readDouble());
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
