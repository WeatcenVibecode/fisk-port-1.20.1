package com.fiskmods.heroes.common.projectile;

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

/**
 * An arc from one struck entity to the next (original {@code EntityLightningCast} whose anchor is not the caster):
 * it stands at the far end and lives seven ticks.
 */
public class BlastArcEntity extends Entity {
    private static final EntityDataAccessor<Integer> CASTER =
            SynchedEntityData.defineId(BlastArcEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ANCHOR =
            SynchedEntityData.defineId(BlastArcEntity.class, EntityDataSerializers.INT);

    public BlastArcEntity(EntityType<? extends BlastArcEntity> type, Level level) {
        super(type, level);
        noCulling = true;
    }

    public static void spawn(LivingEntity caster, Entity anchor, Vec3 end) {
        BlastArcEntity arc = new BlastArcEntity(GadgetEntities.BLAST_ARC.get(), caster.level());
        arc.entityData.set(CASTER, caster.getId());
        arc.entityData.set(ANCHOR, anchor.getId());
        arc.setPos(end);
        caster.level().addFreshEntity(arc);
    }

    public Entity caster() {
        return level().getEntity(entityData.get(CASTER));
    }

    public Entity anchor() {
        return level().getEntity(entityData.get(ANCHOR));
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && tickCount >= 7) {
            discard();
        }
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(CASTER, -1);
        entityData.define(ANCHOR, -1);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96.0 * 96.0;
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
