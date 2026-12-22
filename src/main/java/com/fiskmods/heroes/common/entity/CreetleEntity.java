package com.fiskmods.heroes.common.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Original {@code EntityCreetle}: a beetle that runs, takes wing after what is above it or when it falls, and calls
 * the others when angered. Its shell goes into iridescent gold.
 */
public class CreetleEntity extends Monster {
    private static final EntityDataAccessor<Boolean> FLYING =
            SynchedEntityData.defineId(CreetleEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> ANGRY =
            SynchedEntityData.defineId(CreetleEntity.class, EntityDataSerializers.BOOLEAN);

    private float flightTimer;
    private float prevFlightTimer;

    public CreetleEntity(EntityType<? extends CreetleEntity> type, Level level) {
        super(type, level);
        xpReward = 10;
    }

    private static SoundEvent sound(String name) {
        return SoundEvent.createVariableRangeEvent(new ResourceLocation("fiskheroes", name));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 16.0)
                .add(Attributes.MOVEMENT_SPEED, 0.4)
                .add(Attributes.ATTACK_DAMAGE, 2.0)
                .add(Attributes.FOLLOW_RANGE, 16.0);
    }

    /** Original {@code getCanSpawnHere}: as any monster, but not below sea level. */
    public static boolean canSpawn(EntityType<CreetleEntity> type, ServerLevelAccessor level, MobSpawnType reason,
                                   BlockPos pos, RandomSource random) {
        return pos.getY() >= 63 && Monster.checkMonsterSpawnRules(type, level, reason, pos, random);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, false));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0f));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(FLYING, false);
        entityData.define(ANGRY, false);
    }

    public boolean isFlying() {
        return entityData.get(FLYING);
    }

    public boolean isAngry() {
        return entityData.get(ANGRY);
    }

    public float flightProgress(float partialTick) {
        return Mth.lerp(partialTick, prevFlightTimer, flightTimer);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        LivingEntity target = getTarget();
        if (!level().isClientSide()) {
            if (isAngry() != (target != null)) {
                entityData.set(ANGRY, target != null);
                if (target != null) {
                    for (CreetleEntity other : level().getEntitiesOfClass(CreetleEntity.class,
                            getBoundingBox().inflate(96.0))) {
                        if (other != this && other.getTarget() == null) {
                            other.setTarget(target);
                        }
                    }
                }
            }
            // Wings open for a fall, or for a quarry above or out of reach of its feet
            boolean fly = isAlive() && (fallDistance > 1.0f || isFlying() && !onGround()
                    || target != null && (target.getY() > getY() + 2.0 || getNavigation().isDone() && distanceTo(target) > 3.0f));
            entityData.set(FLYING, fly);
            if (fly) {
                fly(target);
            }
        }
        prevFlightTimer = flightTimer;
        flightTimer = Mth.clamp(flightTimer + (isFlying() ? 0.125f : -0.125f), 0.0f, 1.0f);
        if (isFlying()) {
            fallDistance = 0.0f;
            if (level().isClientSide() && tickCount % 10 == 0) {
                level().playLocalSound(getX(), getY(), getZ(), sound("mob.creetle.fly"), getSoundSource(),
                        1.5f, 1.0f, false);
            }
        }
    }

    private void fly(LivingEntity target) {
        Vec3 motion = getDeltaMovement();
        if (target == null) {
            setDeltaMovement(motion.x, motion.y * 0.6, motion.z);
            return;
        }
        double height = target.getY() + target.getBbHeight() * 0.75 + random.nextDouble() - 0.5
                + random.nextGaussian() * Math.min(distanceTo(target), 10.0f);
        double lift = Math.min(Math.abs(getY() - height), 2.0) / 2.0 * 0.04;
        Vec3 toward = target.position().subtract(position()).multiply(1.0, 0.0, 1.0).normalize().scale(0.04);
        // Gravity still pulls each tick; the original only loses a little height on wing
        double y = motion.y + (getY() < height ? lift : -lift) - 0.006 + 0.08 + (horizontalCollision ? 0.1 : 0.0);
        setDeltaMovement((motion.x + toward.x) * 0.95, Mth.clamp(y, -0.4, 0.4), (motion.z + toward.z) * 0.95);
        setYRot((float) (Mth.atan2(toward.z, toward.x) * Mth.RAD_TO_DEG) - 90.0f);
        yBodyRot = getYRot();
        hasImpulse = true;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return !isFlying() && super.causeFallDamage(distance, multiplier, source);
    }

    @Override
    public MobType getMobType() {
        return MobType.ARTHROPOD;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Flying", isFlying());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(FLYING, tag.getBoolean("Flying"));
    }

    @Override
    public int getAmbientSoundInterval() {
        return 160;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return sound("mob.creetle.say");
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return sound("mob.creetle.hurt");
    }

    @Override
    protected SoundEvent getDeathSound() {
        return sound("mob.creetle.death");
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(sound("mob.creetle.step"), 0.15f, 1.0f);
    }
}
