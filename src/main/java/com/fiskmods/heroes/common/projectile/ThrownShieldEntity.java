package com.fiskmods.heroes.common.projectile;

import com.fiskmods.heroes.common.entity.EntitiesWorldModule;
import com.fiskmods.heroes.common.hero.HeroAttribute;
import com.fiskmods.heroes.common.item.weapons.CapsShieldItem;
import com.fiskmods.heroes.common.item.weapons.WeaponRaycastHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;

/** The thrown shield, as the original {@code EntityThrownShield} flew it. */
public class ThrownShieldEntity extends ThrowableProjectile {
    private static final EntityDataAccessor<Boolean> DATA_RETURNING =
            SynchedEntityData.defineId(ThrownShieldEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<ItemStack> DATA_SHIELD =
            SynchedEntityData.defineId(ThrownShieldEntity.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Integer> DATA_OWNER =
            SynchedEntityData.defineId(ThrownShieldEntity.class, EntityDataSerializers.INT);

    public float spinTime;
    public float prevSpinTime;
    private boolean griefing = true;

    public ThrownShieldEntity(EntityType<? extends ThrownShieldEntity> type, Level level) {
        super(type, level);
    }

    private ThrownShieldEntity(LivingEntity thrower, ItemStack stack, boolean griefing) {
        super(EntitiesWorldModule.THROWN_SHIELD.get(), thrower, thrower.level());
        this.griefing = griefing;
        this.entityData.set(DATA_SHIELD, stack);
        this.entityData.set(DATA_OWNER, thrower.getId());
    }

    /** Throws the shield in the thrower's main hand, if that is one. */
    public static boolean throwHeld(LivingEntity thrower, boolean griefing) {
        ItemStack held = thrower.getMainHandItem();
        if (!(held.getItem() instanceof CapsShieldItem) || thrower.level().isClientSide) {
            return false;
        }
        ThrownShieldEntity shield = new ThrownShieldEntity(thrower, held.copy(), griefing);
        shield.shootFromRotation(thrower, thrower.getXRot(), thrower.getYRot(), 0.0f, 2.5f, 1.0f);
        Vec3 motion = thrower.getDeltaMovement();
        shield.setDeltaMovement(shield.getDeltaMovement().add(motion.x / 2.0, motion.y / 2.0, motion.z / 2.0));
        thrower.level().addFreshEntity(shield);
        thrower.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        return true;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_RETURNING, false);
        this.entityData.define(DATA_SHIELD, ItemStack.EMPTY);
        this.entityData.define(DATA_OWNER, -1);
    }

    public boolean isReturning() {
        return this.entityData.get(DATA_RETURNING);
    }

    public ItemStack getShieldStack() {
        return this.entityData.get(DATA_SHIELD);
    }

    /** The thrower on either side. */
    @Nullable
    public LivingEntity thrower() {
        Entity owner = level().isClientSide ? level().getEntity(this.entityData.get(DATA_OWNER)) : getOwner();
        return owner instanceof LivingEntity living ? living : null;
    }

    private boolean electromagnetic() {
        return CapsShieldItem.isElectromagnetic(getShieldStack());
    }

    @Override
    protected float getGravity() {
        return 0.03f;
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        if (entity == getOwner()) {
            return false;
        }
        return super.canHitEntity(entity);
    }

    @Override
    public void tick() {
        LivingEntity thrower = thrower();
        if (!level().isClientSide) {
            if (thrower == null || !thrower.isAlive()) {
                finish();
                return;
            }
            if (this.entityData.get(DATA_OWNER) != thrower.getId()) {
                this.entityData.set(DATA_OWNER, thrower.getId());
            }
        }
        double velocity = getDeltaMovement().length();
        if (isReturning() && thrower instanceof Player player) {
            if (electromagnetic() && tickCount > 50) {
                Vec3 to = new Vec3(player.getX() - getX(), player.getY() - getY() + player.getBbHeight() * 0.6,
                        player.getZ() - getZ()).normalize();
                setDeltaMovement(to.scale(0.2 + tickCount / 15.0f));
                this.noPhysics = true;
                velocity = getDeltaMovement().length();
            }
            if (!level().isClientSide && distanceTo(player) <= Mth.clamp(velocity * 3.0, 1.0, 5.0)) {
                catchBy(player);
                finish();
                return;
            }
        }
        this.prevSpinTime = this.spinTime;
        if (this.spinTime == 0.0f) {
            this.spinTime = this.random.nextFloat() * 100.0f;
            this.prevSpinTime = this.spinTime;
        }
        this.spinTime += (float) velocity;
        if (!level().isClientSide) {
            breakPlants();
        }
        super.tick();
    }

    @Override
    protected void onHitEntity(@Nonnull EntityHitResult result) {
        LivingEntity thrower = thrower();
        Entity hit = result.getEntity();
        if (level().isClientSide || thrower == null || hit == thrower) {
            return;
        }
        double velocity = getDeltaMovement().length();
        ItemStack stack = getShieldStack();
        float damage = 7.0f;
        if (thrower instanceof Player player) {
            damage = (float) WeaponRaycastHelper.getHeroReducedAttribute(player, HeroAttribute.WEAPON_DAMAGE, damage);
        }
        damage *= 1.5f;
        if (hit.hurt(damageSources().thrown(this, thrower), Mth.clamp((float) (damage * velocity), 0.0f, damage))) {
            int fire = stack.getEnchantmentLevel(Enchantments.FIRE_ASPECT);
            if (fire > 0) {
                hit.setSecondsOnFire(fire * 2);
            }
            if (thrower instanceof ServerPlayer player && stack.isDamageableItem()) {
                stack.hurt(1, this.random, player);
            }
        }
        // Back towards the thrower
        Vec3 back = thrower.getBoundingBox().getCenter().subtract(getBoundingBox().getCenter())
                .scale(velocity * 0.75 / 10.0);
        setDeltaMovement(back.x, back.y + 0.175, back.z);
        rebound();
    }

    @Override
    protected void onHitBlock(@Nonnull BlockHitResult result) {
        super.onHitBlock(result);
        BlockPos pos = result.getBlockPos();
        BlockState state = level().getBlockState(pos);
        double velocity = getDeltaMovement().length();
        if (!level().isClientSide && canGrief() && state.getSoundType() == SoundType.GLASS
                && state.getDestroySpeed(level(), pos) >= 0.0f) {
            // Glass breaks in a 3x3 patch and the shield flies on
            Direction.Axis axis = result.getDirection().getAxis();
            for (int i = -1; i <= 1; i++) {
                for (int j = -1; j <= 1; j++) {
                    BlockPos next = pos.offset(axis == Direction.Axis.X ? 0 : i, axis == Direction.Axis.Y ? 0 : j,
                            axis == Direction.Axis.X ? i : axis == Direction.Axis.Y ? j : 0);
                    BlockState other = level().getBlockState(next);
                    if (other.getSoundType() == SoundType.GLASS && other.getDestroySpeed(level(), next) >= 0.0f) {
                        level().destroyBlock(next, true);
                    }
                }
            }
        }
        BlockPos at = BlockPos.containing(getX(), getEyeY(), getZ());
        if (velocity < 0.75 && electromagnetic() && tickCount < 50) {
            tickCount = 50;
        } else if (level().getBlockState(at).isSolidRender(level(), at)) {
            stopOrRecall();
        } else if (velocity > 0.5) {
            Direction side = result.getDirection();
            if (!state.getCollisionShape(level(), pos).isEmpty() && level().isEmptyBlock(pos.relative(side))) {
                Vec3 v = getDeltaMovement();
                setDeltaMovement(v.x * (side.getStepX() == 0 ? 0.75 : -0.75), v.y * (side.getStepY() == 0 ? 0.75 : -0.75),
                        v.z * (side.getStepZ() == 0 ? 0.75 : -0.75));
            }
        } else {
            stopOrRecall();
        }
        rebound();
    }

    private void stopOrRecall() {
        if (electromagnetic()) {
            tickCount = Math.max(tickCount, 50);
        } else if (!level().isClientSide) {
            finish();
        }
    }

    private void rebound() {
        if (!level().isClientSide) {
            level().playSound(null, getX(), getY(), getZ(),
                    SoundEvent.createVariableRangeEvent(new ResourceLocation("fiskheroes", "item.shield.hit")),
                    SoundSource.PLAYERS, 1.0f, 1.0f + (this.random.nextFloat() - 0.5f) * 0.2f);
            this.entityData.set(DATA_RETURNING, true);
        }
    }

    private boolean canGrief() {
        return griefing && level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
    }

    private void breakPlants() {
        BlockPos pos = blockPosition();
        BlockState state = level().getBlockState(pos);
        if (canGrief() && (state.getBlock() instanceof VineBlock || state.getBlock() instanceof DoublePlantBlock)) {
            level().destroyBlock(pos, true);
        }
    }

    private void catchBy(Player player) {
        ItemStack stack = getShieldStack().copy();
        if (player.getMainHandItem().isEmpty()) {
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        } else if (!player.getInventory().add(stack)) {
            return;
        }
        this.entityData.set(DATA_SHIELD, ItemStack.EMPTY);
    }

    /** The end of the flight: a thrower close by gets the shield, otherwise it drops. */
    private void finish() {
        if (!level().isClientSide && !isRemoved()) {
            if (!getShieldStack().isEmpty() && thrower() instanceof Player player && player.isAlive()
                    && distanceTo(player) <= 5.0f) {
                catchBy(player);
            }
            if (!getShieldStack().isEmpty()) {
                spawnAtLocation(getShieldStack().copy());
            }
            discard();
        }
    }

    @Override
    protected void addAdditionalSaveData(@Nonnull CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Returning", isReturning());
        tag.putBoolean("CanDoGriefing", griefing);
        tag.put("ShieldStack", getShieldStack().save(new CompoundTag()));
    }

    @Override
    protected void readAdditionalSaveData(@Nonnull CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(DATA_RETURNING, tag.getBoolean("Returning"));
        this.griefing = tag.getBoolean("CanDoGriefing");
        this.entityData.set(DATA_SHIELD, ItemStack.of(tag.getCompound("ShieldStack")));
    }

    @Nonnull
    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
