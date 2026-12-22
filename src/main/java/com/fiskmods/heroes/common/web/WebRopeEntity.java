package com.fiskmods.heroes.common.web;

import com.fiskmods.heroes.common.data.IHeroData;
import com.fiskmods.heroes.common.entity.EntitiesWorldModule;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroAttribute;
import com.fiskmods.heroes.common.hero.ModifierEntry;
import com.fiskmods.heroes.common.hook.MixinHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.IEntityAdditionalSpawnData;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;

/**
 * Port of 1.7.10's {@code EntityWebRope}: the web line shot by web swinging and web zip.
 *
 * <p>The flight and the latch are simulated by the server. The pull on the wearer runs where the wearer is
 * authoritative: on the local client for players (1.20.1 movement is client-side), on the server for mobs.</p>
 */
public class WebRopeEntity extends Projectile implements IEntityAdditionalSpawnData {
    /** Which arm shot the rope; decides the swing animations and where the line leaves the hand. */
    public enum Arm {
        DEFAULT, RIGHT, LEFT
    }

    private static final EntityDataAccessor<Byte> FLAGS = SynchedEntityData.defineId(WebRopeEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Float> LENGTH = SynchedEntityData.defineId(WebRopeEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> HOOKED = SynchedEntityData.defineId(WebRopeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> BLOCK_SIDE = SynchedEntityData.defineId(WebRopeEntity.class, EntityDataSerializers.BYTE);

    private static final int FLAG_DISCONNECTED = 1;
    private static final int FLAG_CUT = 2;
    private static final int FLAG_IN_GROUND = 4;
    private static final float VELOCITY = 12.0f;
    private static final double GRAVITY = 0.01;
    private static final int LIFESPAN = 6000;

    private Arm arm = Arm.DEFAULT;
    public boolean pullWeb;
    private float pullRange;
    private float targetLength = -1.0f;
    private Vec3 prevShooterPos;
    private int pullTicks;
    private int rappelDirection;
    private int ticksDetached;
    private BlockPos inTile;
    private BlockState inState;
    public float tension = 1.0f;
    public float prevTension = 1.0f;
    public float grappleTimer;
    public float prevGrappleTimer;
    /** The free end of a detached rope (where the hand used to be), which falls until the rope disappears. */
    public double endX;
    public double endY;
    public double endZ;
    public double prevEndX;
    public double prevEndY;
    public double prevEndZ;
    private Vec3 endMotion = Vec3.ZERO;
    private Vec3 endProxy = Vec3.ZERO;

    public WebRopeEntity(EntityType<? extends WebRopeEntity> type, Level level) {
        super(type, level);
        this.noCulling = true;
    }

    public WebRopeEntity(Level level, LivingEntity shooter, Arm arm, boolean pull, float range) {
        this(EntitiesWorldModule.WEB_ROPE.get(), level);
        setOwner(shooter);
        this.arm = arm;
        this.pullWeb = pull;
        this.pullRange = range;
        float yaw = shooter.getYRot() * Mth.DEG_TO_RAD;
        setPos(shooter.getX() - Mth.cos(yaw) * 0.16f, shooter.getEyeY() - 0.1, shooter.getZ() - Mth.sin(yaw) * 0.16f);
        setRot(shooter.getYRot(), shooter.getXRot());
        setDeltaMovement(Vec3.directionFromRotation(shooter.getXRot(), shooter.getYRot()).scale(VELOCITY));
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(FLAGS, (byte) 0);
        entityData.define(LENGTH, -1.0f);
        entityData.define(HOOKED, -1);
        entityData.define(BLOCK_SIDE, (byte) 0);
    }

    public Arm arm() {
        return arm;
    }

    public boolean isDisconnected() {
        return (entityData.get(FLAGS) & FLAG_DISCONNECTED) != 0;
    }

    public boolean isCut() {
        return (entityData.get(FLAGS) & FLAG_CUT) != 0;
    }

    public boolean isInGround() {
        return (entityData.get(FLAGS) & FLAG_IN_GROUND) != 0;
    }

    private void setFlag(int flag, boolean value) {
        byte b = entityData.get(FLAGS);
        entityData.set(FLAGS, (byte) (value ? b | flag : b & ~flag));
    }

    public void setDisconnected() {
        setFlag(FLAG_DISCONNECTED, true);
    }

    public float getLength() {
        return entityData.get(LENGTH);
    }

    private void setLength(float length) {
        entityData.set(LENGTH, length);
    }

    @Nullable
    public Entity getHooked() {
        int id = entityData.get(HOOKED);
        return id >= 0 ? level().getEntity(id) : null;
    }

    public Direction getBlockSide() {
        return Direction.from3DDataValue(entityData.get(BLOCK_SIDE));
    }

    public int ticksDetached() {
        return ticksDetached;
    }

    /** Disconnected, or a zip line that has reached something: the rope no longer follows the hand. */
    public boolean isDetached() {
        return pullWeb && (isInGround() || getHooked() != null) || isDisconnected();
    }

    /** Scroll wheel while hanging: one step up or down. */
    public void rappel(int direction) {
        if (getLength() != -1.0f && (direction <= 0 || targetLength == -1.0f || targetLength > 0.5f)) {
            rappelDirection = Mth.clamp(rappelDirection + direction, -1, 1);
        }
    }

    @Nullable
    public LivingEntity shooter() {
        return getOwner() instanceof LivingEntity living ? living : null;
    }

    private static boolean swingEnabled(LivingEntity shooter) {
        return WebSwing.findModifier(shooter, "web_swinging") != null;
    }

    /** Whether this side moves {@code entity} (the local player on its client, everything else on the server). */
    private static boolean isAuthoritative(Entity entity) {
        if (entity instanceof Player player) {
            return player.level().isClientSide() && player.isLocalPlayer();
        }
        return !entity.level().isClientSide();
    }

    private static Vec3 center(Entity e) {
        return new Vec3(e.getX(), e.getY() + e.getBbHeight() / 2.0, e.getZ());
    }

    @Override
    public void tick() {
        super.tick();
        LivingEntity shooter = shooter();
        if (!level().isClientSide()) {
            if (shooter == null || !shooter.isAlive() || shooter.level() != level() || tickCount > LIFESPAN) {
                discard();
                return;
            }
            tickFlight(shooter);
        }
        prevGrappleTimer = grappleTimer;
        prevTension = tension;
        if (shooter == null) {
            return;
        }

        if (!isDisconnected()) {
            if (!level().isClientSide()) {
                if (!pullWeb && !swingEnabled(shooter)) {
                    setDisconnected();
                } else {
                    for (WebRopeEntity rope : level().getEntitiesOfClass(WebRopeEntity.class, shooter.getBoundingBox().inflate(128.0))) {
                        if (rope != this && rope.tickCount > tickCount && !rope.isDisconnected() && rope.getOwner() == shooter) {
                            rope.setDisconnected();
                        }
                    }
                }
            }
            prevShooterPos = center(shooter);
        }

        Entity hooked = getHooked();
        if ((isInGround() || hooked != null) && grappleTimer < 1.0f) {
            grappleTimer = Math.min(grappleTimer + 0.5f, 1.0f);
        }
        if (hooked != null && !level().isClientSide()) {
            if (hooked.isAlive() && canBeHeld(hooked)) {
                Vec3 pos = center(hooked);
                double dx = shooter.getX() - hooked.getX();
                double dz = shooter.getZ() - hooked.getZ();
                double len = Math.sqrt(dx * dx + dz * dz);
                double reach = (hooked.getBbWidth() + getBbWidth()) / 4.0;
                if (len > 1.0e-4) {
                    pos = pos.add(dx / len * reach, -getBbHeight() / 2.0, dz / len * reach);
                }
                setPos(pos.x, pos.y, pos.z);
                setDeltaMovement(Vec3.ZERO);
                if (!pullWeb && !isDisconnected()) {
                    pullHooked(hooked);
                }
            } else {
                entityData.set(HOOKED, -1);
                setFlag(FLAG_CUT, true);
            }
        }

        if (!level().isClientSide()) {
            if (getLength() < 0.0f && (pullWeb || hooked == null) && (isInGround() || hooked != null)) {
                setLength((float) position().distanceTo(new Vec3(shooter.getX(), shooter.getBoundingBox().maxY, shooter.getZ())));
            }
            if (rappelDirection != 0) {
                IHeroData data = MixinHooks.getHeroData(shooter);
                if (data == null || data.getFloat("fiskheroes:web_rappel_timer") < 1.0f) {
                    rappelDirection = 0;
                }
                if (targetLength == -1.0f) {
                    targetLength = getLength();
                }
                float f = Math.max(targetLength - 0.1f * rappelDirection, 0.5f);
                if (targetLength != f) {
                    targetLength = f;
                } else {
                    rappelDirection = 0;
                }
            }
            if (targetLength != -1.0f) {
                setLength(targetLength + (targetLength - getLength()) / 10.0f);
                if (shooter.onGround()) {
                    setDisconnected();
                }
            }
        }

        if (isDetached()) {
            tickDetached(shooter);
        } else if (pullWeb && !level().isClientSide() && distanceToSqr(shooter) > pullRange * pullRange) {
            setDisconnected();
        }

        float length = (float) (isDetached()
                ? position().distanceTo(new Vec3(endX, endY, endZ))
                : position().distanceTo(new Vec3(shooter.getX(),
                        shooter.getY() + (!pullWeb && hooked == null ? shooter.getBbHeight() : shooter.getBbHeight() / 2.0),
                        shooter.getZ())));
        float max = getLength();
        float target = isInGround() && max > 0.0f ? Math.min((length + 1.0f) / max, 1.0f) : 1.0f;
        tension -= (tension - target) / 4.0f;
    }

    private void tickDetached(LivingEntity shooter) {
        if (ticksDetached == 0) {
            endX = prevEndX = shooter.getX();
            endY = prevEndY = shooter.getY() + shooter.getBbHeight() / 2.0;
            endZ = prevEndZ = shooter.getZ();
            if (!pullWeb || !isInGround() && getHooked() == null) {
                endMotion = new Vec3(shooter.getX() - shooter.xo, shooter.getY() - shooter.yo, shooter.getZ() - shooter.zo);
            }
        }
        prevEndX = endX;
        prevEndY = endY;
        prevEndZ = endZ;
        if (!isInGround() && isDisconnected()) {
            Vec3 end = new Vec3(endX, endY, endZ);
            Vec3 v = restrictMotion(position(), end);
            if (v != null) {
                endX += v.x;
                endY += v.y;
                endZ += v.z;
                Vec3 v1 = restrictMotion(position(), end.add(endProxy));
                if (v1 != null) {
                    endProxy = endProxy.add(v1.subtract(v));
                }
            }
        }
        Vec3 from = new Vec3(endX, endY, endZ);
        BlockHitResult hit = level().clip(new ClipContext(from, from.add(endMotion), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (hit.getType() == HitResult.Type.BLOCK) {
            endMotion = endMotion.scale(-0.3);
        }
        if (isInGround()) {
            endMotion = endMotion.scale(0.7).add(0.0, -0.02, 0.0);
        }
        endX += endMotion.x;
        endY += endMotion.y;
        endZ += endMotion.z;
        if (++ticksDetached > 60 && !level().isClientSide()) {
            discard();
        }
    }

    // --- flight ---

    private void tickFlight(LivingEntity shooter) {
        if (getHooked() != null) {
            return;
        }
        if (isInGround()) {
            if (inTile != null && level().getBlockState(inTile) != inState) {
                setFlag(FLAG_IN_GROUND, false);
                setDeltaMovement(getDeltaMovement().scale(random.nextFloat() * 0.2f));
            }
            return;
        }
        Vec3 from = position();
        Vec3 to = from.add(getDeltaMovement());
        BlockHitResult blockHit = level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (blockHit.getType() != HitResult.Type.MISS) {
            to = blockHit.getLocation();
        }
        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(level(), this, from, to,
                getBoundingBox().expandTowards(getDeltaMovement()).inflate(1.0),
                e -> e != this && !(e instanceof WebRopeEntity) && !e.isSpectator() && e.isAlive()
                        && (e != shooter || tickCount >= 5) && (e.isPickable() || e instanceof ItemEntity));
        if (entityHit != null) {
            Entity target = entityHit.getEntity();
            if (target != shooter && canBeHeld(target)) {
                entityData.set(HOOKED, target.getId());
                setDeltaMovement(Vec3.ZERO);
                return;
            }
        }
        if (blockHit.getType() == HitResult.Type.BLOCK) {
            latch(blockHit);
            return;
        }
        setPos(to.x, to.y, to.z);
        setDeltaMovement(getDeltaMovement().scale(0.99).add(0.0, -GRAVITY, 0.0));
    }

    private void latch(BlockHitResult hit) {
        Direction side = hit.getDirection();
        Vec3 pos = hit.getLocation();
        double half = getBbWidth() / 2.0;
        pos = pos.add(side.getStepX() * half,
                side == Direction.UP ? 0.03125 : side == Direction.DOWN ? -getBbHeight() : 0.0,
                side.getStepZ() * half);
        setPos(pos.x, pos.y, pos.z);
        setDeltaMovement(Vec3.ZERO);
        inTile = hit.getBlockPos();
        inState = level().getBlockState(inTile);
        entityData.set(BLOCK_SIDE, (byte) side.get3DDataValue());
        setFlag(FLAG_IN_GROUND, true);
    }

    private static boolean canBeHeld(Entity entity) {
        IHeroData data = MixinHooks.getHeroData(entity);
        if (data != null && (data.getBoolean("fiskheroes:intangible") || data.getBoolean("fiskheroes:shadowform"))) {
            return false;
        }
        return entity instanceof LivingEntity || entity instanceof ItemEntity || entity instanceof Projectile || entity.isPickable();
    }

    // --- pull on the wearer (original updateAll, run from the player tick) ---

    public void updateAll(Player player) {
        LivingEntity shooter = shooter();
        if (isDisconnected() || shooter == null) {
            return;
        }
        if (!level().isClientSide() && !pullWeb && player == shooter && !swingEnabled(shooter)) {
            setDisconnected();
            return;
        }
        Entity hooked = getHooked();
        if (!pullWeb && hooked != null) {
            if (player == hooked && isAuthoritative(player)) {
                pullHooked(player);
            }
        } else if (player == shooter) {
            if (pullWeb) {
                zip(player, hooked);
            } else if ((player.swinging || player.attackAnim > 0.0f) && tickCount > 10) {
                cut(player);
            } else if (isInGround()) {
                if (isAuthoritative(player)) {
                    swing(player);
                } else if (tension >= 1.0f) {
                    player.fallDistance = 0.0f; // the server computes fall damage from the movement packets
                }
                com.fiskmods.heroes.common.flight.CeilingCrawl.keepFromKick(player);
            }
        }
    }

    /** A rope stuck to an entity holds that entity; a swing of the shooter's arm yanks it. */
    private void pullHooked(Entity e) {
        LivingEntity shooter = shooter();
        if (shooter == null) {
            return;
        }
        if (tickCount > 10 && (shooter.swinging || shooter.attackAnim > 0.0f) && !level().isClientSide()) {
            Vec3 d = shooter.position().subtract(position());
            double len = d.length();
            Entity target = getHooked();
            if (target != null && len > 1.0e-4) {
                target.setDeltaMovement(target.getDeltaMovement().add(d.x / len * 2.0, d.y / len * 1.5, d.z / len * 2.0));
                target.hurtMarked = true;
            }
            setDisconnected();
            return;
        }
        Vec3 anchor = center(shooter);
        Vec3 pos = center(e);
        if (getLength() < 0.0f) {
            if (level().isClientSide()) {
                return;
            }
            setLength((float) position().distanceTo(anchor));
        }
        Vec3 v = restrictMotion(anchor, pos);
        if (v != null) {
            e.move(MoverType.SELF, v);
            e.setDeltaMovement(e.getDeltaMovement().add(v));
            e.fallDistance = 0.0f;
            if (!level().isClientSide()) {
                e.hurtMarked = true;
            }
        }
    }

    private void zip(Player player, @Nullable Entity hooked) {
        if (hooked != null && ++pullTicks <= 10) {
            if (isAuthoritative(player)) {
                Vec3 v = center(hooked).subtract(center(player)).normalize().scale(0.5);
                player.setDeltaMovement(player.getDeltaMovement().add(v));
                player.fallDistance = 0.0f;
            }
            if (!level().isClientSide()) {
                collide(player);
            }
        } else if (isInGround() && ++pullTicks <= 5) {
            if (isAuthoritative(player)) {
                Vec3 v = position().subtract(player.position()).normalize().scale(0.4);
                player.setDeltaMovement(player.getDeltaMovement().add(v.x, v.y + 0.15, v.z));
                player.fallDistance = 0.0f;
            }
        }
    }

    /** Zip-kick: whatever the wearer flies into takes damage from the speed of the pull. */
    private void collide(Player player) {
        Vec3 motion = prevShooterPos != null ? center(player).subtract(prevShooterPos) : Vec3.ZERO;
        Entity target = null;
        for (Entity e : level().getEntities(player, player.getBoundingBox(), Entity::isPickable)) {
            target = e;
            break;
        }
        if (target == null) {
            Vec3 src = center(player);
            EntityHitResult hit = ProjectileUtil.getEntityHitResult(level(), this, src, src.add(motion),
                    player.getBoundingBox().expandTowards(motion).inflate(1.0),
                    e -> e != player && e != this && e.isPickable() && !e.isSpectator()
                            && (!(e instanceof Player p) || !p.getAbilities().invulnerable && player.canHarmPlayer(p)));
            if (hit != null) {
                target = hit.getEntity();
            }
        }
        if (target == null) {
            return;
        }
        float damage = (float) motion.length() * 3.0f - 1.0f;
        if (damage > 0.0f) {
            damage += 3.0f;
            Hero hero = com.fiskmods.heroes.common.hero.HeroHelper.getHero(player);
            IHeroData data = MixinHooks.getHeroData(player);
            if (hero != null && data != null) {
                damage = com.fiskmods.heroes.common.flight.ControlledFlight.applyAttribute(
                        hero.resolveAttributes(com.fiskmods.heroes.common.hero.HeroHelper.createProxy(player, data)),
                        HeroAttribute.IMPACT_DAMAGE, damage);
            }
            double knockback = 0.75;
            DamageSource source = player.damageSources().playerAttack(player);
            if (target.hurt(source, damage)) {
                target.setDeltaMovement(target.getDeltaMovement().add(motion.x * knockback, motion.y * knockback + 0.1, motion.z * knockback));
                target.hurtMarked = true;
                player.setDeltaMovement(motion.scale(1.0 - knockback / 2.0));
                player.hurtMarked = true;
                player.invulnerableTime = 20;
                player.fallDistance = 0.0f;
                WebSwing.playModifierSound(player, "web_swinging", "IMPACT");
            }
        }
        setDisconnected();
    }

    /** Left click while hanging: let go, keeping the momentum, possibly with a trick. */
    private void cut(Player player) {
        if (isInGround()) {
            if (isAuthoritative(player)) {
                Vec3 d = player.getDeltaMovement();
                Vec3 v = new Vec3(d.x, d.y + Mth.clamp((getY() - player.getY()) * 0.1, -1.0, 1.0), d.z);
                player.setDeltaMovement(d.scale(0.9).add(v));
            }
            if (level().isClientSide() && !player.onGround() && prevShooterPos != null
                    && prevShooterPos.distanceToSqr(center(player)) > 2.0) {
                WebSwing.clientListener.webTrick(player, arm,
                        (float) Math.sqrt(prevShooterPos.distanceToSqr(player.getX(), prevShooterPos.y, player.getZ())));
            }
            if (!level().isClientSide()) {
                WebSwing.playModifierSound(player, "web_swinging", "RELEASE");
                pullLever(player);
            }
        }
        setDisconnected();
    }

    private void pullLever(Player player) {
        BlockPos pos = blockPosition();
        BlockState state = level().getBlockState(pos);
        if (state.getBlock() instanceof LeverBlock lever) {
            lever.pull(state, level(), pos);
            level().playSound(null, pos, net.minecraft.sounds.SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.3f, 0.6f);
        }
    }

    private void swing(Player player) {
        if (tension >= 1.0f) {
            player.fallDistance = 0.0f;
        }
        Vec3 anchor = position();
        Vec3 top = new Vec3(player.getX(), player.getBoundingBox().maxY, player.getZ());
        Vec3 v = restrictMotion(anchor, top);
        if (v == null) {
            return;
        }
        float vel = (float) player.getDeltaMovement().length();
        player.moveRelative(Math.min(vel, 2.0f) / 12.0f, new Vec3(player.xxa, 0.0, player.zza));
        player.move(MoverType.SELF, v);
        player.setDeltaMovement(player.getDeltaMovement().add(v));
        Vec3 motion = player.getDeltaMovement();
        Vec3 v1 = restrictMotion(anchor, top.add(motion));
        if (v1 != null) {
            player.setDeltaMovement(motion.add(v1.subtract(v)));
        }
        if (player.getDeltaMovement().y >= 0.0 || v.y >= 0.0 || v1 != null && v.y - v1.y >= 0.0) {
            player.fallDistance = 0.0f;
        }
    }

    /** Original {@code restrictMotion}: how far to pull {@code pos} back towards {@code anchor}, or {@code null} while slack. */
    @Nullable
    private Vec3 restrictMotion(Vec3 anchor, Vec3 pos) {
        LivingEntity shooter = shooter();
        double rappel = 0.0;
        if (shooter != null) {
            IHeroData data = MixinHooks.getHeroData(shooter);
            if (data != null) {
                rappel = data.getFloat("fiskheroes:web_rappel_timer") * shooter.getBbHeight();
            }
        }
        return WebSwing.restrictMotion(anchor, pos, Math.max(getLength() - rappel, targetLength != -1.0f ? 0.0 : 1.0));
    }

    // --- lifecycle ---

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide()) {
            LivingEntity shooter = shooter();
            if (shooter != null) {
                IHeroData data = MixinHooks.getHeroData(shooter);
                if (data != null && data.getInt(WebSwing.DATA_ROPE_ID) == getId()) {
                    data.set(WebSwing.DATA_ROPE_ID, -1, true);
                }
            }
        }
        super.remove(reason);
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean isPickable() {
        return getHooked() != null;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide() && source.getEntity() != null && source.getEntity() != getOwner() && getHooked() != null) {
            entityData.set(HOOKED, -1);
            setFlag(FLAG_CUT, true);
            setDisconnected();
        }
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 256.0 * 256.0;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(64.0);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public void writeSpawnData(FriendlyByteBuf buf) {
        buf.writeVarInt(getOwner() != null ? getOwner().getId() : -1);
        buf.writeEnum(arm);
        buf.writeBoolean(pullWeb);
    }

    @Override
    public void readSpawnData(FriendlyByteBuf buf) {
        Entity owner = level().getEntity(buf.readVarInt());
        if (owner != null) {
            setOwner(owner);
        }
        arm = buf.readEnum(Arm.class);
        pullWeb = buf.readBoolean();
        WebSwing.clientListener.webShot(this);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
