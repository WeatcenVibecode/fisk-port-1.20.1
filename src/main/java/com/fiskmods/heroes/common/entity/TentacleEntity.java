package com.fiskmods.heroes.common.entity;

import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.hero.DamageProfile;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hero.modifier.combat.CombatHelper;
import com.fiskmods.heroes.common.hero.modifier.combat.TentaclesModifier;
import com.fiskmods.heroes.common.network.ModNetwork;
import com.fiskmods.heroes.common.network.TentacleAnchorPacket;
import com.fiskmods.heroes.common.sound.FiskSoundEvents;
import com.fiskmods.heroes.common.sound.HeroSounds;
import com.fiskmods.heroes.common.sound.SoundTrigger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.IEntityAdditionalSpawnData;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.network.PacketDistributor;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * One mechanical arm of {@code fiskheroes:tentacles}: a port of the original {@code EntityTentacle}. The entity is the
 * claw; it has momentum, holds its idle position behind the wearer, grabs on to blocks while the wearer lifts itself,
 * lunges for jabs, strikes and grabs, and carries what it has grabbed.
 */
public class TentacleEntity extends Entity implements IEntityAdditionalSpawnData {
    public static final int STATE = 3;
    public static final int STATE_CHARGE = 1;
    public static final int STATE_LUNGE = 2;
    public static final int TYPE = 12;
    public static final int TYPE_GRAB = 4;
    public static final int TYPE_STRIKE = 8;

