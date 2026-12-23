package com.fiskmods.heroes.common.entity;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.HeroRegistry;
import com.fiskmods.heroes.common.hero.modifier.combat.SentryModeModifier;
import com.fiskmods.heroes.common.item.SuperheroArmorItem;
import com.fiskmods.heroes.common.network.ModNetwork;
import com.fiskmods.heroes.common.network.SyncHeroDataPacket;
import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.modifier.combat.RepulsorBlastModifier;
import com.google.gson.JsonObject;
import net.minecraft.sounds.SoundEvent;
import com.fiskmods.heroes.common.web.WebSwing;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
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
import net.minecraft.world.phys.AABB;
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

    /** The wearer's own suit, standing where they stepped out of it (original {@code EntityIronMan}). */
    private static final EntityDataAccessor<Boolean> DATA_WORN_SUIT =
            SynchedEntityData.defineId(SentryEntity.class, EntityDataSerializers.BOOLEAN);
    /** Ticks until a freshly left suit closes behind its wearer. */
    private int exitTimer;
    private boolean flying;
    /** Sneak clicked off the ground: it floats a step up, without the flight pose, flames or sounds. */
    private boolean lifted;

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
        this.entityData.define(DATA_WORN_SUIT, false);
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
        if (!this.level().isClientSide() && isWornSuit() && this.isAlive()) {
            tickWornSuit();
        }
    }

    /** The player steps out: the worn armor moves to a sentry that stands in their place, fully open. */
    public static SentryEntity leaveSuit(ServerPlayer player) {
        SentryEntity sentry = new SentryEntity(EntitiesWorldModule.SENTRY.get(), player.level());
        sentry.moveTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
        sentry.setYBodyRot(player.yBodyRot);
        sentry.setYHeadRot(player.yHeadRot);
        sentry.setDeltaMovement(player.getDeltaMovement());
        sentry.setOwnerUuid(player.getUUID());

        Hero hero = HeroHelper.getHero(player);
        boolean airborne = !player.onGround() || HeroDataProvider.get(player)
                .map(d -> d.getBoolean("fiskheroes:flying") || d.getBoolean("fiskheroes:hovering")).orElse(false);
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            sentry.setItemSlot(slot, player.getItemBySlot(slot));
            sentry.setDropChance(slot, 0.0f);
            player.setItemSlot(slot, ItemStack.EMPTY);
        }
        if (hero != null) {
            sentry.entityData.set(DATA_HERO_ID, hero.getId().toString());
        }
        sentry.becomeWornSuit(airborne);
        player.level().addFreshEntity(sentry);

        // Pushed a quarter block backwards, out of the open shell
        double yaw = Math.toRadians(player.yBodyRot);
        player.setDeltaMovement(Math.sin(yaw) * 0.25, 0.0, -Math.cos(yaw) * 0.25);
        player.hurtMarked = true;
        return sentry;
    }

    private void becomeWornSuit(boolean airborne) {
        this.entityData.set(DATA_WORN_SUIT, true);
        this.exitTimer = 4;
        this.flying = airborne;
        this.setNoGravity(airborne);
        this.setPersistenceRequired();
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20.0);
        this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.275);
        this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(1.0);
        this.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
        this.setHealth(20.0f);
        HeroDataProvider.get(this).ifPresent(data -> {
            data.set(SentryModeModifier.DATA_SUIT_OPEN, true, true);
            data.set(SentryModeModifier.DATA_SUIT_OPEN_TIMER, SentryModeModifier.OPEN_TICKS, true);
        });
    }

    public boolean isWornSuit() {
        return this.entityData.get(DATA_WORN_SUIT);
    }

    public boolean isSuitOpen() {
        return isWornSuit() && HeroDataProvider.get(this).map(d -> d.getBoolean(SentryModeModifier.DATA_SUIT_OPEN)).orElse(false);
    }

    private void tickWornSuit() {
        IHeroData data = HeroDataProvider.get(this).orElse(null);
        if (data == null) {
            return;
        }
        SentryModeModifier.tickSuitOpen(this, data);
        if (this.exitTimer > 0 && --this.exitTimer == 0) {
            data.set(SentryModeModifier.DATA_SUIT_OPEN, false, true);
        }

        Player owner = getOwnerPlayer();
        boolean open = data.getBoolean(SentryModeModifier.DATA_SUIT_OPEN);
        if (open) {
            this.getNavigation().stop();
            this.setTarget(null);
            if (owner != null) {
                // Turned the same way as the owner, so that they can walk in from behind
                this.setYRot(owner.yBodyRot);
                this.setYBodyRot(owner.yBodyRot);
                this.setYHeadRot(owner.yBodyRot);
                if (this.exitTimer == 0 && owner.isAlive() && surrounds(owner)) {
                    suitUp(owner);
                    return;
                }
                if (this.flying) {
                    double near = Mth.clamp(2.0 - this.distanceTo(owner) * 0.75, 0.0, 1.0);
                    Vec3 motion = this.getDeltaMovement();
                    this.setDeltaMovement(motion.x, motion.y * (1.0 - near), motion.z);
                }
            }
        }
        if (this.flying && this.onGround()) {
            this.flying = false;
        }
        if (this.lifted) {
            // The push dies away after about a block
            Vec3 motion = this.getDeltaMovement();
            this.setDeltaMovement(motion.x, motion.y * 0.8, motion.z);
        }
        this.setNoGravity(this.flying || this.lifted);
        data.set("fiskheroes:hovering", this.flying, true);
        if (data.isDirty()) {
            ModNetwork.sendToTrackingAndSelf(this, new SyncHeroDataPacket(getId(), data.popDirtyTag()));
        }
    }

    /** Original {@code FiskMath.containsAABB}: the owner stands completely inside the slightly enlarged shell. */
    private boolean surrounds(Player owner) {
        AABB shell = this.getBoundingBox().inflate(0.25);
        AABB box = owner.getBoundingBox();
        return box.minX > shell.minX && box.minY > shell.minY && box.minZ > shell.minZ
                && box.maxX < shell.maxX && box.maxY < shell.maxY && box.maxZ < shell.maxZ;
    }

    private void suitUp(Player owner) {
        WebSwing.playModifierSound(this, "sentry_mode", "ENTER");
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack piece = this.getItemBySlot(slot);
            if (piece.isEmpty()) {
                continue;
            }
            ItemStack worn = owner.getItemBySlot(slot);
            if (!worn.isEmpty() && !owner.getInventory().add(worn)) {
                owner.drop(worn, false);
            }
            owner.setItemSlot(slot, piece);
            this.setItemSlot(slot, ItemStack.EMPTY);
        }
        HeroDataProvider.get(owner).ifPresent(data -> {
            // Above the opening time: the suit is seen closing around the wearer
            data.set(SentryModeModifier.DATA_SUIT_OPEN, false, true);
            data.set(SentryModeModifier.DATA_SUIT_OPEN_TIMER, 7, true);
            data.set("fiskheroes:mask_open", false, true);
            data.set("fiskheroes:mask_open_timer", 0.0f, true);
            data.set("fiskheroes:mask_open_timer2", 0.0f, true);
        });
        this.discard();
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || isSuitOpen();
    }

    /** An open suit does not shove its own wearer away. */
    @Override
    public void push(Entity entity) {
        if (isSuitOpen() && entity.getUUID().equals(getOwnerUuid())) {
            return;
        }
        super.push(entity);
    }

    @Override
    protected void doPush(Entity entity) {
        if (isSuitOpen() && entity.getUUID().equals(getOwnerUuid())) {
            return;
        }
        super.doPush(entity);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!isWornSuit()) {
            return super.hurt(source, amount);
        }
        if (source.is(DamageTypes.MAGIC) || source.is(DamageTypes.STARVE) || source.is(DamageTypes.CACTUS)
                || source.is(DamageTypes.DROWN) || source.is(DamageTypeTags.IS_FALL)) {
            return false;
        }
        boolean hurt = super.hurt(source, amount);
        if (hurt && !this.level().isClientSide()) {
            // The armor wears down like a player's; a broken piece is the end of the sentry
            int wear = (int) Math.max(amount / 4.0f, 1.0f);
            for (EquipmentSlot slot : ARMOR_SLOTS) {
                ItemStack stack = this.getItemBySlot(slot);
                if (!stack.isEmpty() && stack.isDamageableItem()) {
                    stack.hurtAndBreak(wear, this, e -> e.broadcastBreakEvent(slot));
                    if (stack.isEmpty()) {
                        this.setHealth(0.0f);
                        this.die(source);
                        break;
                    }
                }
            }
        }
        return hurt;
    }

    @Override
    protected net.minecraft.world.InteractionResult mobInteract(Player player, net.minecraft.world.InteractionHand hand) {
        if (isWornSuit() && player.getUUID().equals(getOwnerUuid())) {
            if (!this.level().isClientSide()) {
                if (player.isShiftKeyDown()) {
                    // Sneak: float a little above the ground, or come down again
                    if (this.lifted || this.flying) {
                        this.lifted = false;
                        this.flying = false;
                    } else if (this.onGround()) {
                        this.lifted = true;
                        this.setDeltaMovement(this.getDeltaMovement().add(0.0, 0.2, 0.0));
                        this.setOnGround(false);
                    }
                    this.setNoGravity(this.flying || this.lifted);
                } else {
                    HeroDataProvider.get(this).ifPresent(data -> {
                        int timer = data.getInt(SentryModeModifier.DATA_SUIT_OPEN_TIMER);
                        if (timer == 0 || timer == SentryModeModifier.OPEN_TICKS) {
                            data.set(SentryModeModifier.DATA_SUIT_OPEN, !data.getBoolean(SentryModeModifier.DATA_SUIT_OPEN), true);
                        }
                    });
                }
            }
            return net.minecraft.world.InteractionResult.sidedSuccess(this.level().isClientSide());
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
        // Original EntityIronMan fires the suit's own repulsor blast
        Hero hero = HeroHelper.getHero(this);
        ModifierEntry entry = hero == null ? null : HeroDataProvider.get(this)
                .map(data -> HeroHelper.getActiveModifiers(hero, HeroHelper.createProxy(this, data)).stream()
                        .filter(m -> "repulsor_blast".equals(m.getBaseId().getPath())).findFirst().orElse(null))
                .orElse(null);
        RepulsorBlastModifier.shoot(this, entry == null ? new JsonObject() : entry.getConfig(), aim.normalize());
        this.playSound(SoundEvent.createVariableRangeEvent(new ResourceLocation("fiskheroes", "modifier.repulsor.blast")),
                1.0f, 1.0f);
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
        tag.putBoolean("WornSuit", isWornSuit());
        tag.putBoolean("SuitFlying", this.flying);
        tag.putBoolean("SuitLifted", this.lifted);
    }

    @Override
    public void readAdditionalSaveData(@Nonnull CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("OwnerUUID")) {
            setOwnerUuid(tag.getUUID("OwnerUUID"));
        }
        this.entityData.set(DATA_WORN_SUIT, tag.getBoolean("WornSuit"));
        this.flying = tag.getBoolean("SuitFlying");
        this.lifted = tag.getBoolean("SuitLifted");
        if (isWornSuit()) {
            // The wearer's own armor was loaded with the mob: never replace it with a fresh suit
            this.entityData.set(DATA_HERO_ID, tag.getString("HeroId"));
        } else if (tag.contains("HeroId")) {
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

    /** A free spot on the edge of the five blocks square around the owner. */
    private void teleportBeside(Player owner) {
        int x = Mth.floor(owner.getX()) - 2;
        int z = Mth.floor(owner.getZ()) - 2;
        int y = Mth.floor(owner.getBoundingBox().minY);
        for (int i = 0; i <= 4; i++) {
            for (int j = 0; j <= 4; j++) {
                if (i >= 1 && j >= 1 && i <= 3 && j <= 3) {
                    continue;
                }
                var floor = new net.minecraft.core.BlockPos(x + i, y - 1, z + j);
                if (level().getBlockState(floor).isFaceSturdy(level(), floor, net.minecraft.core.Direction.UP)
                        && !level().getBlockState(floor.above()).isSuffocating(level(), floor.above())
                        && !level().getBlockState(floor.above(2)).isSuffocating(level(), floor.above(2))) {
                    moveTo(x + i + 0.5, y, z + j + 0.5, getYRot(), getXRot());
                    getNavigation().stop();
                    return;
                }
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
            if (owner != null && !sentry.isSuitOpen()) {
                // Original EntityAIFollowOwner2: with no way there and twelve blocks behind, it appears beside its owner
                double behind = sentry.distanceToSqr(owner);
                if ((!sentry.getNavigation().moveTo(owner, speed) || behind >= 24.0 * 24.0) && behind >= 144.0) {
                    sentry.teleportBeside(owner);
                }
            }
        }
    }
}
