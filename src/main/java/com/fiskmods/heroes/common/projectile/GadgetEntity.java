package com.fiskmods.heroes.common.projectile;

import com.fiskmods.heroes.common.hero.DamageProfile;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.modifier.combat.CombatHelper;
import com.google.gson.JsonObject;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;

/**
 * A thrown gadget (original {@code EntityBatarang, EntityThrowingStar, EntityGrenade, EntityFreezeGrenade,
 * EntitySmokePellet}).
 */
public class GadgetEntity extends Projectile {
    private static final EntityDataAccessor<Integer> TYPE =
            SynchedEntityData.defineId(GadgetEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> STUCK =
            SynchedEntityData.defineId(GadgetEntity.class, EntityDataSerializers.BOOLEAN);

    @Nullable private DamageProfile profile;
    private boolean instant;
    private boolean affectsUser = true;
    private int fuse = 50;
    private float radius = 8.0f;
    private int stuckTicks;

    /** Client: the blade's roll and the grenade's tumble. */
    public float spin;
    public float prevSpin;
    public float spinX;
    public float prevSpinX;
    public float spinY;
    public float prevSpinY;
    private float bounceAngle;

    public GadgetEntity(EntityType<? extends GadgetEntity> type, Level level) {
        super(type, level);
    }

    public static GadgetEntity throwFrom(LivingEntity thrower, GadgetType type, @Nullable DamageProfile profile,
                                         JsonObject config) {
        GadgetEntity gadget = new GadgetEntity(GadgetEntities.GADGET.get(), thrower.level());
        gadget.entityData.set(TYPE, type.ordinal());
        gadget.setOwner(thrower);
        gadget.profile = profile;
        gadget.instant = config.has("isInstant") && config.get("isInstant").getAsBoolean();
        gadget.affectsUser = !config.has("affectsUser") || config.get("affectsUser").getAsBoolean();
        gadget.fuse = CombatHelper.getInt(config, "fuseTime", 50);
        gadget.radius = CombatHelper.getFloat(config, "radius", 8.0f);
        float yaw = thrower.getYRot() * ((float) Math.PI / 180.0f);
        gadget.moveTo(thrower.getX() - Math.cos(yaw) * 0.16, thrower.getEyeY() - 0.1,
                thrower.getZ() - Math.sin(yaw) * 0.16, thrower.getYRot(), thrower.getXRot());
        Vec3 look = thrower.getLookAngle();
        gadget.shoot(look.x, look.y, look.z, type.speed, 1.0f);
        thrower.level().addFreshEntity(gadget);
        return gadget;
    }

    public GadgetType gadget() {
        return GadgetType.values()[entityData.get(TYPE)];
    }

    @Override
    public void tick() {
        super.tick();
        GadgetType type = gadget();
        prevSpin = spin;
        prevSpinX = spinX;
        prevSpinY = spinY;
        if (spin == 0.0f) {
            spin = prevSpin = random.nextFloat() * 100.0f;
        }
        if (entityData.get(STUCK)) {
            // Original EntityProjectile: a blade stays in the block for its lifespan
            if (!level().isClientSide() && ++stuckTicks >= 100) {
                discard();
            }
            return;
        }
        Vec3 motion = getDeltaMovement();
        double speed = motion.length();
        if (level().isClientSide()) {
            spin += (float) speed;
            spinX -= Math.cos(bounceAngle) * speed;
            spinY -= Math.sin(bounceAngle) * speed;
        }

        HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (hit.getType() != HitResult.Type.MISS
                && !net.minecraftforge.event.ForgeEventFactory.onProjectileImpact(this, hit)) {
            impact(type, hit);
            if (isRemoved() || entityData.get(STUCK)) {
                return;
            }
        }
        motion = getDeltaMovement();
        setPos(getX() + motion.x, getY() + motion.y, getZ() + motion.z);
        if (motion.lengthSqr() > 1.0e-3) {
            updateRotation();
        }
        double drag = isInWater() ? 0.8 : 0.99;
        setDeltaMovement(motion.x * drag, motion.y * drag - type.gravity, motion.z * drag);

        if (!level().isClientSide()) {
            if (type == GadgetType.GRENADE && tickCount > fuse) {
                explode();
            } else if (tickCount > 1200) {
                discard();
            }
        }
    }

    private void impact(GadgetType type, HitResult hit) {
        boolean server = !level().isClientSide();
        switch (type) {
            case BATARANG, THROWING_STAR -> {
                if (hit instanceof BlockHitResult block) {
                    Vec3 back = getDeltaMovement().normalize().scale(0.05);
                    setPos(block.getLocation().subtract(back));
                    setDeltaMovement(Vec3.ZERO);
                    if (server) {
                        entityData.set(STUCK, true);
                    }
                } else if (server && hit instanceof EntityHitResult target) {
                    hitWithBlade(type, target.getEntity());
                }
            }
            case GRENADE -> {
                if (hit instanceof EntityHitResult target) {
                    setPos(target.getLocation());
                }
                if (instant) {
                    if (server) {
                        explode();
                    }
                } else {
                    bounce(hit);
                }
            }
            case FREEZE_GRENADE -> {
                if (server) {
                    setPos(hit.getLocation());
                    freeze();
                }
            }
            case SMOKE_PELLET -> {
                if (server) {
                    setPos(hit.getLocation());
                    smoke();
                }
            }
        }
    }

    private void hitWithBlade(GadgetType type, Entity target) {
        // Original calculateDamage: slower blades hurt less
        float scale = (float) Math.min(getDeltaMovement().length() / type.speed / 0.96f, 1.0);
        boolean hurt = false;
        if (getOwner() instanceof LivingEntity owner && target instanceof LivingEntity living && scale > 0.0f) {
            DamageSource source = new DamageSource(level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                    .getHolderOrThrow(ResourceKey.create(Registries.DAMAGE_TYPE,
                            new ResourceLocation("fiskheroes", "gadget"))), this, owner);
            hurt = CombatHelper.applyDamageProfile(owner, living, profile, 8.0f, scale,
                    getDeltaMovement().normalize(), 0.0f, source);
        }
        if (hurt) {
            playSound(SoundEvents.ARROW_HIT, 1.0f, 1.2f / (random.nextFloat() * 0.2f + 0.9f));
            discard();
        } else {
            setDeltaMovement(getDeltaMovement().scale(-0.1));
        }
    }

    /** Original {@code EntityGrenade.onImpact}: keeps 0.3 of its speed, reflected off the face hit. */
    private void bounce(HitResult hit) {
        Vec3 m = getDeltaMovement();
        double velocity = m.length();
        if (velocity <= 0.1) {
            setDeltaMovement(Vec3.ZERO);
        } else if (hit instanceof BlockHitResult block) {
            Direction face = block.getDirection();
            setDeltaMovement(m.x * (face.getStepX() == 0 ? 0.3 : -0.3), m.y * (face.getStepY() == 0 ? 0.3 : -0.3),
                    m.z * (face.getStepZ() == 0 ? 0.3 : -0.3));
            bounceAngle += (float) velocity * random.nextFloat() + 1.0f;
        }
    }

    /** Original {@code GrenadeExplosion}: damage and push fall off with distance and cover; blocks are untouched. */
    private void explode() {
        LivingEntity owner = getOwner() instanceof LivingEntity living ? living : null;
        Vec3 at = position();
        for (LivingEntity target : level().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius + 1),
                e -> e.isAlive() && (affectsUser || e != owner))) {
            double dist = Math.sqrt(target.distanceToSqr(at)) / radius;
            if (dist > 1.0) {
                continue;
            }
            float strength = (float) ((1.0 - dist) * Explosion.getSeenPercent(at, target));
            Vec3 away = target.getEyePosition().subtract(at).normalize();
            if (owner != null && strength > 0.0f) {
                CombatHelper.applyDamageProfile(owner, target, profile, 30.0f, strength, away, 0.0f,
                        level().damageSources().explosion(this, owner));
            }
            target.setDeltaMovement(target.getDeltaMovement().add(away.scale(strength)));
            target.hurtMarked = true;
        }
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE, getSoundSource(), 4.0f,
                (1.0f + (random.nextFloat() - random.nextFloat()) * 0.2f) * 0.7f);
        if (level() instanceof ServerLevel server) {
            server.sendParticles(radius >= 4.0f ? ParticleTypes.EXPLOSION_EMITTER : ParticleTypes.EXPLOSION,
                    getX(), getY(), getZ(), 1, 0.0, 0.0, 0.0, 0.0);
        }
        discard();
    }

    private void freeze() {
        LivingEntity owner = getOwner() instanceof LivingEntity living ? living : null;
        Vec3 at = position();
        float reach = 6.0f;
        for (LivingEntity target : level().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(reach),
                e -> e.isAlive() && e != owner)) {
            double dist = Math.sqrt(target.distanceToSqr(at)) / reach;
            if (dist > 1.0) {
                continue;
            }
            float strength = (float) ((1.0 - dist) * Explosion.getSeenPercent(at, target));
            if (owner != null && strength > 0.0f) {
                CombatHelper.applyDamageProfile(owner, target, profile, 16.0f, strength,
                        target.position().subtract(at).normalize(), 0.0f,
                        level().damageSources().explosion(this, owner));
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 120, 3));
                target.setTicksFrozen(180);
            }
        }
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_BREAK, getSoundSource(), 4.0f, 0.7f);
        if (level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.EXPLOSION, getX(), getY(), getZ(), 1, 0.0, 0.0, 0.0, 0.0);
            server.sendParticles(ParticleTypes.SNOWFLAKE, getX(), getY(), getZ(), 150, 1.0, 1.0, 1.0, 0.2);
        }
        discard();
    }

    /** Original {@code SmokeExplosion}: hides suit wearers inside it behind a cloud of thick smoke. */
    private void smoke() {
        smoke(this);
        discard();
    }

    /** Shared with the smoke arrow (original {@code SmokeExplosion.execute}). */
    public static void smoke(net.minecraft.world.entity.Entity source) {
        float r = 2.5f;
        Level level = source.level();
        Vec3 at = source.position();
        var random = level.random;
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class,
                new AABB(at, at).inflate(r, r / 2.0, r))) {
            double dy = (target.getY() + target.getBbHeight() / 2.0 - source.getY()) * 2.0;
            double dist = Math.sqrt(Math.pow(target.getX() - source.getX(), 2) + dy * dy
                    + Math.pow(target.getZ() - source.getZ(), 2)) / r;
            if (dist <= 1.0 && HeroHelper.getHero(target) != null) {
                // The port has no STEALTH status: vanilla invisibility stands in for it
                target.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY,
                        (int) Math.ceil(100.0 + dist * 60.0), 0, false, false));
            }
        }
        com.fiskmods.heroes.common.sound.FiskSoundEvents.play(source,
                java.util.List.of("fiskheroes:entity.smokebomb.fizz"));
        if (level instanceof ServerLevel server) {
            for (int i = 0; i < 300; i++) {
                Vec3 v = new Vec3(random.nextFloat() * 2 - 1, random.nextFloat() * 2 - 1, random.nextFloat() * 2 - 1)
                        .normalize();
                server.sendParticles(GadgetEntities.THICK_SMOKE.get(), source.getX(), source.getY(), source.getZ(), 0, v.x, v.y * 0.5, v.z, 0.3);
            }
        }
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(TYPE, 0);
        entityData.define(STUCK, false);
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
