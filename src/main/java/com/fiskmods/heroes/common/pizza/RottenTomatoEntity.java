package com.fiskmods.heroes.common.pizza;

import com.fiskmods.heroes.common.block.BlocksItemsModule;
import com.fiskmods.heroes.common.entity.EntitiesWorldModule;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** Original {@code EntityRottenTomato}: a splat that shoves but does not hurt. */
public class RottenTomatoEntity extends ThrowableItemProjectile {
    public RottenTomatoEntity(EntityType<? extends RottenTomatoEntity> type, Level level) {
        super(type, level);
    }

    public RottenTomatoEntity(Level level, LivingEntity thrower) {
        super(EntitiesWorldModule.ROTTEN_TOMATO.get(), thrower, level);
    }

    @Override
    protected Item getDefaultItem() {
        return BlocksItemsModule.ROTTEN_TOMATO.get();
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        hit.getEntity().hurt(damageSources().thrown(this, getOwner()), 0.0f);
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (!level().isClientSide()) {
            level().broadcastEntityEvent(this, (byte) 3);
            discard();
        }
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == 3) {
            for (int i = 0; i < 8; i++) {
                level().addParticle(new ItemParticleOption(ParticleTypes.ITEM, getItem()), getX(), getY(), getZ(),
                        0.0, 0.0, 0.0);
            }
        }
    }
}