    private static final EntityDataAccessor<Byte> DATA_JABBING =
            SynchedEntityData.defineId(TentacleEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> DATA_HOOKED =
            SynchedEntityData.defineId(TentacleEntity.class, EntityDataSerializers.INT);

    private int casterId = -1;
    private LivingEntity casterEntity;
    private Vec3 idleOffset = Vec3.ZERO;
    private int[] zones = {0, 0, 0};
    private int index;
    private float reachRange = 8.0f;
    private float climbRange;
    private float climbTolerance;
    private int maxStrikeCharge = 20;
    private boolean breakGlass;
    private DamageProfile jabProfile;
    private DamageProfile strikeProfile;

    public Vec3 anchorDir = Vec3.ZERO;
    private Vec3 anchorPoint;
    private Direction anchorSide;
    private BlockPos anchorBlock = BlockPos.ZERO;
    private int anchorCooldown;
    private boolean anchorSet;
    private int seenHooked = -1;
    public int strikeCharge;
    private boolean strikeFinished;
    private Vec3 casterPrev = Vec3.ZERO;

    public float grabTimer;
    public float prevGrabTimer;
    public float strikeTimer;
    public float prevStrikeTimer;
    public float anchorTimer;
    public float prevAnchorTimer;

    public TentacleEntity(EntityType<? extends TentacleEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public TentacleEntity(LivingEntity caster, ModifierEntry entry, int index) {
        this(EntitiesWorldModule.TENTACLE.get(), caster.level());
        var config = entry.getConfig();
        var climbing = CombatHelper.getObject(config, "climbing");
        var strike = CombatHelper.getObject(config, "tentacleStrike");
        var positions = config.getAsJsonArray("tentacles");

        this.casterEntity = caster;
        this.casterId = caster.getId();
        this.index = index;
        var p = positions.get(index).getAsJsonArray();
        this.idleOffset = new Vec3(p.get(0).getAsDouble(), p.get(1).getAsDouble(), p.get(2).getAsDouble());
        if (climbing != null) {
            this.zones = zones(climbing, index);
            this.climbRange = (float) CombatHelper.getDouble(climbing, "range", 3.0);
            this.climbTolerance = (float) CombatHelper.getDouble(climbing, "tolerance", 4.0);
        }
        this.jabProfile = CombatHelper.getDamageProfile(config, "tentacle_jab");
        this.strikeProfile = strike == null ? null : CombatHelper.getDamageProfile(strike, "tentacle_strike");
        this.maxStrikeCharge = Math.max(1, strike == null ? 20 : CombatHelper.getInt(strike, "chargeTime", 20));
        this.reachRange = (float) CombatHelper.getDouble(config, "range", 8.0);
        this.breakGlass = CombatHelper.getBoolean(config, "canBreakGlass", true);
        Vec3 start = yawOffset(caster, idleOffset);
        moveTo(start.x, start.y, start.z, 0.0f, 0.0f);
    }

    /** Which way the arm prefers to reach for a hold, from {@code anchorPointZones}. */
    private static int[] zones(com.google.gson.JsonObject climbing, int index) {
        int[] out = {0, 0, 0};
        var all = climbing.getAsJsonArray("anchorPointZones");
        if (all == null || index >= all.size()) {
            return out;
        }
        for (var element : all.get(index).getAsJsonArray()) {
            switch (element.getAsString()) {
                case "RIGHT" -> out[0] = 1;
                case "LEFT" -> out[0] = -1;
                case "TOP" -> out[1] = 1;
                case "BOTTOM" -> out[1] = -1;
                case "FRONT" -> out[2] = 1;
                case "BACK" -> out[2] = -1;
                default -> {
                }
            }
        }
        return out;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_JABBING, (byte) 0);
        this.entityData.define(DATA_HOOKED, -1);
    }

    @Nullable
    public LivingEntity getCaster() {
        if (casterEntity == null && casterId >= 0 && level().getEntity(casterId) instanceof LivingEntity living) {
            casterEntity = living;
        }
        return casterEntity;
    }

    public int getIndex() {
        return index;
    }

    public int getJabbing() {
        return entityData.get(DATA_JABBING);
    }

    public boolean isGrabbing() {
        return (getJabbing() & TYPE) == TYPE_GRAB;
    }

    public boolean isStriking() {
        return (getJabbing() & TYPE) == TYPE_STRIKE;
    }

    public boolean isAvailable() {
        return anchorCooldown == 0 && getJabbing() == 0;
    }

    public boolean isAnchored() {
        return anchorPoint != null && anchorCooldown == 0;
    }

    @Nullable
    public Entity getHookedEntity() {
        int id = entityData.get(DATA_HOOKED);
        return id < 0 ? null : level().getEntity(id);
    }

    public boolean isHooked() {
        return entityData.get(DATA_HOOKED) >= 0;
    }

    /** Takes hold of an entity, or lets go with {@code null}. Server only. */
    public void hook(@Nullable Entity entity) {
        LivingEntity caster = getCaster();
        if (level().isClientSide || caster == null) {
            return;
        }
        IHeroData data = data(caster);
        if (entity != null) {
            for (TentacleEntity other : TentaclesModifier.tentacles(caster)) {
                if (other != this && other.entityData.get(DATA_HOOKED) == entity.getId()) {
                    other.entityData.set(DATA_HOOKED, -1);
                }
            }
            if (data != null) {
                float range = reachRange * scale(caster);
                data.set("fiskheroes:grab_distance", Math.max(caster.distanceTo(entity) - 2.0f, 0.0f) / range, true);
                data.set("fiskheroes:grab_id", entity.getId(), true);
            }
            setJabbing(TYPE_GRAB);
        } else {
            int held = entityData.get(DATA_HOOKED);
            boolean shared = TentaclesModifier.tentacles(caster).stream()
                    .anyMatch(t -> t != this && t.entityData.get(DATA_HOOKED) == held);
            if (data != null && !shared) {
                data.set("fiskheroes:grab_id", -1, true);
            }
            setJabbing(0);
        }
        entityData.set(DATA_HOOKED, entity != null ? entity.getId() : -1);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_HOOKED.equals(key) && level().isClientSide) {
            int hooked = entityData.get(DATA_HOOKED);
            if (hooked != seenHooked && tickCount > 0) {
                playClient(hooked >= 0 ? SoundTrigger.GRAB : SoundTrigger.RELEASE);
            }
            seenHooked = hooked;
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && !stillWorn()) {
            discard();
            return;
        }
        update();
        if (isRemoved()) {
            return;
        }
        if ((getJabbing() & STATE) == STATE_LUNGE) {
            lunge();
        }
        Vec3 motion = getDeltaMovement();
        setPos(position().add(motion));
        double drag = 0.99;
        if (isInWater()) {
            if (level().isClientSide) {
                for (int i = 0; i < 4; i++) {
                    level().addParticle(ParticleTypes.BUBBLE, getX() - motion.x * 0.25, getY() - motion.y * 0.25,
                            getZ() - motion.z * 0.25, motion.x, motion.y, motion.z);
                }
            }
            drag = 0.8;
        }
        setDeltaMovement(motion.scale(drag));
    }

