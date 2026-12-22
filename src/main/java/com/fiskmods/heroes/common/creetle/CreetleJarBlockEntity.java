package com.fiskmods.heroes.common.creetle;

import com.fiskmods.heroes.common.block.BlocksItemsModule;
import com.fiskmods.heroes.common.entity.CreetleEntity;
import com.fiskmods.heroes.common.entity.EntitiesWorldModule;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** Original {@code TileEntityCreetleJar}: the creetle watches the nearest player, and the jar says how near. */
public class CreetleJarBlockEntity extends BlockEntity {
    private int food, power;
    /** A named jar's creetle cares only for the player of that name. */
    private String owner;
    /** The one drawn inside; it is never put in the world. */
    private CreetleEntity creetle;

    public CreetleJarBlockEntity(BlockPos pos, BlockState state) {
        super(BlocksItemsModule.CREETLE_JAR_BE.get(), pos, state);
    }

    public int food() {
        return food;
    }

    public int power() {
        return power;
    }

    @Nullable
    public String owner() {
        return owner;
    }

    @Nullable
    public CreetleEntity creetle() {
        return creetle;
    }

    public float creetleScale() {
        return 0.8f + 1.2f * food / 8.0f;
    }

    public void fill(int amount, @Nullable String name) {
        food = amount;
        owner = name;
        sync();
    }

    public void feed(Player player, ItemStack chip) {
        if (level == null) {
            return;
        }
        if (level.isClientSide()) {
            for (int i = 0; i < 10; i++) {
                level.addParticle(new ItemParticleOption(ParticleTypes.ITEM, chip.copy()),
                        worldPosition.getX() + 0.35 + level.random.nextFloat() * 0.3, worldPosition.getY() + 0.3,
                        worldPosition.getZ() + 0.35 + level.random.nextFloat() * 0.3, 0.0, 0.1, 0.0);
            }
            return;
        }
        if (!player.getAbilities().instabuild) {
            chip.shrink(1);
        }
        if (level.random.nextFloat() < 0.3f) {
            level.playSound(null, worldPosition, SoundEvents.PLAYER_BURP, SoundSource.BLOCKS, 0.5f,
                    level.random.nextFloat() * 0.1f + 0.9f);
        }
        level.playSound(null, worldPosition, SoundEvents.GENERIC_EAT, SoundSource.BLOCKS, 0.5f,
                level.random.nextFloat() * 0.1f + 0.9f);
        if (++food >= 8) { // it has outgrown the jar
            BlockPos pos = worldPosition;
            Level world = level;
            String name = owner;
            world.destroyBlock(pos, false);
            CreetleEntity big = EntitiesWorldModule.CREETLE.get().create(world);
            big.setSize(2);
            big.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, player.getYRot() + 180, 0);
            if (name != null) {
                big.setCustomName(Component.literal(name));
            }
            world.addFreshEntity(big);
        } else {
            sync();
        }
    }

    public static void tick(Level level, BlockPos pos, BlockState state, CreetleJarBlockEntity jar) {
        float range = 8.0f * (1.0f + jar.food / 8.0f);
        Vec3 middle = Vec3.atCenterOf(pos);
        Player nearest = null;
        double best = range * range;
        for (Player player : level.players()) {
            double distance = player.distanceToSqr(middle);
            if (distance < best && (jar.owner == null || jar.owner.equals(player.getGameProfile().getName()))) {
                best = distance;
                nearest = player;
            }
        }
        if (!level.isClientSide()) {
            int power = nearest == null ? 0 : 16 - Mth.ceil((Math.sqrt(best) - 0.5) / range * 15.0);
            power = Mth.clamp(power, 0, 15);
            if (power != jar.power) {
                jar.power = power;
                jar.setChanged();
                level.updateNeighbourForOutputSignal(pos, state.getBlock());
            }
            return;
        }
        if (jar.creetle == null) {
            jar.creetle = EntitiesWorldModule.CREETLE.get().create(level);
            jar.creetle.moveTo(middle.x, pos.getY(), middle.z, 0, 0);
        }
        CreetleEntity creetle = jar.creetle;
        creetle.tickCount++;
        creetle.yRotO = creetle.getYRot();
        creetle.yBodyRotO = creetle.yBodyRot;
        creetle.yHeadRotO = creetle.yHeadRot;
        creetle.xRotO = creetle.getXRot();
        creetle.setOnGround(true);
        creetle.setAngryLook(nearest != null);
        float turned = 0;
        if (nearest != null) {
            float want = (float) (Mth.atan2(nearest.getZ() - middle.z, nearest.getX() - middle.x) * Mth.RAD_TO_DEG) - 90;
            turned = Mth.clamp(Mth.wrapDegrees(want - creetle.yHeadRot), -20, 20);
            creetle.yHeadRot += turned;
            creetle.yBodyRot = creetle.yHeadRot;
            creetle.setYRot(creetle.yHeadRot);
        }
        // Turning on the spot works its legs
        creetle.walkAnimation.update(Math.min(Math.abs(turned) * 0.15f, 0.7f), 0.4f);
    }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Food", food);
        if (owner != null) {
            tag.putString("Owner", owner);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        food = tag.getInt("Food");
        owner = tag.contains("Owner") ? tag.getString("Owner") : null;
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
