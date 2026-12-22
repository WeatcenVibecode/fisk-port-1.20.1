package com.fiskmods.heroes.common.spell;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Original {@code EntitySpellDuplicate}: a double of the caster standing on a circle round the target, doing
 * whatever the caster does. One hit dispels it.
 */
public class SpellDuplicateEntity extends LivingEntity {
    private static final EntityDataAccessor<Integer> OWNER =
            SynchedEntityData.defineId(SpellDuplicateEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TARGET =
            SynchedEntityData.defineId(SpellDuplicateEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> ROTATION =
            SynchedEntityData.defineId(SpellDuplicateEntity.class, EntityDataSerializers.FLOAT);

    private float spread;
    private float prevSpread;

    public SpellDuplicateEntity(EntityType<? extends SpellDuplicateEntity> type, Level level) {
        super(type, level);
        noCulling = true;
    }

    public static AttributeSupplier.Builder attributes() {
        return LivingEntity.createLivingAttributes();
    }

    static SpellDuplicateEntity create(Player owner, LivingEntity target, float offset) {
        SpellDuplicateEntity duplicate = new SpellDuplicateEntity(SpellEntities.DUPLICATE.get(), owner.level());
        duplicate.entityData.set(OWNER, owner.getId());
        duplicate.entityData.set(TARGET, target.getId());
        duplicate.entityData.set(ROTATION, Mth.wrapDegrees(offset));
        duplicate.moveTo(owner.getX(), owner.getY(), owner.getZ(), owner.getYRot(), owner.getXRot());
        return duplicate;
    }

    public static List<SpellDuplicateEntity> of(LivingEntity owner) {
        return owner.level().getEntitiesOfClass(SpellDuplicateEntity.class, owner.getBoundingBox().inflate(96.0),
                d -> d.owner() == owner && d.isAlive());
    }

    @Nullable
    public Player owner() {
        return level().getEntity(entityData.get(OWNER)) instanceof Player player ? player : null;
    }

    /** How far round the circle it has got: it slides out from the caster, 10 degrees a tick. */
    public float rotation(float partialTick) {
        float rot = entityData.get(ROTATION);
        if (rot == 0.0f) {
            return 0.0f;
        }
        float f = Math.signum(rot) * Mth.lerp(partialTick, prevSpread, spread) / rot;
        return (float) ((Math.sin((f * 2.0f - 1.0f) * Math.PI / 2.0) + 1.0) / 2.0) * rot;
    }

    @Override
    public void tick() {
        super.tick();
        float rotation = Math.abs(entityData.get(ROTATION));
        prevSpread = spread;
        spread = Math.min(spread + 10.0f, rotation);
        resetFallDistance();
        Player owner = owner();
        Entity target = level().getEntity(entityData.get(TARGET));
        if (!level().isClientSide() && (owner == null || target == null)) {
            discard();
            return;
        }
        if (owner == null || target == null) {
            return;
        }
        float offset = rotation(1.0f);
        float rad = offset * Mth.DEG_TO_RAD;
        double cos = Mth.cos(rad);
        double sin = Mth.sin(rad);
        double dx = owner.getX() - target.getX();
        double dz = owner.getZ() - target.getZ();
        setPos(dx * cos + dz * sin + target.getX(), owner.getY(), dz * cos - dx * sin + target.getZ());
        setXRot(owner.getXRot());
        setYRot(owner.getYRot() - offset);
        setYHeadRot(owner.yHeadRot - offset);
        setYBodyRot(owner.yBodyRot - offset);
        swinging = owner.swinging;
        swingTime = owner.swingTime;
        attackAnim = owner.attackAnim;
        setShiftKeyDown(owner.isShiftKeyDown());
        setPose(owner.getPose());
        if (!level().isClientSide() && (!target.isAlive() || !owner.isAlive() || distanceTo(target) > 32.0f
                || com.fiskmods.heroes.common.hero.HeroHelper.getHero(owner) == null)) {
            setHealth(0.0f);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_DROWNING)
                || source.getEntity() == null || source.getEntity() == owner()) {
            return false;
        }
        if (super.hurt(source, amount)) {
            setHealth(0.0f);
            return true;
        }
        return false;
    }

    @Override
    protected void tickDeath() {
        if (++deathTime >= 4 && !level().isClientSide()) {
            discard();
        }
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        Player owner = owner();
        return owner != null ? owner.getDimensions(pose) : super.getDimensions(pose);
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions dimensions) {
        return dimensions.height * 0.9f;
    }

    @Override
    public ItemStack getItemBySlot(EquipmentSlot slot) {
        Player owner = owner();
        return owner != null ? owner.getItemBySlot(slot) : ItemStack.EMPTY;
    }

    @Override
    public void setItemSlot(EquipmentSlot slot, ItemStack stack) {}

    @Override
    public Iterable<ItemStack> getArmorSlots() {
        return List.of();
    }

    @Override
    public HumanoidArm getMainArm() {
        Player owner = owner();
        return owner != null ? owner.getMainArm() : HumanoidArm.RIGHT;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void pushEntities() {}

    @Override
    public boolean isNoGravity() {
        return true;
    }

    @Override
    public void travel(Vec3 input) {}

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PLAYER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.PLAYER_DEATH;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(OWNER, -1);
        entityData.define(TARGET, -1);
        entityData.define(ROTATION, 0.0f);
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