    /** The arms vanish with their wearer, the suit or the deployed state. */
    private boolean stillWorn() {
        LivingEntity caster = casterEntity;
        if (caster == null || caster.isRemoved() || !caster.isAlive()) {
            return false;
        }
        if (caster.level() != level() || distanceToSqr(caster) > 4096.0) {
            TentaclesModifier.retract(caster);
            return false;
        }
        return TentaclesModifier.ids(caster).contains(getId());
    }

    /** The original {@code onEntityUpdate}: timers, anchoring and the pull towards the target position. */
    private void update() {
        prevGrabTimer = grabTimer;
        prevStrikeTimer = strikeTimer;
        prevAnchorTimer = anchorTimer;
        LivingEntity caster = getCaster();
        IHeroData data = caster == null ? null : data(caster);
        if (data == null) {
            return;
        }

        Entity hooked = getHookedEntity();
        if (!level().isClientSide && isHooked() && (hooked == null || !hooked.isAlive() || !canImpact(hooked)
                || distanceToSqr(hooked) > (reachRange + 32.0f) * (reachRange + 32.0f))) {
            hook(null);
            hooked = null;
        }

        if (anchorCooldown > 0 && --anchorCooldown == 0 && anchorSet) {
            if (level().isClientSide) {
                playClient(SoundTrigger.ANCHOR);
            }
            anchorSet = false;
        }

        Vec3 target = yawOffset(caster, idleOffset);
        boolean extended = !data.getBoolean(TentaclesModifier.KEY_RETRACTING);
        boolean lift = climbRange > 0.0f && data.getBoolean(TentaclesModifier.KEY_LIFT);
        int jab = getJabbing();

        if (extended && (lift && isAvailable() || hooked != null || (jab & TYPE) > 0)) {
            if (grabTimer < 1.0f) {
                grabTimer += 0.33333334f;
            }
        } else if (grabTimer > 0.0f) {
            grabTimer -= 0.33333334f;
        }
        if (extended && strikeCharge >= maxStrikeCharge) {
            if (strikeTimer < 1.0f) {
                strikeTimer += 0.33333334f;
            }
        } else if (strikeTimer > 0.0f) {
            strikeTimer -= 0.33333334f;
        }
        if (extended && lift && anchorPoint != null && isAvailable()) {
            if (anchorTimer < 1.0f) {
                anchorTimer += 0.2f;
            }
        } else if (anchorTimer > 0.0f) {
            anchorTimer -= 0.2f;
        }

        if (!isStriking()) {
            strikeCharge = 0;
        } else if ((jab & STATE) == STATE_CHARGE && ++strikeCharge == maxStrikeCharge && level().isClientSide) {
            playClient(SoundTrigger.STRIKE_CHARGED);
        }

        if (jab == 0 && lift) {
            if (!level().isClientSide) {
                updateAnchor(caster);
            }
            if (isAnchored()) {
                target = anchorPoint;
            }
        } else if (jab > 0) {
            anchorCooldown = 15;
            if (hooked != null) {
                target = holdingPoint(caster, hooked, getBbWidth());
                target = new Vec3(target.x, hooked.getY() + (hooked.getBbHeight() - getBbHeight()) / 2.0, target.z);
            } else {
                if (isStriking()) {
                    target = lookOffset(caster, new Vec3(0.5 * (idleOffset.x > 0.0 ? 1 : -1), 0.0, 0.5));
                }
                if (!level().isClientSide) {
                    setAnchorPoint(null, null, BlockPos.ZERO);
                    if ((jab & STATE) == STATE_LUNGE) {
                        double range = reachRange * scale(caster);
                        if (caster.getBoundingBox().getCenter().distanceToSqr(position()) > range * range) {
                            jab = setJabbing(0);
                        }
                    } else if (!isStriking() && target.distanceToSqr(position()) < 1.0) {
                        jab = setJabbing(STATE_LUNGE | jab & TYPE);
                    }
                }
            }
        }

        if ((jab & STATE) != STATE_LUNGE) {
            setDeltaMovement(getDeltaMovement().scale(0.4).add(target.subtract(position()).scale(0.2)));
        }
        if (anchorSide != null) {
            Vec3 into = Vec3.atLowerCornerOf(anchorSide.getNormal()).scale(-1.0);
            anchorDir = anchorDir.add(into.subtract(anchorDir).scale(0.2));
        }
        if (strikeFinished) {
            setJabbing(STATE_LUNGE | TYPE_STRIKE);
            strikeFinished = false;
        }
        grabTimer = clamp(grabTimer);
        strikeTimer = clamp(strikeTimer);
        anchorTimer = clamp(anchorTimer);
        casterPrev = caster.position();
    }

