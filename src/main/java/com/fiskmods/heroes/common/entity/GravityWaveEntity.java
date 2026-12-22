package com.fiskmods.heroes.common.entity;

import com.fiskmods.heroes.common.gravity.GravityFields;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.IEntityAdditionalSpawnData;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;

/**
 * Original {@code EntityGravityWave}: on its first tick everything around takes its gravity, then it spreads as a ring
 * until it is 30 ticks old.
 */
public class GravityWaveEntity extends Entity implements IEntityAdditionalSpawnData {
    private int casterId = -1;
    private float radius;
    private float gravity = 1.0f;
    private boolean includeCaster;
    private int side = -1;

    public GravityWaveEntity(EntityType<? extends GravityWaveEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    public GravityWaveEntity(LivingEntity caster, Vec3 pos, int side, float radius, float gravity, boolean includeCaster) {
        this(EntitiesWorldModule.GRAVITY_WAVE.get(), caster.level());
        this.casterId = caster.getId();
        this.side = side;
        this.radius = radius;
        this.gravity = gravity;
        this.includeCaster = includeCaster;
        setPos(pos);
    }

    @Override
    public void tick() {
        super.tick();
        if (tickCount == 1) {
            for (Entity entity : level().getEntities(this, getBoundingBox().inflate(radius))) {
                if (includeCaster || entity.getId() != casterId
                        && entity.getPassengers().stream().noneMatch(rider -> rider.getId() == casterId)) {
                    GravityFields.set(entity, gravity);
                }
            }
        }
        if (tickCount > 30) {
            discard();
        }
    }

    public float radius() {
        return radius;
    }

    public int side() {
        return side;
    }

    @Nullable
    public Entity caster() {
        return level().getEntity(casterId);
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public void writeSpawnData(FriendlyByteBuf buf) {
        buf.writeInt(casterId);
        buf.writeFloat(radius);
        buf.writeFloat(gravity);
        buf.writeByte(side);
        buf.writeBoolean(includeCaster);
    }

    @Override
    public void readSpawnData(FriendlyByteBuf buf) {
        casterId = buf.readInt();
        radius = buf.readFloat();
        gravity = buf.readFloat();
        side = buf.readByte();
        includeCaster = buf.readBoolean();
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
