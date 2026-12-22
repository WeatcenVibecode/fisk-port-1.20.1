package com.fiskmods.heroes.common.spell;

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
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import org.joml.Vector3f;

/** The ring of air of the atmospheric spell (original {@code EntitySHSpellWaveFX}); it only looks. */
public class SpellWaveEntity extends Entity {
    public static final int LIFETIME = 30;
    private static final EntityDataAccessor<Vector3f> DIRECTION =
            SynchedEntityData.defineId(SpellWaveEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Integer> CASTER =
            SynchedEntityData.defineId(SpellWaveEntity.class, EntityDataSerializers.INT);

    public SpellWaveEntity(EntityType<? extends SpellWaveEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        noCulling = true;
    }

    static SpellWaveEntity create(LivingEntity caster) {
        SpellWaveEntity wave = new SpellWaveEntity(SpellEntities.WAVE.get(), caster.level());
        wave.setPos(caster.getX(), caster.getEyeY(), caster.getZ());
        wave.entityData.set(DIRECTION, caster.getLookAngle().normalize().toVector3f());
        wave.entityData.set(CASTER, caster.getId());
        return wave;
    }

    public Vec3 direction() {
        return new Vec3(entityData.get(DIRECTION));
    }

    public Entity caster() {
        return level().getEntity(entityData.get(CASTER));
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 step = direction().scale(1.5);
        setPos(getX() + step.x, getY() + step.y, getZ() + step.z);
        if (!level().isClientSide() && tickCount >= LIFETIME) {
            discard();
        }
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(DIRECTION, new Vector3f(0, 0, 1));
        entityData.define(CASTER, -1);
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
