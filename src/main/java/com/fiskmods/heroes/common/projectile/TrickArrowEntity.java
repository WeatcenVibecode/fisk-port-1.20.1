package com.fiskmods.heroes.common.projectile;

import com.fiskmods.heroes.common.entity.EntitiesWorldModule;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nonnull;
import java.util.ArrayList;
import java.util.List;

/**
 * Multi-purpose superhero trick arrow supporting explosive, fire, frost, smoke,
 * grapple, EMP, kryptonite/tutridium, sonic, triple, and utility variants.
 */
public class TrickArrowEntity extends AbstractArrow {
    public static final int DEFAULT_DETONATOR_FUSE_TICKS = 40;
    public static final int MAX_SLIME_BOUNCES = 3;
    public static final float TRIPLE_SPREAD_DEGREES = 7.5f;

    private static final EntityDataAccessor<String> DATA_ARROW_TYPE =
            SynchedEntityData.defineId(TrickArrowEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> DATA_COLOR =
            SynchedEntityData.defineId(TrickArrowEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_FUSE_TICKS =
            SynchedEntityData.defineId(TrickArrowEntity.class, EntityDataSerializers.INT);

    private int slimeBouncesRemaining = 0;
    private boolean detonated = false;

    public TrickArrowEntity(EntityType<? extends TrickArrowEntity> type, Level level) {
        super(type, level);
    }

    public TrickArrowEntity(Level level, LivingEntity shooter, TrickArrowType arrowType) {
        super(EntitiesWorldModule.TRICK_ARROW.get(), shooter, level);
        setArrowType(arrowType);
    }

    public TrickArrowEntity(Level level, double x, double y, double z, TrickArrowType arrowType) {
        super(EntitiesWorldModule.TRICK_ARROW.get(), x, y, z, level);
        setArrowType(arrowType);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_ARROW_TYPE, TrickArrowType.NORMAL.getId());
        this.entityData.define(DATA_COLOR, TrickArrowType.NORMAL.getColor());
        this.entityData.define(DATA_FUSE_TICKS, -1);
    }

    public TrickArrowType getArrowType() {
        return TrickArrowType.byName(this.entityData.get(DATA_ARROW_TYPE));
    }

    public void setArrowType(TrickArrowType type) {
        TrickArrowType resolved = type != null ? type : TrickArrowType.NORMAL;
        this.entityData.set(DATA_ARROW_TYPE, resolved.getId());
        this.entityData.set(DATA_COLOR, resolved.getColor());
        this.setBaseDamage(resolved.getBaseDamage());
        if (resolved == TrickArrowType.DETONATOR) {
            this.entityData.set(DATA_FUSE_TICKS, DEFAULT_DETONATOR_FUSE_TICKS);
        } else {
            this.entityData.set(DATA_FUSE_TICKS, -1);
        }
        if (resolved == TrickArrowType.SLIME) {
            this.slimeBouncesRemaining = MAX_SLIME_BOUNCES;
        }
        if (resolved.isArmorPiercing()) {
            this.setPierceLevel((byte) 2);
        }
    }

    public int getColor() {
        return this.entityData.get(DATA_COLOR);
    }

    public int getFuseTicks() {
        return this.entityData.get(DATA_FUSE_TICKS);
    }

    public void setFuseTicks(int ticks) {
        this.entityData.set(DATA_FUSE_TICKS, ticks);
    }

    public int getSlimeBouncesRemaining() {
        return slimeBouncesRemaining;
    }

    /**
     * Spawns a 3-arrow fan volley for {@link TrickArrowType#TRIPLE} and {@link TrickArrowType#TRIPLE_EXPLOSIVE}.
     */
    public static List<TrickArrowEntity> spawnTripleVolley(
            Level level,
            LivingEntity shooter,
            TrickArrowType type,
            float velocity,
            float inaccuracy
    ) {
        TrickArrowType payloadType = (type == TrickArrowType.TRIPLE_EXPLOSIVE)
                ? TrickArrowType.EXPLOSIVE
                : TrickArrowType.NORMAL;

        List<TrickArrowEntity> spawned = new ArrayList<>(3);
        float[] yawOffsets = computeTripleYawOffsets(TRIPLE_SPREAD_DEGREES);
        for (float yawOffset : yawOffsets) {
            TrickArrowEntity arrow = new TrickArrowEntity(level, shooter, payloadType);
            arrow.shootFromRotation(shooter, shooter.getXRot(), shooter.getYRot() + yawOffset, 0.0f, velocity, inaccuracy);
            level.addFreshEntity(arrow);
            spawned.add(arrow);
        }
        return spawned;
    }

    /**
     * Returns the yaw offsets in degrees for a triple-arrow volley.
     */
    public static float[] computeTripleYawOffsets(float spreadDegrees) {
        return ProjectilePhysics.computeTripleYawOffsets(spreadDegrees);
    }

    /**
     * Computes a grapple pull vector from shooter position toward anchor position.
     */
    public static Vec3 computeGrapplePullVector(Vec3 shooterPos, Vec3 anchorPos, double strength) {
        return ProjectilePhysics.computeTrickArrowGrapplePull(shooterPos, anchorPos, strength);
    }

    /**
     * Computes reflected bounce velocity for slime / ricochet arrows.
     */
    public static Vec3 computeBounceVelocity(Vec3 velocity, Vec3 normal, double restitution) {
        return ProjectilePhysics.computeReflectionVelocity(velocity, normal, restitution);
    }

    @Override
    public void tick() {
        super.tick();
        TrickArrowType type = getArrowType();

        if (!this.level().isClientSide && type == TrickArrowType.DETONATOR && this.inGround && !this.detonated) {
            int fuse = getFuseTicks();
            if (fuse > 0) {
                setFuseTicks(fuse - 1);
            } else if (fuse == 0) {
                detonate(this.position(), type.getEffectRadius());
                this.discard();
                return;
            }
        }

        if (this.level().isClientSide && !this.inGround) {
            spawnTrailParticle(type);
        }
    }

    private void spawnTrailParticle(TrickArrowType type) {
        switch (type) {
            case FIRE -> this.level().addParticle(ParticleTypes.FLAME, getX(), getY(), getZ(), 0, 0, 0);
            case FROST -> this.level().addParticle(ParticleTypes.SNOWFLAKE, getX(), getY(), getZ(), 0, 0, 0);
            case SMOKE -> this.level().addParticle(ParticleTypes.SMOKE, getX(), getY(), getZ(), 0, 0, 0);
            case KRYPTONITE -> this.level().addParticle(ParticleTypes.HAPPY_VILLAGER, getX(), getY(), getZ(), 0, 0, 0);
            case EMP, SONIC -> this.level().addParticle(ParticleTypes.ELECTRIC_SPARK, getX(), getY(), getZ(), 0, 0, 0);
            default -> {}
        }
    }

    @Override
    protected void onHitEntity(@Nonnull EntityHitResult result) {
        TrickArrowType type = getArrowType();
        if (type == TrickArrowType.BOXING_GLOVE && result.getEntity() instanceof LivingEntity target) {
            Vec3 knock = this.getDeltaMovement().normalize().scale(2.2);
            target.push(knock.x, 0.55, knock.z);
        }
        super.onHitEntity(result);
    }

    @Override
    protected void doPostHurtEffects(@Nonnull LivingEntity target) {
        super.doPostHurtEffects(target);
        if (this.level().isClientSide) {
            return;
        }
        TrickArrowType type = getArrowType();
        Vec3 hitPos = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);

        switch (type) {
            case EXPLOSIVE, TRIPLE_EXPLOSIVE -> {
                detonate(hitPos, type.getEffectRadius());
                this.discard();
            }
            case FIRE -> target.setSecondsOnFire(5);
            case FROST -> {
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 2));
                target.setTicksFrozen(Math.min(target.getTicksRequiredToFreeze() + 80, 240));
            }
            case SMOKE -> triggerSmokeCloud(hitPos, type.getEffectRadius());
            case GRAPPLE -> {
                Entity owner = this.getOwner();
                if (owner != null) {
                    Vec3 pull = computeGrapplePullVector(target.position(), owner.position(), 1.35);
                    target.setDeltaMovement(pull);
                    target.hurtMarked = true;
                }
            }
            case EMP -> triggerEmpPulse(hitPos, type.getEffectRadius());
            case KRYPTONITE -> {
                target.addEffect(new MobEffectInstance(MobEffects.POISON, 120, 1));
                target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 140, 1));
                target.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 0));
            }
            case SONIC -> triggerSonicBurst(hitPos, type.getEffectRadius());
            case ENDER_PEARL -> teleportOwnerTo(hitPos);
            case VINE -> target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 120, 4));
            case VIBRANIUM -> target.hurt(this.damageSources().arrow(this, this.getOwner()), 3.0f);
            default -> {}
        }
    }

    @Override
    protected void onHitBlock(@Nonnull BlockHitResult result) {
        TrickArrowType type = getArrowType();

        if (!this.level().isClientSide && type == TrickArrowType.SLIME && this.slimeBouncesRemaining > 0) {
            this.slimeBouncesRemaining--;
            Vec3 normal = Vec3.atLowerCornerOf(result.getDirection().getNormal());
            Vec3 bounced = computeBounceVelocity(this.getDeltaMovement(), normal, 0.85);
            this.setDeltaMovement(bounced);
            this.level().playSound(null, getX(), getY(), getZ(), SoundEvents.SLIME_BLOCK_STEP, SoundSource.NEUTRAL, 0.9f, 1.1f);
            return;
        }

        super.onHitBlock(result);
        if (this.level().isClientSide) {
            return;
        }

        Vec3 hitPos = result.getLocation();
        BlockPos blockPos = result.getBlockPos();
        Direction face = result.getDirection();

        switch (type) {
            case EXPLOSIVE, TRIPLE_EXPLOSIVE -> {
                detonate(hitPos, type.getEffectRadius());
                this.discard();
            }
            case FIRE -> {
                BlockPos firePos = blockPos.relative(face);
                if (this.level().isEmptyBlock(firePos)) {
                    this.level().setBlockAndUpdate(firePos, Blocks.FIRE.defaultBlockState());
                }
            }
            case FROST -> freezeArea(blockPos, 2);
            case SMOKE -> triggerSmokeCloud(hitPos, type.getEffectRadius());
            case GRAPPLE -> {
                Entity owner = this.getOwner();
                if (owner != null) {
                    Vec3 pull = computeGrapplePullVector(owner.position(), hitPos, 1.6);
                    owner.setDeltaMovement(owner.getDeltaMovement().add(pull));
                    owner.hurtMarked = true;
                }
            }
            case EMP -> triggerEmpPulse(hitPos, type.getEffectRadius());
            case KRYPTONITE -> applyKryptoniteField(hitPos, type.getEffectRadius());
            case SONIC -> triggerSonicBurst(hitPos, type.getEffectRadius());
            case ENDER_PEARL -> {
                teleportOwnerTo(hitPos.add(face.getStepX() * 0.5, face.getStepY() * 0.5 + 0.2, face.getStepZ() * 0.5));
                this.discard();
            }
            case TORCH -> {
                BlockPos placePos = blockPos.relative(face);
                if (this.level().isEmptyBlock(placePos) && Blocks.TORCH.defaultBlockState().canSurvive(this.level(), placePos)) {
                    this.level().setBlockAndUpdate(placePos, Blocks.TORCH.defaultBlockState());
                    this.discard();
                }
            }
            case VINE -> {
                BlockPos placePos = blockPos.relative(face);
                if (this.level().isEmptyBlock(placePos)) {
                    this.level().setBlockAndUpdate(placePos, Blocks.VINE.defaultBlockState());
                }
            }
            default -> {}
        }
    }

    private void detonate(Vec3 pos, float radius) {
        if (this.detonated) {
            return;
        }
        this.detonated = true;
        this.level().explode(this, pos.x, pos.y, pos.z, radius, Level.ExplosionInteraction.TNT);
    }

    private void freezeArea(BlockPos center, int radius) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    BlockPos p = center.offset(dx, dy, dz);
                    BlockState state = this.level().getBlockState(p);
                    if (state.is(Blocks.WATER)) {
                        this.level().setBlockAndUpdate(p, Blocks.FROSTED_ICE.defaultBlockState());
                    } else if (state.isAir() && this.level().getBlockState(p.below()).isSolidRender(this.level(), p.below())) {
                        this.level().setBlockAndUpdate(p, Blocks.SNOW.defaultBlockState());
                    }
                }
            }
        }
    }

    private void triggerSmokeCloud(Vec3 pos, float radius) {
        AABB box = AABB.ofSize(pos, radius * 2.0, radius * 2.0, radius * 2.0);
        for (LivingEntity living : this.level().getEntitiesOfClass(LivingEntity.class, box)) {
            if (living != this.getOwner()) {
                living.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 100, 0));
            }
        }
        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE, pos.x, pos.y + 0.5, pos.z, 36, radius * 0.4, 0.8, radius * 0.4, 0.02);
        }
        this.level().playSound(null, pos.x, pos.y, pos.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.NEUTRAL, 1.0f, 0.8f);
    }

    private void triggerEmpPulse(Vec3 pos, float radius) {
        AABB box = AABB.ofSize(pos, radius * 2.0, radius * 2.0, radius * 2.0);
        for (LivingEntity living : this.level().getEntitiesOfClass(LivingEntity.class, box)) {
            if (living != this.getOwner()) {
                living.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 1));
                living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1));
                living.hurt(this.damageSources().magic(), 4.0f);
            }
        }
        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.x, pos.y + 0.3, pos.z, 30, radius * 0.35, 0.6, radius * 0.35, 0.08);
        }
    }

    private void applyKryptoniteField(Vec3 pos, float radius) {
        AABB box = AABB.ofSize(pos, radius * 2.0, radius * 2.0, radius * 2.0);
        for (LivingEntity living : this.level().getEntitiesOfClass(LivingEntity.class, box)) {
            if (living != this.getOwner()) {
                living.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1));
                living.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 1));
            }
        }
    }

    private void triggerSonicBurst(Vec3 pos, float radius) {
        AABB box = AABB.ofSize(pos, radius * 2.0, radius * 2.0, radius * 2.0);
        for (LivingEntity living : this.level().getEntitiesOfClass(LivingEntity.class, box)) {
            if (living != this.getOwner()) {
                Vec3 pushDir = living.position().subtract(pos);
                if (pushDir.lengthSqr() > 1e-4) {
                    Vec3 norm = pushDir.normalize();
                    living.push(norm.x * 1.4, 0.45, norm.z * 1.4);
                }
                living.hurt(this.damageSources().sonicBoom(this.getOwner() != null ? this.getOwner() : this), 5.0f);
            }
        }
        this.level().playSound(null, pos.x, pos.y, pos.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.NEUTRAL, 0.9f, 1.3f);
    }

    private void teleportOwnerTo(Vec3 pos) {
        Entity owner = this.getOwner();
        if (owner != null && !owner.level().isClientSide) {
            owner.teleportTo(pos.x, pos.y, pos.z);
            owner.resetFallDistance();
            this.level().playSound(null, pos.x, pos.y, pos.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0f, 1.0f);
        }
    }

    @Nonnull
    @Override
    protected ItemStack getPickupItem() {
        return new ItemStack(Items.ARROW);
    }

    @Override
    public void addAdditionalSaveData(@Nonnull CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("TrickArrowType", getArrowType().getId());
        tag.putInt("Color", getColor());
        tag.putInt("FuseTicks", getFuseTicks());
        tag.putInt("SlimeBounces", slimeBouncesRemaining);
        tag.putBoolean("Detonated", detonated);
    }

    @Override
    public void readAdditionalSaveData(@Nonnull CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("TrickArrowType")) {
            setArrowType(TrickArrowType.byName(tag.getString("TrickArrowType")));
        }
        if (tag.contains("Color")) {
            this.entityData.set(DATA_COLOR, tag.getInt("Color"));
        }
        if (tag.contains("FuseTicks")) {
            setFuseTicks(tag.getInt("FuseTicks"));
        }
        if (tag.contains("SlimeBounces")) {
            this.slimeBouncesRemaining = tag.getInt("SlimeBounces");
        }
        this.detonated = tag.getBoolean("Detonated");
    }

    @Nonnull
    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
