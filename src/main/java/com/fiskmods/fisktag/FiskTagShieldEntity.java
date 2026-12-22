package com.fiskmods.fisktag;

import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

/**
 * Original {@code ShieldBarrier}: the wall the support class puts up in a match. It stops the other team's shots until
 * they have worn it out; its values are the support power's {@code fisktag:shield} ones.
 */
public class FiskTagShieldEntity extends Entity {
    public static final float MAX_WIDTH = 6.0f;
    public static final float MAX_HEIGHT = 2.5f;
    public static final int MAX_HEALTH = 15;
    public static final int COOLDOWN = 600;
    public static final float THICKNESS = 0.2f;
    private static final int TICKS_OPEN = 18;
    private static final int TICKS_CLOSE = 6;
    private static final int TICKS_FLASH = 6;
    private static final String KEY_READY = "fisktagShieldReady";

    /** True when the wall runs along the x axis (the player looked north or south). */
    private static final EntityDataAccessor<Boolean> ALONG_X =
            SynchedEntityData.defineId(FiskTagShieldEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> HEALTH =
            SynchedEntityData.defineId(FiskTagShieldEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> TEAM =
            SynchedEntityData.defineId(FiskTagShieldEntity.class, EntityDataSerializers.STRING);

    /** Where the placer looked: the wall's sides bend back the other way. */
    private static final EntityDataAccessor<Float> BEND_YAW =
            SynchedEntityData.defineId(FiskTagShieldEntity.class, EntityDataSerializers.FLOAT);

    public float timer;
    public float prevTimer;
    public int flash;
    private int lastHealth = MAX_HEALTH;

    public FiskTagShieldEntity(EntityType<? extends FiskTagShieldEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(ALONG_X, true);
        entityData.define(BEND_YAW, 0.0f);
        entityData.define(HEALTH, MAX_HEALTH);
        entityData.define(TEAM, FiskTagTeam.NONE.name());
    }

    public FiskTagTeam team() {
        return FiskTagTeam.valueOf(entityData.get(TEAM));
    }

    @Override
    protected AABB makeBoundingBox() {
        boolean alongX = entityData == null || entityData.get(ALONG_X);
        double w = MAX_WIDTH / 2.0, t = THICKNESS / 2.0;
        return new AABB(getX() - (alongX ? w : t), getY(), getZ() - (alongX ? t : w),
                getX() + (alongX ? w : t), getY() + MAX_HEIGHT, getZ() + (alongX ? t : w));
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (ALONG_X.equals(key)) {
            setBoundingBox(makeBoundingBox());
        }
    }

    /** Takes a hit of the other team; destroyed once nothing is left. */
    public void damage(float amount) {
        entityData.set(HEALTH, Math.max(0, entityData.get(HEALTH) - (int) Math.ceil(amount)));
    }

    public float bendYaw() {
        return entityData.get(BEND_YAW);
    }

    /** 0 to 1 of the wall's strength left. */
    public float healthFraction() {
        return entityData.get(HEALTH) / (float) MAX_HEALTH;
    }

    public boolean isStanding() {
        return entityData.get(HEALTH) > 0;
    }

    @Override
    public void tick() {
        super.tick();
        prevTimer = timer;
        int health = entityData.get(HEALTH);
        if (health < lastHealth) {
            flash = TICKS_FLASH;
        } else if (flash > 0) {
            flash--;
        }
        lastHealth = health;
        timer = Math.max(0.0f, Math.min(1.0f, timer + (health > 0 ? 1.0f / TICKS_OPEN : -1.0f / TICKS_CLOSE)));
        if (!level().isClientSide && (health <= 0 && timer <= 0.0f
                || FiskTagGameManager.getMatch().getState() != FiskTagMatch.State.ACTIVE)) {
            discard();
        }
    }

    /**
     * Original {@code InteractionPlaceShield}: on the ground aimed at, or under a point three blocks ahead.
     *
     * @return whether a wall went up
     */
    public static boolean tryPlace(ServerPlayer player) {
        FiskTagMatch match = FiskTagGameManager.getMatch();
        FiskTagPlayerStats stats = match.getPlayer(player.getUUID());
        Hero hero = HeroHelper.getHero(player);
        if (match.getState() != FiskTagMatch.State.ACTIVE || stats == null || !stats.isAlive()
                || !player.getMainHandItem().isEmpty() || hero == null
                || !hero.getId().toString().equals("fisktag:support")
                || player.getPersistentData().getLong(KEY_READY) > player.level().getGameTime()) {
            return false;
        }
        Level level = player.level();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0f);
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(look.scale(player.isCreative() ? 5.0 : 4.5)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.BLOCK) {
            Vec3 ahead = eye.add(look.scale(3.0));
            hit = level.clip(new ClipContext(ahead, ahead.subtract(0.0, MAX_HEIGHT, 0.0), ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, player));
            if (hit.getType() != HitResult.Type.BLOCK) {
                return false;
            }
        }
        FiskTagShieldEntity shield = SideModulesBootstrap.SHIELD.get().create(level);
        if (shield == null) {
            return false;
        }
        shield.entityData.set(ALONG_X, player.getDirection().getStepZ() != 0);
        shield.entityData.set(BEND_YAW, (float) Math.toDegrees(Math.atan2(
                -player.getDirection().getStepX(), -player.getDirection().getStepZ())));
        shield.entityData.set(TEAM, stats.getTeam().name());
        Vec3 pos = hit.getLocation();
        shield.setPos(pos.x, pos.y, pos.z);
        shield.setBoundingBox(shield.makeBoundingBox());
        level.addFreshEntity(shield);
        player.getPersistentData().putLong(KEY_READY, level.getGameTime() + COOLDOWN);
        return true;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        discard(); // walls do not outlive the session their match ran in
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
