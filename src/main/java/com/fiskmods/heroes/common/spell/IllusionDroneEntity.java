package com.fiskmods.heroes.common.spell;

import com.fiskmods.heroes.common.hero.DamageProfile;
import com.fiskmods.heroes.common.hero.modifier.combat.CombatHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;

/** Original {@code EntityIllusionDrone}: a cloaked gun drone that hangs about its target and fires in bursts. */
public class IllusionDroneEntity extends FlyingMob implements Enemy {
    private static final EntityDataAccessor<Integer> TARGET =
            SynchedEntityData.defineId(IllusionDroneEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> FLAGS =
            SynchedEntityData.defineId(IllusionDroneEntity.class, EntityDataSerializers.BYTE);
    private static final int TARGETLESS = 1;
    private static final int SHOOTING = 2;

    public int cloakTimer;
    private int shootCooldown;
    private int shootTimer;
    private int ownerId = -1;
    @Nullable
    private DamageProfile damageProfile;

    public IllusionDroneEntity(EntityType<? extends IllusionDroneEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 15.0);
    }

    static void uncloak(LivingEntity owner, LivingEntity target, int quantity, double dist, @Nullable DamageProfile profile) {
        Vec3 v = owner.position().subtract(target.position()).normalize();
        for (int i = 1; i < quantity; i++) {
            IllusionDroneEntity drone = new IllusionDroneEntity(SpellEntities.DRONE.get(), owner.level());
            drone.ownerId = owner.getId();
            drone.damageProfile = profile;
            drone.entityData.set(TARGET, target.getId());
            v = v.yRot((float) Math.toRadians(360.0 / quantity));
            double f = dist;
            do {
                drone.setPos(target.getX() + v.x * f, target.getY() + 1.0, target.getZ() + v.z * f);
                f -= 0.5;
            } while (f > 0.5 && (!owner.level().isEmptyBlock(drone.blockPosition()) || !drone.hasLineOfSight(target)));
            owner.level().addFreshEntity(drone);
        }
    }

    @Nullable
    public LivingEntity droneTarget() {
        return level().getEntity(entityData.get(TARGET)) instanceof LivingEntity living ? living : null;
    }

    private boolean flag(int bit) {
        return (entityData.get(FLAGS) & bit) != 0;
    }

    private void setFlag(int bit, boolean value) {
        byte flags = entityData.get(FLAGS);
        entityData.set(FLAGS, (byte) (value ? flags | bit : flags & ~bit));
    }

    public boolean isTargetless() {
        return flag(TARGETLESS);
    }

    public boolean isShooting() {
        return flag(SHOOTING);
    }

    @Override
    public void aiStep() {
        if (isTargetless()) {
            if (++cloakTimer > 10 && !level().isClientSide()) {
                discard();
            }
            super.aiStep();
            return;
        }
        if (cloakTimer > 0) {
            cloakTimer--;
        }
        if (shootTimer > 0) {
            shootTimer--;
        } else if (shootCooldown > 0) {
            shootCooldown--;
        }
        LivingEntity target = droneTarget();
        if (!level().isClientSide()) {
            if (target == null || !target.isAlive()) {
                setFlag(TARGETLESS, true);
                setFlag(SHOOTING, false);
                return;
            }
            fly(target);
            shoot(target);
        }
        super.aiStep();
        if (target != null && !target.isInvisible()) {
            Vec3 lead = target.getDeltaMovement().scale(4.0);
            double dx = target.getX() - lead.x - getX();
            double dy = target.getY() - lead.y + target.getBbHeight() / 2.0 - getY() - getEyeHeight();
            double dz = target.getZ() - lead.z - getZ();
            float yaw = (float) (Math.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0f;
            setXRot(Mth.wrapDegrees((float) -(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * Mth.RAD_TO_DEG)));
            setYRot(Mth.wrapDegrees(yaw));
            setYHeadRot(getYRot());
            setYBodyRot(getYRot());
            if (!level().isClientSide()) {
                if (horizontalCollision) {
                    setDeltaMovement(getDeltaMovement().add(0.0, 0.1, 0.0));
                }
                if (distanceTo(target) > 6.0f) {
                    travel(new Vec3(0.0, 0.0, 2.0));
                }
            }
        }
    }

    private void fly(LivingEntity target) {
        BlockPos.MutableBlockPos pos = blockPosition().mutable();
        while (pos.getY() > level().getMinBuildHeight()) {
            pos.move(0, -1, 0);
            if (!level().isEmptyBlock(pos)) {
                break;
            }
        }
        double floor = pos.getY() + 1.0;
        double motion = getDeltaMovement().y;
        if (!target.isInvisible()) {
            if (getY() < target.getY()) {
                motion += 0.05;
            } else if (getY() - target.getY() > 2.0 && getY() > floor + 2.0) {
                motion -= 0.03;
            }
        }
        motion += getY() < floor + 2.0 ? 0.01 : -0.01;
        setDeltaMovement(getDeltaMovement().x, motion, getDeltaMovement().z);
    }

    private void shoot(LivingEntity target) {
        double range = 144.0;
        if (shootCooldown == 0 && isAlive() && !isShooting() && !target.isInvisible() && hasLineOfSight(target)
                && distanceToSqr(target) < range) {
            shootCooldown = 10 + random.nextInt(30);
            shootTimer = 40;
            setFlag(SHOOTING, true);
        }
        if (shootTimer == 0 || !isAlive() || target.isInvisible() || !hasLineOfSight(target) || distanceToSqr(target) > range) {
            setFlag(SHOOTING, false);
        }
        if (isShooting() && tickCount % 3 == 0) {
            LivingEntity hit = CombatHelper.raycast(this, 64.0, 0.0).entity();
            if (hit != null && !(hit instanceof IllusionDroneEntity) && hit.invulnerableTime < 15) {
                LivingEntity owner = level().getEntity(ownerId) instanceof LivingEntity living ? living : this;
                hit.invulnerableTime = 0;
                CombatHelper.applyDamageProfile(owner, hit, damageProfile, 1.5f, 1.0f, getLookAngle(), 0.0f,
                        // Original: a bullet of the drone's, owned by the caster
                        damageSources().mobProjectile(this, owner));
            }
            SoundEvent sound = BuiltInRegistries.SOUND_EVENT.get(new ResourceLocation("fiskheroes", "mob.illusiondrone.shoot"));
            playSound(sound != null ? sound : SoundEvent.createVariableRangeEvent(
                    new ResourceLocation("fiskheroes", "mob.illusiondrone.shoot")), 4.0f,
                    1.0f / (random.nextFloat() * 0.3f + 0.7f));
        }
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(TARGET, -1);
        entityData.define(FLAGS, (byte) 0);
    }

    @Nullable
    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return null;
    }

    @Nullable
    @Override
    protected SoundEvent getDeathSound() {
        return null;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
