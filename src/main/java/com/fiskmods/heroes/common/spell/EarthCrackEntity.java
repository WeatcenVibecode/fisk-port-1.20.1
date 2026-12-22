package com.fiskmods.heroes.common.spell;

import com.fiskmods.heroes.common.hero.DamageProfile;
import com.fiskmods.heroes.common.hero.modifier.combat.CombatHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;

/** Original {@code EntityEarthCrack}: holds its target up for three seconds, then drops and strikes it. */
public class EarthCrackEntity extends Entity {
    private static final int TICKS = 60;
    private static final EntityDataAccessor<Integer> CASTER =
            SynchedEntityData.defineId(EarthCrackEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TARGET =
            SynchedEntityData.defineId(EarthCrackEntity.class, EntityDataSerializers.INT);

    @Nullable
    private DamageProfile damageProfile;

    public EarthCrackEntity(EntityType<? extends EarthCrackEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        noCulling = true;
    }

    static EarthCrackEntity create(LivingEntity caster, LivingEntity target, @Nullable DamageProfile profile) {
        EarthCrackEntity crack = new EarthCrackEntity(SpellEntities.EARTH_CRACK.get(), caster.level());
        crack.entityData.set(CASTER, caster.getId());
        crack.entityData.set(TARGET, target.getId());
        crack.damageProfile = profile;
        BlockPos.MutableBlockPos pos = target.blockPosition().below().mutable();
        double y = pos.getY();
        while (pos.getY() > crack.level().getMinBuildHeight()) {
            BlockState state = crack.level().getBlockState(pos);
            if (!state.isAir() && state.isFaceSturdy(crack.level(), pos, Direction.UP)) {
                y = pos.getY() + state.getShape(crack.level(), pos).max(Direction.Axis.Y);
                break;
            }
            pos.move(Direction.DOWN);
        }
        crack.setPos(pos.getX() + 0.5, y, pos.getZ() + 0.5);
        return crack;
    }

    static boolean holds(LivingEntity target) {
        return !target.level().getEntitiesOfClass(EarthCrackEntity.class,
                target.getBoundingBox().inflate(4.0, 48.0, 4.0), c -> c.target() == target).isEmpty();
    }

    @Nullable
    public LivingEntity caster() {
        return level().getEntity(entityData.get(CASTER)) instanceof LivingEntity living ? living : null;
    }

    @Nullable
    public LivingEntity target() {
        return level().getEntity(entityData.get(TARGET)) instanceof LivingEntity living ? living : null;
    }

    @Override
    public void tick() {
        super.tick();
        LivingEntity target = target();
        if (target != null) {
            double y = target.getDeltaMovement().y;
            if (tickCount < TICKS / 2.5f) {
                y += 0.075 + 0.04 * Math.sin(Math.min(tickCount * 2.5f / TICKS, 1.0f) * Math.PI / 2.0);
            } else if (tickCount < TICKS - 5) {
                y = y * 0.9 + 0.075;
            } else {
                y -= 0.65;
                target.resetFallDistance();
            }
            target.setDeltaMovement(new Vec3(0.0, y, 0.0));
        }
        if (!level().isClientSide() && (tickCount > TICKS || target == null || !target.isAlive())) {
            if (target != null && target.isAlive()) {
                if (target instanceof Creeper creeper) {
                    creeper.ignite();
                } else {
                    target.invulnerableTime = 0;
                    LivingEntity caster = caster() != null ? caster() : target;
                    CombatHelper.applyDamageProfile(caster, target, damageProfile, 14.0f, 1.0f, new Vec3(0, -1, 0), 0.0f,
                            Spells.damage(caster));
                    playSound(SoundEvents.FIRE_EXTINGUISH, 2.0f, 1.5f);
                }
            }
            discard();
        }
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(CASTER, -1);
        entityData.define(TARGET, -1);
    }

    /** The box is tiny but what is drawn reaches far. */
    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 16384.0;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
