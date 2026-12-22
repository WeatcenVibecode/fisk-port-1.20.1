package com.fiskmods.heroes.common.treadmill;

import com.fiskmods.heroes.common.block.BlocksItemsModule;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** Original {@code TileEntityTreadmill}: holds the runner in place and keeps the pace of the belt. */
public class TreadmillBlockEntity extends BlockEntity {
    private int runnerId = -1;
    /** Until the first good step, and after a missed one, the belt runs down. */
    private boolean slowing = true;
    public float pace, progress, prevProgress;
    public long lastReward;

    public TreadmillBlockEntity(BlockPos pos, BlockState state) {
        super(BlocksItemsModule.TREADMILL_BE.get(), pos, state);
    }

    /** A speedster whose powers allow it. */
    public static boolean canUse(Player player) {
        Hero hero = HeroHelper.getHero(player);
        return hero != null && HeroHelper.getActiveModifiers(hero, null).stream()
                .anyMatch(entry -> "super_speed".equals(entry.getBaseId().getPath())
                        && entry.getConfig().has("canUseTreadmill")
                        && entry.getConfig().get("canUseTreadmill").getAsBoolean());
    }

    @Nullable
    public Player runner() {
        return runnerId >= 0 && level != null && level.getEntity(runnerId) instanceof Player player && player.isAlive()
                ? player : null;
    }

    public void setRunner(@Nullable Player player) {
        runnerId = player == null ? -1 : player.getId();
        slowing = true;
        sync();
    }

    public void setSlowing(boolean value) {
        if (slowing != value) {
            slowing = value;
            sync();
        }
    }

    private void sync() {
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public static void tick(Level level, BlockPos pos, BlockState state, TreadmillBlockEntity treadmill) {
        treadmill.prevProgress = treadmill.progress;
        Player runner = treadmill.runner();
        if (runner == null) {
            treadmill.pace = 0;
            if (!level.isClientSide() && treadmill.runnerId >= 0) {
                treadmill.setRunner(null);
            }
            return;
        }
        treadmill.pace = Mth.clamp(treadmill.slowing ? treadmill.pace * 0.9f : treadmill.pace + 0.05f, 0.0f, 1.0f);
        treadmill.progress += treadmill.pace;

        Direction facing = state.getValue(TreadmillBlock.FACING);
        double y = pos.getY() + 0.32;
        boolean off = runner.isShiftKeyDown() || !canUse(runner);
        double step = off ? -1.0 : 0.3;
        Vec3 spot = new Vec3(pos.getX() + 0.5 + facing.getStepX() * step, y, pos.getZ() + 0.5 + facing.getStepZ() * step);
        if (off) {
            if (!level.isClientSide()) {
                treadmill.setRunner(null);
                runner.teleportTo(spot.x, spot.y, spot.z);
            }
            return;
        }
        // Each side holds its own copy: a player's movement is the client's to say
        runner.setPos(spot);
        runner.setDeltaMovement(Vec3.ZERO);
        runner.fallDistance = 0;
        runner.setSprinting(false);
        float yaw = facing.toYRot();
        runner.setYBodyRot(yaw);
        runner.setYRot(yaw + Mth.clamp(Mth.wrapDegrees(runner.getYRot() - yaw), -30.0f, 30.0f));
        if (level.isClientSide()) {
            runner.walkAnimation.update(treadmill.pace, 1.0f);
        }
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(1.0, 0.0, 1.0);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        runnerId = tag.contains("Runner") ? tag.getInt("Runner") : -1;
        slowing = tag.getBoolean("Slowing");
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Runner", runnerId);
        tag.putBoolean("Slowing", slowing);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
