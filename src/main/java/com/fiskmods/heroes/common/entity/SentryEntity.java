package com.fiskmods.heroes.common.entity;

import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroRegistry;
import com.fiskmods.heroes.common.item.SuperheroArmorItem;
import com.fiskmods.heroes.common.projectile.EnergyProjectileEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Autonomous Iron Man armor sentry summon that guards its owner, tracks hostile mobs,
 * renders the owner's Iron Man suit armor, and fires golden repulsor blasts.
 */
public class SentryEntity extends PathfinderMob {
    public enum SentryBehaviorMode {
        GUARD_OWNER,
        AGGRESSIVE,
        PATROL,
        RETURN_TO_OWNER
    }

    private static final EquipmentSlot[] ARMOR_SLOTS = new EquipmentSlot[]{
            EquipmentSlot.HEAD,
            EquipmentSlot.CHEST,
            EquipmentSlot.LEGS,
            EquipmentSlot.FEET
    };

    private static final EntityDataAccessor<Optional<UUID>> DATA_OWNER_UUID =
            SynchedEntityData.defineId(SentryEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<String> DATA_HERO_ID =
            SynchedEntityData.defineId(SentryEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> DATA_BEHAVIOR_MODE =
            SynchedEntityData.defineId(SentryEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_PRIMARY_COLOR =
            SynchedEntityData.defineId(SentryEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACCENT_COLOR =
            SynchedEntityData.defineId(SentryEntity.class, EntityDataSerializers.INT);

    public SentryEntity(EntityType<? extends SentryEntity> type, Level level) {
        super(type, level);
    }

    public SentryEntity(Level level, @Nullable LivingEntity owner, String heroId) {
        this(EntitiesWorldModule.SENTRY.get(), level);
        if (owner != null) {
            setOwnerUuid(owner.getUUID());
            this.moveTo(owner.getX(), owner.getY(), owner.getZ(), owner.getYRot(), owner.getXRot());
        }
        setHeroId(heroId);
        equipHeroArmor(getHeroId());
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 60.0)
                .add(Attributes.MOVEMENT_SPEED, 0.35)
                .add(Attributes.ATTACK_DAMAGE, 8.0)
                .add(Attributes.ARMOR, 12.0)
                .add(Attributes.FOLLOW_RANGE, 48.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_OWNER_UUID, Optional.empty());
        this.entityData.define(DATA_HERO_ID, "fiskheroes:iron_man");
        this.entityData.define(DATA_BEHAVIOR_MODE, SentryBehaviorMode.GUARD_OWNER.ordinal());
        this.entityData.define(DATA_PRIMARY_COLOR, 0xB91C1C);
        this.entityData.define(DATA_ACCENT_COLOR, 0xFACC15);
    }

    private int maxLifetimeTicks = -1;

    public void setMaxLifetimeTicks(int ticks) {
        this.maxLifetimeTicks = ticks;
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide() && maxLifetimeTicks > 0 && this.tickCount >= maxLifetimeTicks) {
            this.discard();
        }
    }

    @Override
    protected net.minecraft.world.InteractionResult mobInteract(Player player, net.minecraft.world.InteractionHand hand) {
        if (!this.level().isClientSide() && maxLifetimeTicks < 0 && player.getUUID().equals(getOwnerUuid())) {
            // Re-enter the sentry armor on right-click
            for (EquipmentSlot slot : ARMOR_SLOTS) {
                ItemStack sentryPiece = this.getItemBySlot(slot);
                if (!sentryPiece.isEmpty() && player.getItemBySlot(slot).isEmpty()) {
                    player.setItemSlot(slot, sentryPiece.copy());
                }
            }
            this.discard();
            return net.minecraft.world.InteractionResult.CONSUME;
        }
        return super.mobInteract(player, hand);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new SentryRepulsorAttackGoal(this, 24, 28.0));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, true));
        this.goalSelector.addGoal(3, new FollowOwnerGoal(this, 1.1, 8.0, 2.5));
        this.goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.85));
        this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 10.0f));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this) {
            @Override
            public boolean canUse() {
                return super.canUse() && !isAlliedTo(SentryEntity.this.getLastHurtByMob());
            }
        });
        // Only target entities that attacked the owner or that the owner attacked
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, true, target -> {
            if (isAlliedTo(target) || target == getOwnerPlayer()) {
                return false;
            }
            Player owner = getOwnerPlayer();
            if (owner == null) {
                return false;
            }
            return target == owner.getLastHurtByMob() || target == owner.getLastHurtMob();
        }));
    }

    public void equipHeroArmor(@Nullable String heroId) {
        if (this.level().isClientSide()) {
            return;
        }
        String resolvedId = (heroId == null || heroId.isBlank()) ? "fiskheroes:iron_man" : heroId;
        ResourceLocation rl = ResourceLocation.tryParse(resolvedId);
        Hero hero = rl != null ? HeroRegistry.get(rl) : null;
        if (hero == null) {
            hero = HeroRegistry.get(new ResourceLocation("fiskheroes", "iron_man"));
        }
        if (hero == null) {
            return;
        }
        List<EquipmentSlot> required = hero.getRequiredSlots();
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            if (required.contains(slot)) {
                this.setItemSlot(slot, SuperheroArmorItem.createSuitPiece(hero, slot));
            } else {
                this.setItemSlot(slot, ItemStack.EMPTY);
            }
            this.setDropChance(slot, 0.0f);
        }
    }

    @Nullable
    public UUID getOwnerUuid() {
        return this.entityData.get(DATA_OWNER_UUID).orElse(null);
    }

    public void setOwnerUuid(@Nullable UUID uuid) {
        this.entityData.set(DATA_OWNER_UUID, Optional.ofNullable(uuid));
    }

    @Nullable
    public Player getOwnerPlayer() {
        UUID uuid = getOwnerUuid();
        return uuid != null ? this.level().getPlayerByUUID(uuid) : null;
    }

    public String getHeroId() {
        return this.entityData.get(DATA_HERO_ID);
    }

    public void setHeroId(@Nullable String heroId) {
        String resolved = (heroId == null || heroId.isBlank()) ? "fiskheroes:iron_man" : heroId;
        this.entityData.set(DATA_HERO_ID, resolved);
        if (!this.level().isClientSide()) {
            equipHeroArmor(resolved);
        }
    }

    public SentryBehaviorMode getBehaviorMode() {
        int idx = this.entityData.get(DATA_BEHAVIOR_MODE);
        SentryBehaviorMode[] values = SentryBehaviorMode.values();
        return (idx >= 0 && idx < values.length) ? values[idx] : SentryBehaviorMode.GUARD_OWNER;
    }

    public void setBehaviorMode(SentryBehaviorMode mode) {
        this.entityData.set(DATA_BEHAVIOR_MODE, mode.ordinal());
    }

    public int getPrimaryColor() {
        return this.entityData.get(DATA_PRIMARY_COLOR);
    }

    public void setPrimaryColor(int rgb) {
        this.entityData.set(DATA_PRIMARY_COLOR, rgb & 0xFFFFFF);
    }

    public int getAccentColor() {
        return this.entityData.get(DATA_ACCENT_COLOR);
    }

    public void setAccentColor(int rgb) {
        this.entityData.set(DATA_ACCENT_COLOR, rgb & 0xFFFFFF);
    }

    @Override
    public boolean isAlliedTo(@Nullable Entity entity) {
        if (entity == null) {
            return false;
        }
        UUID ownerUuid = getOwnerUuid();
        if (ownerUuid != null) {
            if (ownerUuid.equals(entity.getUUID())) {
                return true;
            }
            if (entity instanceof SentryEntity otherSentry && ownerUuid.equals(otherSentry.getOwnerUuid())) {
                return true;
            }
        }
        return super.isAlliedTo(entity);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        this.resetFallDistance();
        Vec3 motion = this.getDeltaMovement();
        if (!this.onGround() && motion.y < -0.18) {
            this.setDeltaMovement(motion.x, motion.y * 0.72, motion.z);
        }
    }

    public void fireRepulsorAt(LivingEntity target) {
        Vec3 origin = this.getEyePosition();
        Vec3 aim = target.getEyePosition().subtract(origin);
        if (aim.lengthSqr() < 1e-6) {
            return;
        }
        Vec3 dir = aim.normalize();
        EnergyProjectileEntity bolt = new EnergyProjectileEntity(this.level(), this, EnergyProjectileEntity.Kind.REPULSOR);
        bolt.setPos(origin.x + dir.x * 0.5, origin.y + dir.y * 0.5, origin.z + dir.z * 0.5);
        bolt.setColor(EnergyProjectileEntity.Kind.REPULSOR.defaultColor);
        bolt.setDamage(9.0f);
        bolt.setDeltaMovement(dir.scale(1.65));
        this.level().addFreshEntity(bolt);
        this.playSound(SoundEvents.BLAZE_SHOOT, 0.85f, 1.4f);
    }

    @Override
    public void addAdditionalSaveData(@Nonnull CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        UUID ownerUuid = getOwnerUuid();
        if (ownerUuid != null) {
            tag.putUUID("OwnerUUID", ownerUuid);
        }
        tag.putString("HeroId", getHeroId());
        tag.putString("BehaviorMode", getBehaviorMode().name());
        tag.putInt("PrimaryColor", getPrimaryColor());
        tag.putInt("AccentColor", getAccentColor());
    }

    @Override
    public void readAdditionalSaveData(@Nonnull CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("OwnerUUID")) {
            setOwnerUuid(tag.getUUID("OwnerUUID"));
        }
        if (tag.contains("HeroId")) {
            setHeroId(tag.getString("HeroId"));
        } else {
            equipHeroArmor(getHeroId());
        }
        if (tag.contains("BehaviorMode")) {
            try {
                setBehaviorMode(SentryBehaviorMode.valueOf(tag.getString("BehaviorMode")));
            } catch (IllegalArgumentException ignored) {
                setBehaviorMode(SentryBehaviorMode.GUARD_OWNER);
            }
        }
        if (tag.contains("PrimaryColor")) setPrimaryColor(tag.getInt("PrimaryColor"));
        if (tag.contains("AccentColor")) setAccentColor(tag.getInt("AccentColor"));
    }

    private static class SentryRepulsorAttackGoal extends Goal {
        private final SentryEntity sentry;
        private final int cooldownTicks;
        private final double maxRangeSq;
        private int timer = 0;

        SentryRepulsorAttackGoal(SentryEntity sentry, int cooldownTicks, double maxRange) {
            this.sentry = sentry;
            this.cooldownTicks = cooldownTicks;
            this.maxRangeSq = maxRange * maxRange;
            this.setFlags(EnumSet.of(Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = sentry.getTarget();
            return target != null && target.isAlive() && !sentry.isAlliedTo(target)
                    && sentry.distanceToSqr(target) <= maxRangeSq
                    && sentry.hasLineOfSight(target);
        }

        @Override
        public void tick() {
            LivingEntity target = sentry.getTarget();
            if (target == null) {
                return;
            }
            sentry.getLookControl().setLookAt(target, 30.0f, 30.0f);
            if (timer > 0) {
                timer--;
            } else {
                sentry.fireRepulsorAt(target);
                timer = cooldownTicks;
            }
        }
    }

    private static class FollowOwnerGoal extends Goal {
        private final SentryEntity sentry;
        private final double speed;
        private final double startDistanceSq;
        private final double stopDistanceSq;

        FollowOwnerGoal(SentryEntity sentry, double speed, double startDistance, double stopDistance) {
            this.sentry = sentry;
            this.speed = speed;
            this.startDistanceSq = startDistance * startDistance;
            this.stopDistanceSq = stopDistance * stopDistance;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (sentry.getBehaviorMode() == SentryBehaviorMode.PATROL || sentry.getTarget() != null) {
                return false;
            }
            Player owner = sentry.getOwnerPlayer();
            return owner != null && owner.isAlive() && sentry.distanceToSqr(owner) > startDistanceSq;
        }

        @Override
        public boolean canContinueToUse() {
            Player owner = sentry.getOwnerPlayer();
            return owner != null && owner.isAlive() && sentry.distanceToSqr(owner) > stopDistanceSq;
        }

        @Override
        public void tick() {
            Player owner = sentry.getOwnerPlayer();
            if (owner != null) {
                sentry.getNavigation().moveTo(owner, speed);
            }
        }
    }
}
