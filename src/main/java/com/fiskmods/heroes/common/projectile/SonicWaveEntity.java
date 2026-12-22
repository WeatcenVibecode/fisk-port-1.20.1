package com.fiskmods.heroes.common.projectile;

import com.fiskmods.heroes.common.hero.DamageProfile;
import com.fiskmods.heroes.common.hero.modifier.combat.CombatHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;

/** Original {@code EntitySonicWave}: one ring of the cry, flying for 15 ticks and widening as it goes. */
public class SonicWaveEntity extends Projectile {
    public static final int LIFETIME = 15;

    @Nullable private DamageProfile profile;
    private float knockback;
    private boolean breakGlass;

    public SonicWaveEntity(EntityType<? extends SonicWaveEntity> type, Level level) {
        super(type, level);
        noCulling = true;
    }

    public static void emit(LivingEntity owner, @Nullable DamageProfile profile, float knockback, boolean breakGlass) {
        SonicWaveEntity wave = new SonicWaveEntity(GadgetEntities.SONIC_WAVE.get(), owner.level());
        wave.setOwner(owner);
        wave.profile = profile;
        wave.knockback = knockback;
        wave.breakGlass = breakGlass;
        wave.moveTo(owner.getX(), owner.getEyeY() - 0.2, owner.getZ(), owner.getYRot(), owner.getXRot());
        Vec3 look = owner.getLookAngle();
        wave.shoot(look.x, look.y, look.z, 1.0f, 1.0f);
        owner.level().addFreshEntity(wave);
    }

    public float radius(float partialTick) {
        float f = tickCount + partialTick;
        return Math.max(f / (4.0f + f * f / 20.0f) - 0.25f, 0.125f);
    }

    public float opacity(float partialTick) {
        return Math.max(0.2f * (1.0f - (tickCount + partialTick) / LIFETIME), 0.0f);
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 motion = getDeltaMovement();
        Vec3 next = position().add(motion);
        boolean blocked = level().clip(new ClipContext(position(), next, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS;
        if (!level().isClientSide() && tickCount < LIFETIME - 4) {
            AABB area = getBoundingBox().inflate(radius(0.0f));
            if (breakGlass) {
                shatterGlass(area);
            }
            hitEntities(area, motion);
        }
        setPos(next.x, next.y, next.z);
        updateRotation();
        setDeltaMovement(motion.scale(0.99));
        if (!level().isClientSide() && (tickCount >= LIFETIME || blocked)) {
            discard();
        }
    }

    private void shatterGlass(AABB area) {
        Entity owner = getOwner();
        for (BlockPos pos : BlockPos.betweenClosed(Mth.floor(area.minX), Mth.floor(area.minY), Mth.floor(area.minZ),
                Mth.floor(area.maxX), Mth.floor(area.maxY), Mth.floor(area.maxZ))) {
            BlockState state = level().getBlockState(pos);
            String name = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(state.getBlock()).getPath();
            if (!name.contains("glass") || state.getDestroySpeed(level(), pos) < 0.0f
                    || owner instanceof Player player && !player.mayInteract(level(), pos)) {
                continue;
            }
            int chance = 10 * Mth.ceil(Math.sqrt(distanceToSqr(Vec3.atCenterOf(pos))));
            if (random.nextInt(Math.max(chance, 1)) == 0) {
                level().destroyBlock(pos, true, owner);
            }
        }
    }

    private void hitEntities(AABB area, Vec3 motion) {
        if (!(getOwner() instanceof LivingEntity owner)) {
            return;
        }
        float age = (float) tickCount / LIFETIME;
        for (Entity target : level().getEntities(owner, area, e -> !(e instanceof SonicWaveEntity))) {
            if (target instanceof LivingEntity living) {
                DamageSource source = new DamageSource(level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                        .getHolderOrThrow(ResourceKey.create(Registries.DAMAGE_TYPE,
                                new ResourceLocation("fiskheroes", "sonic"))), this, owner);
                CombatHelper.applyDamageProfile(owner, living, profile, 7.0f, 1.0f - age * 0.6f, Vec3.ZERO, 0.0f, source);
            }
            float mass = target.getBbWidth() * target.getBbWidth() * target.getBbHeight();
            float push = knockback / Mth.sqrt(Math.max(mass, 0.01f)) * (1.0f - age);
            target.setDeltaMovement(target.getDeltaMovement().add(motion.scale(push)));
            target.hurtMarked = true;
        }
    }

    @Override
    protected void defineSynchedData() {}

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