    private static float clamp(float f) {
        return Math.max(0.0f, Math.min(1.0f, f));
    }

    /** Looks for something to hold on to, ahead of the wearer's movement. */
    private void updateAnchor(LivingEntity caster) {
        if (anchorPoint != null && level().isEmptyBlock(anchorBlock)) {
            setAnchorPoint(null, null, BlockPos.ZERO);
        }
        Vec3 centre = caster.getBoundingBox().getCenter();
        Vec3 moved = casterPrev == Vec3.ZERO ? Vec3.ZERO : caster.position().subtract(casterPrev);
        Vec3 src = centre.add(moved.x * 6.0, moved.y * 3.0, moved.z * 6.0);
        double tolerance = climbTolerance * climbTolerance;
        if (anchorPoint == null || isAnchored() && anchorPoint.distanceToSqr(src) > tolerance
                && anchorPoint.distanceToSqr(centre) > tolerance) {
            BlockHitResult hit = findAnchorPoint(caster, src);
            if (hit != null) {
                setAnchorPoint(hit.getLocation(), hit.getDirection(), hit.getBlockPos());
            } else {
                setAnchorPoint(null, null, BlockPos.ZERO);
            }
        }
    }

    @Nullable
    private BlockHitResult findAnchorPoint(LivingEntity caster, Vec3 src) {
        List<BlockHitResult> hits = new ArrayList<>();
        BlockPos origin = BlockPos.containing(src);
        int r = (int) Math.floor(climbRange);
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-r, -r, -r), origin.offset(r, r, r))) {
            if (level().isEmptyBlock(pos)) {
                continue;
            }
            BlockHitResult hit = level().clip(new ClipContext(src, Vec3.atCenterOf(pos), ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, this));
            if (hit.getType() != HitResult.Type.MISS) {
                hits.add(hit);
            }
        }
        if (hits.isEmpty()) {
            return null;
        }
        Vec3 wanted = new Vec3(zones[0], zones[1], zones[2]).scale(climbRange)
                .yRot(-caster.getYRot() * (float) Math.PI / 180.0f).add(src);
        hits.sort(Comparator.comparingDouble(hit -> hit.getLocation().distanceToSqr(wanted)));
        // Mostly one of the holds closest to the wanted spot, now and then a worse one
        return hits.get((int) (random.nextInt(hits.size()) * random.nextFloat() * random.nextFloat() * random.nextFloat()));
    }

    public void setAnchorPoint(@Nullable Vec3 point, @Nullable Direction side, BlockPos block) {
        anchorBlock = block;
        if (side == anchorSide && Objects.equals(point, anchorPoint)) {
            return;
        }
        if (anchorPoint != null) {
            anchorCooldown = 3;
        }
        anchorPoint = point;
        anchorSide = side;
        anchorSet = point != null;
        if (!level().isClientSide) {
            ModNetwork.send(PacketDistributor.TRACKING_ENTITY.with(() -> this), new TentacleAnchorPacket(getId(), point, side));
        } else if (point == null || anchorCooldown == 0) {
            playClient(point == null ? SoundTrigger.UNANCHOR : SoundTrigger.ANCHOR);
        }
    }

    /** Flies towards what was aimed at: hits the first thing on the way. */
    private void lunge() {
        if (level().isClientSide) {
            return;
        }
        Vec3 from = position();
        Vec3 to = from.add(getDeltaMovement());
        BlockHitResult block = level().clip(new ClipContext(from, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, this));
        HitResult impact = block.getType() == HitResult.Type.MISS ? null : block;
        if (impact != null) {
            to = block.getLocation();
        }
        LivingEntity caster = getCaster();
        double grow = isGrabbing() ? 0.6 : 0.3;
        Entity hit = null;
        double closest = 0.0;
        AABB search = getBoundingBox().expandTowards(getDeltaMovement()).inflate(1.0);
        for (Entity candidate : level().getEntities(this, search, e -> e != caster && canImpact(e))) {
            var point = candidate.getBoundingBox().inflate(grow).clip(from, to);
            if (point.isPresent()) {
                double distance = from.distanceTo(point.get());
                if (hit == null || distance < closest) {
                    hit = candidate;
                    closest = distance;
                }
            }
        }
        if (hit != null) {
            impact = new EntityHitResult(hit);
        }
        if (impact != null) {
            onImpact(impact);
        }
    }

    public boolean canImpact(Entity entity) {
        if (entity instanceof TentacleEntity || entity.isSpectator()) {
            return false;
        }
        if (!isGrabbing()) {
            return entity.isPickable();
        }
        if (entity instanceof LivingEntity living) {
            IHeroData data = data(living);
            if (data != null && (data.getBoolean("fiskheroes:intangible") || data.getBoolean("fiskheroes:shadowform")
                    || data.getFloat("fiskheroes:scale") < 0.25f)) {
                return false;
            }
            return true;
        }
        if (entity instanceof AbstractArrow arrow) {
            return !inGround(arrow);
        }
        return entity instanceof ItemEntity || entity instanceof Projectile || entity.isPickable();
    }

    private static boolean inGround(AbstractArrow arrow) {
        Boolean stuck = ObfuscationReflectionHelper.getPrivateValue(AbstractArrow.class, arrow, "f_36703_");
        return Boolean.TRUE.equals(stuck);
    }

    private void onImpact(HitResult hit) {
        int type = getJabbing() & TYPE;
        LivingEntity caster = getCaster();
        if (hit instanceof BlockHitResult blockHit) {
            BlockPos pos = blockHit.getBlockPos();
            BlockState state = level().getBlockState(pos);
            boolean passable = state.getCollisionShape(level(), pos).isEmpty();
            boolean flight = true;
            if (type != TYPE_GRAB) {
                if (breakGlass && caster != null && CombatHelper.canGrief(caster) && CombatHelper.isGlassBlock(state)) {
                    level().destroyBlock(pos, true, caster);
                }
                state.getBlock().fallOn(level(), state, pos, this, 4.0f);
            } else if (caster instanceof ServerPlayer player) {
                // A grabbing arm presses what it reaches: buttons, levers, doors
                player.gameMode.useItemOn(player, level(), ItemStack.EMPTY, InteractionHand.MAIN_HAND, blockHit);
                setJabbing(0);
                flight = false;
            }
            if (flight && passable) {
                return;
            }
        }

        play(this, type == TYPE_STRIKE ? SoundTrigger.STRIKE_IMPACT
                : type == TYPE_GRAB ? SoundTrigger.GRAB_IMPACT : SoundTrigger.JAB_IMPACT);

        if (hit instanceof EntityHitResult entityHit) {
            Entity target = entityHit.getEntity();
            if (type == TYPE_GRAB) {
                hook(target);
                return;
            }
            DamageProfile profile = jabProfile;
            float multiplier = 1.0f;
            float fallback = 8.0f;
            if (type == TYPE_STRIKE) {
                multiplier = Math.min((float) strikeCharge / maxStrikeCharge, 1.0f);
                multiplier *= multiplier;
                profile = strikeProfile;
                fallback = 17.0f;
            }
            if (caster != null && target instanceof LivingEntity living) {
                CombatHelper.applyDamageProfile(caster, living, profile, fallback, multiplier,
                        getDeltaMovement().normalize(), 0.0f);
            } else if (caster != null) {
                float damage = profile != null ? (float) profile.getDamage() : fallback;
                target.hurt(CombatHelper.resolveDamageSource(caster, profile), damage * multiplier);
            }
        }
        setJabbing(0);
    }

    /** Starts a jab (0), grab or strike: the arm draws back first. */
    public void startJab(int type) {
        LivingEntity caster = getCaster();
        if (level().isClientSide || caster == null || getJabbing() != 0) {
            return;
        }
        if (type == TYPE_STRIKE && TentaclesModifier.tentacles(caster).stream().anyMatch(TentacleEntity::isStriking)) {
            return;
        }
        setJabbing(STATE_CHARGE | type);
    }

    public void finishStrike() {
        strikeFinished = true;
    }

    private int setJabbing(int value) {
        LivingEntity caster = getCaster();
        if ((value & STATE) == STATE_LUNGE && caster != null) {
            int type = value & TYPE;
            play(caster, type == TYPE_STRIKE ? SoundTrigger.STRIKE_START
                    : type == TYPE_GRAB ? SoundTrigger.GRAB_START : SoundTrigger.JAB_START);
            double speed = 2.0;
            double range = reachRange * scale(caster);
            Vec3 aim = aimPoint(caster, range);
            if (type == TYPE_STRIKE) {
                float charge = Math.min((float) strikeCharge / maxStrikeCharge, 1.0f);
                charge *= charge;
                if (!(charge > 0.3f)) {
                    return setJabbing(0);
                }
                speed = 1.5 + charge * 2.0;
            }
            setDeltaMovement(aim.subtract(position()).normalize().scale(speed));
            hasImpulse = true;
        }
        int result = value & (STATE | TYPE);
        entityData.set(DATA_JABBING, (byte) result);
        return result;
    }

    /** The entity or block the wearer looks at, otherwise the point at full reach. */
    private Vec3 aimPoint(LivingEntity caster, double range) {
        Vec3 eye = caster.getEyePosition();
        Vec3 look = caster.getLookAngle();
        Vec3 end = eye.add(look.scale(range));
        BlockHitResult block = level().clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, caster));
        if (block.getType() != HitResult.Type.MISS) {
            end = block.getLocation();
        }
        EntityHitResult entity = ProjectileUtil.getEntityHitResult(level(), caster, eye, end,
                caster.getBoundingBox().expandTowards(look.scale(range)).inflate(1.0),
                e -> !e.isSpectator() && e.isPickable() && !(e instanceof TentacleEntity));
        return entity != null ? entity.getEntity().getBoundingBox().inflate(0.3).clip(eye, end).orElse(end) : end;
    }

    /** Where a held entity is carried: just in front of it, as seen from the wearer. */
    public static Vec3 holdingPoint(LivingEntity caster, Entity held, float width) {
        Vec3 offset = new Vec3(0.0, 0.0, -(Math.min(held.getBbWidth(), held.getBbHeight()) + width) / 2.0)
                .xRot(-caster.getXRot() * (float) Math.PI / 180.0f)
                .yRot(-caster.getYRot() * (float) Math.PI / 180.0f);
        return offset.add(held.getX(), held.getY(), held.getZ());
    }

    /** An offset to the left, above the eyes and forward, turned with the wearer's head. */
    public static Vec3 yawOffset(LivingEntity caster, Vec3 offset) {
        return offset.yRot(-caster.getYRot() * (float) Math.PI / 180.0f).add(caster.getEyePosition());
    }

    private static Vec3 lookOffset(LivingEntity caster, Vec3 offset) {
        return offset.xRot(-caster.getXRot() * (float) Math.PI / 180.0f)
                .yRot(-caster.getYRot() * (float) Math.PI / 180.0f).add(caster.getEyePosition());
    }

    @Nullable
    private static IHeroData data(LivingEntity entity) {
        return HeroDataProvider.get(entity).orElse(null);
    }

    private static float scale(LivingEntity entity) {
        IHeroData data = data(entity);
        float scale = data == null ? 1.0f : data.getFloat("fiskheroes:scale");
        return scale > 0.0f ? scale : 1.0f;
    }

    private List<String> sounds(SoundTrigger trigger) {
        LivingEntity caster = getCaster();
        Hero hero = caster == null ? null : HeroHelper.getHero(caster);
        ModifierEntry entry = hero == null ? null : TentaclesModifier.entry(caster, hero);
        return entry == null ? List.of() : HeroSounds.modifier(hero, entry, trigger.name());
    }

    /** Server side: an action sound, at the arm or at its wearer. */
    private void play(Entity at, SoundTrigger trigger) {
        FiskSoundEvents.play(at, sounds(trigger));
    }

    /** Client side: a sound the client notices itself. */
    private void playClient(SoundTrigger trigger) {
        List<String> ids = sounds(trigger);
        DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () ->
                ids.forEach(id -> com.fiskmods.heroes.client.sound.ClientSounds.play(this, id, false)));
    }

    @Override
    public boolean isPickable() {
        return !isRemoved() && getJabbing() > 0;
    }

    @Override
    public boolean hurt(@Nonnull DamageSource source, float amount) {
        LivingEntity caster = getCaster();
        if (source.getEntity() == null || caster == null || source.getEntity() == caster || !isPickable()) {
            return false;
        }
        if (isHooked()) {
            hook(null);
        }
        setJabbing(0);
        return caster.hurt(source, amount / 2.0f);
    }

    @Override
    public void remove(RemovalReason reason) {
        LivingEntity caster = getCaster();
        if (!level().isClientSide && caster != null && isHooked()) {
            IHeroData data = data(caster);
            if (data != null && data.getInt("fiskheroes:grab_id") == entityData.get(DATA_HOOKED)) {
                data.set("fiskheroes:grab_id", -1, true);
            }
        }
        super.remove(reason);
    }

    @Override
    public boolean displayFireAnimation() {
        return false;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(@Nonnull CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(@Nonnull CompoundTag tag) {
    }

    @Override
    public void writeSpawnData(FriendlyByteBuf buf) {
        buf.writeInt(casterId);
        buf.writeDouble(idleOffset.x);
        buf.writeDouble(idleOffset.y);
        buf.writeDouble(idleOffset.z);
        buf.writeByte(index);
        buf.writeFloat(reachRange);
        buf.writeFloat(climbRange);
        buf.writeShort(maxStrikeCharge);
        TentacleAnchorPacket.writeAnchor(buf, anchorPoint, anchorSide);
    }

    @Override
    public void readSpawnData(FriendlyByteBuf buf) {
        casterId = buf.readInt();
        idleOffset = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
        index = buf.readByte();
        reachRange = buf.readFloat();
        climbRange = buf.readFloat();
        maxStrikeCharge = buf.readShort();
        if (buf.readBoolean()) {
            anchorPoint = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
            anchorSide = Direction.from3DDataValue(buf.readByte());
            anchorSet = true;
        }
    }

    @Nonnull
    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
