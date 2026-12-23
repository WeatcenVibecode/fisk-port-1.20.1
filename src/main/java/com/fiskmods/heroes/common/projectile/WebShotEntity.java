package com.fiskmods.heroes.common.projectile;

import com.fiskmods.heroes.common.hero.DamageProfile;
import com.fiskmods.heroes.common.hero.modifier.combat.CombatHelper;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * Original {@code AbstractEntityWeb} with its impact, sticky, ricochet and rapid variants: a patch of web shot from the
 * wrist that sticks where it lands. The sticky one clings to a body and slows it for each patch round its legs.
 */
public class WebShotEntity extends Projectile {
    public enum Kind {
        IMPACT(7.5f, 0.25f), STICKY(7.5f, 0.25f), RICOCHET(6.0f, 0.25f), RAPID(7.5f, 0.75f);

        final float speed, stray;

        Kind(float speed, float stray) {
            this.speed = speed;
            this.stray = stray;
        }
    }

    private static final EntityDataAccessor<Integer> KIND =
            SynchedEntityData.defineId(WebShotEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SHOOTER =
            SynchedEntityData.defineId(WebShotEntity.class, EntityDataSerializers.INT);
    /** The face stuck to, -1 in flight. */
    private static final EntityDataAccessor<Integer> FACE =
            SynchedEntityData.defineId(WebShotEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> HOOKED =
            SynchedEntityData.defineId(WebShotEntity.class, EntityDataSerializers.INT);
    /** Where on the body it clings, in the body's own frame. */
    private static final EntityDataAccessor<Vector3f> OFFSET =
            SynchedEntityData.defineId(WebShotEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Integer> LIFE =
            SynchedEntityData.defineId(WebShotEntity.class, EntityDataSerializers.INT);
    private static final UUID SLOWNESS = UUID.fromString("7a0f3c52-9d1e-4f6b-8a43-5c2f1b9e6d21");

    private DamageProfile profile;
    private boolean bounced;
    public float grapple;
    public float prevGrapple;

    public WebShotEntity(EntityType<? extends WebShotEntity> type, Level level) {
        super(type, level);
        noCulling = true;
    }

    /**
     * @param side 0 for the right wrist, 1 for the left
     * @param life how long a patch stays
     */
    public static void shoot(LivingEntity user, Kind kind, @Nullable DamageProfile profile, int side, int life) {
        WebShotEntity web = new WebShotEntity(GadgetEntities.WEB_SHOT.get(), user.level());
        web.setOwner(user);
        web.profile = profile;
        web.entityData.set(KIND, kind.ordinal());
        web.entityData.set(SHOOTER, user.getId());
        web.entityData.set(LIFE, life);
        double yaw = Math.toRadians(user.getYRot());
        double f = (side == 0 ? 1 : -1) * 0.17;
        web.setPos(user.getX() - Math.cos(yaw) * f, user.getY() + user.getBbHeight() * 0.8 - 0.1,
                user.getZ() - Math.sin(yaw) * f);
        float stray = kind.stray * 8.0f;
        float pitch = user.getXRot() + (0.5f - user.getRandom().nextFloat()) * stray;
        float heading = user.getYRot() + (0.5f - user.getRandom().nextFloat()) * stray;
        web.shootFromRotation(user, pitch, heading, 0.0f, kind.speed, 0.0f);
        user.level().addFreshEntity(web);
    }

    public Kind kind() {
        return Kind.values()[entityData.get(KIND)];
    }

    public int life() {
        return entityData.get(LIFE);
    }

    @Nullable
    public Direction face() {
        int face = entityData.get(FACE);
        return face < 0 ? null : Direction.from3DDataValue(face);
    }

    @Nullable
    public LivingEntity hooked() {
        return level().getEntity(entityData.get(HOOKED)) instanceof LivingEntity living ? living : null;
    }

    public Vector3f offset() {
        return entityData.get(OFFSET);
    }

    @Override
    @Nullable
    public Entity getOwner() {
        return level().isClientSide ? level().getEntity(entityData.get(SHOOTER)) : super.getOwner();
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(KIND, 0);
        entityData.define(SHOOTER, -1);
        entityData.define(FACE, -1);
        entityData.define(HOOKED, -1);
        entityData.define(OFFSET, new Vector3f());
        entityData.define(LIFE, 120);
    }

    @Override
    public void tick() {
        super.tick();
        prevGrapple = grapple;
        LivingEntity hooked = hooked();
        if ((face() != null || hooked != null) && grapple < 1.0f) {
            grapple = Math.min(grapple + 0.5f, 1.0f);
        }
        if (!level().isClientSide && (tickCount > life() || entityData.get(HOOKED) >= 0 && (hooked == null || !hooked.isAlive()))) {
            discard();
            return;
        }
        if (hooked != null) {
            setPos(hooked.getX(), hooked.getY() + hooked.getBbHeight() / 2.0, hooked.getZ());
            if (!level().isClientSide) {
                slow(hooked, this);
            }
        } else if (face() == null) {
            fly();
        }
    }

    private void fly() {
        Vec3 motion = getDeltaMovement();
        HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (hit.getType() != HitResult.Type.MISS && (hit instanceof BlockHitResult || !level().isClientSide)) {
            onHit(hit);
            return;
        }
        setPos(getX() + motion.x, getY() + motion.y, getZ() + motion.z);
        updateRotation();
        setDeltaMovement(motion.scale(0.99).add(0.0, -0.02, 0.0));
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return entity != getOwner() && entity instanceof LivingEntity && super.canHitEntity(entity);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        if (!(hit.getEntity() instanceof LivingEntity target)) {
            return;
        }
        if (kind() == Kind.STICKY) {
            Vec3 at = target.getBoundingBox().inflate(0.3).clip(position(), position().add(getDeltaMovement()))
                    .orElse(position());
            Vec3 local = at.subtract(target.position()).yRot(target.yBodyRot * ((float) Math.PI / 180.0f));
            double height = Math.max(Math.min(local.y, target.getBbHeight() - 0.4), 0.0);
            Vec3 way = new Vec3(local.x, 0.0, local.z).normalize();
            entityData.set(OFFSET, new Vector3f((float) way.x, (float) height, (float) way.z));
            entityData.set(HOOKED, target.getId());
            tickCount = 0;
            setDeltaMovement(Vec3.ZERO);
            return;
        }
        // Original calculateDamage: a slowed patch hits less hard
        float scale = (float) Math.min(getDeltaMovement().length() / kind().speed / 0.96, 1.0);
        if (getOwner() instanceof LivingEntity owner && scale > 0.0f) {
            DamageSource source = new DamageSource(level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                    .getHolderOrThrow(ResourceKey.create(Registries.DAMAGE_TYPE,
                            new ResourceLocation("fiskheroes", "gadget"))), this, owner);
            if (CombatHelper.applyDamageProfile(owner, target, profile, 5.0f, scale, getDeltaMovement().normalize(),
                    0.0f, source)) {
                discard();
                return;
            }
        }
        setDeltaMovement(getDeltaMovement().scale(-0.1));
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        super.onHitBlock(hit);
        Direction face = hit.getDirection();
        Vec3 at = hit.getLocation();
        setPos(at.x + face.getStepX() * getBbWidth() / 2.0,
                at.y + (face.getStepY() < 0 ? -getBbHeight() : 0.0),
                at.z + face.getStepZ() * getBbWidth() / 2.0);
        if (kind() == Kind.RICOCHET && !bounced) {
            bounced = true;
            Vec3 m = getDeltaMovement();
            setDeltaMovement(m.x * (face.getStepX() != 0 ? -0.6 : 0.6), m.y * (face.getStepY() != 0 ? -0.6 : 0.6),
                    m.z * (face.getStepZ() != 0 ? -0.6 : 0.6));
            com.fiskmods.heroes.common.sound.FiskSoundEvents.play(this,
                    java.util.List.of("fiskheroes:entity.web.bounce"));
            return;
        }
        setDeltaMovement(Vec3.ZERO);
        if (!level().isClientSide) {
            entityData.set(FACE, face.get3DDataValue());
        }
    }

    /** Original {@code SHEntityData.webSlowness}: every patch round the legs slows the body more. */
    private static void slow(LivingEntity target, WebShotEntity changed) {
        AttributeInstance speed = target.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) {
            return;
        }
        int legs = target.level().getEntitiesOfClass(WebShotEntity.class, target.getBoundingBox().inflate(2.0),
                web -> !web.isRemoved() && web.hooked() == target && web.offset().y < 0.5f).size();
        speed.removeModifier(SLOWNESS);
        if (legs > 0) {
            speed.addTransientModifier(new AttributeModifier(SLOWNESS, "fiskheroes:web_slowness",
                    (1.0 / (1.0 + legs) - 1.0) / 1.25, AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        LivingEntity hooked = level().isClientSide ? null : hooked();
        super.remove(reason);
        if (hooked != null) {
            slow(hooked, this);
        }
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
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
