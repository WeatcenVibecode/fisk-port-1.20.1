package com.fiskmods.heroes.common.spell;

import com.fiskmods.heroes.common.data.HeroDataProvider;
import com.fiskmods.heroes.common.hero.DamageProfile;
import com.fiskmods.heroes.common.hero.modifier.combat.CombatHelper;
import com.fiskmods.heroes.common.hero.modifier.combat.ShieldModifier;
import com.google.gson.JsonObject;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;

/** Original {@code EntitySpellWhip}: a burning line that holds the first body it meets; a swing yanks it closer. */
public class SpellWhipEntity extends ThrowableProjectile {
    private static final EntityDataAccessor<Integer> CASTER =
            SynchedEntityData.defineId(SpellWhipEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> HOOKED =
            SynchedEntityData.defineId(SpellWhipEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> PULLING =
            SynchedEntityData.defineId(SpellWhipEntity.class, EntityDataSerializers.BOOLEAN);

    public float stretch;
    public float prevStretch;
    public float whipPull;
    public float prevWhipPull;
    private int burnFrequency = 20;
    @Nullable
    private DamageProfile damageProfile;
    @Nullable
    private DamageProfile burnProfile;

    public SpellWhipEntity(EntityType<? extends SpellWhipEntity> type, Level level) {
        super(type, level);
        noCulling = true;
    }

    static SpellWhipEntity create(LivingEntity caster, Spells.Spell spell) {
        SpellWhipEntity whip = new SpellWhipEntity(SpellEntities.WHIP.get(), caster.level());
        whip.setOwner(caster);
        whip.entityData.set(CASTER, caster.getId());
        whip.setPos(caster.getX(), caster.getEyeY() - 0.1, caster.getZ());
        whip.shoot(caster.getLookAngle().x, caster.getLookAngle().y, caster.getLookAngle().z, 2.5f, 1.0f);
        whip.damageProfile = CombatHelper.getDamageProfile(spell.config(), "whip");
        JsonObject burn = CombatHelper.getObject(spell.config(), "whipBurn");
        if (burn != null) {
            whip.burnFrequency = Math.max(1, CombatHelper.getInt(burn, "frequency", 20));
            whip.burnProfile = CombatHelper.getDamageProfile(burn, "whip_burn");
        }
        return whip;
    }

    @Nullable
    public LivingEntity caster() {
        return level().getEntity(entityData.get(CASTER)) instanceof LivingEntity living ? living : null;
    }

    @Nullable
    public Entity hooked() {
        int id = entityData.get(HOOKED);
        return id < 0 ? null : level().getEntity(id);
    }

    @Override
    protected float getGravity() {
        return 0.025f;
    }

    @Override
    public void tick() {
        Entity hooked = hooked();
        if (hooked == null) {
            super.tick();
        } else {
            baseTick();
        }
        if (isRemoved()) {
            return;
        }
        prevStretch = stretch;
        prevWhipPull = whipPull;
        LivingEntity caster = caster();
        if (hooked != null && stretch < 1.0f) {
            stretch += 0.5f;
        }
        if (caster == null || whipPull >= 1.0f) {
            if (!level().isClientSide()) {
                discard();
            }
            return;
        }
        if (whipPull > 0.0f || entityData.get(PULLING) || caster.swinging && tickCount > 10) {
            whipPull += 0.25f;
        }
        if (hooked != null && caster.swinging && caster.swingTime == 0) {
            Vec3 pull = caster.position().subtract(position()).normalize();
            hooked.setDeltaMovement(hooked.getDeltaMovement().add(pull.x * 2.0, pull.y / 2.0, pull.z * 2.0));
            hooked.hurtMarked = true;
        }
        if (!level().isClientSide()) {
            if (hooked != null) {
                if (tickCount % burnFrequency == 0 && hooked instanceof LivingEntity living) {
                    living.invulnerableTime = 0;
                    CombatHelper.applyDamageProfile(Spells.real(caster), living, burnProfile, 0.5f, 1.0f, Vec3.ZERO, 0.0f,
                            Spells.damage(Spells.real(caster)));
                }
                hooked.setDeltaMovement(hooked.getDeltaMovement().multiply(0.5, 1.0, 0.5));
                hooked.hurtMarked = true;
            }
            boolean blocking = HeroDataProvider.get(caster).map(d -> d.getBoolean(ShieldModifier.KEY_BLOCKING)).orElse(false);
            if (!caster.isAlive() || distanceToSqr(caster) > 1024.0 || !caster.getMainHandItem().isEmpty() || blocking) {
                retract();
            }
        }
        if (hooked != null) {
            if (hooked.isAlive()) {
                setPos(hooked.getX(), hooked.getY() + hooked.getBbHeight() / 2.0, hooked.getZ());
            } else if (!level().isClientSide()) {
                entityData.set(HOOKED, -1);
                retract();
            }
        }
    }

    private void retract() {
        entityData.set(PULLING, true);
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        if (!super.canHitEntity(entity)) {
            return false;
        }
        LivingEntity caster = caster();
        return caster == null || !(entity instanceof LivingEntity living) || Spells.real(living) != Spells.real(caster);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        if (level().isClientSide() || hooked() != null) {
            return;
        }
        Entity entity = result.getEntity();
        LivingEntity caster = caster();
        entityData.set(HOOKED, entity.getId());
        setDeltaMovement(Vec3.ZERO);
        if (entity instanceof LivingEntity living && caster != null) {
            CombatHelper.applyDamageProfile(Spells.real(caster), living, damageProfile, 5.0f, 1.0f, caster.getLookAngle(), 0.0f,
                    Spells.damage(Spells.real(caster)));
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        setDeltaMovement(Vec3.ZERO);
        if (!level().isClientSide()) {
            retract();
        }
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(CASTER, -1);
        entityData.define(HOOKED, -1);
        entityData.define(PULLING, false);
    }

    /** The box is tiny but what is drawn reaches far. */
    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 16384.0;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
