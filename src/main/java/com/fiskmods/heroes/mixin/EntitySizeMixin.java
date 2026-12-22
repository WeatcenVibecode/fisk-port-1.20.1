package com.fiskmods.heroes.mixin;

import com.fiskmods.heroes.common.hook.MixinHooks;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntitySizeMixin {

    @Shadow
    public abstract void refreshDimensions();

    @Unique
    private float fiskheroes$lastScale = 1.0f;

    @Unique
    private float fiskheroes$lastFlat = 1.0f;

    @Unique
    private float fiskheroes$lastShape = 17.0f;

    @Inject(method = "tick", at = @At("HEAD"))
    private void fiskheroes$onTickRefreshScale(CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (!(self instanceof LivingEntity)) {
            return;
        }
        float currentScale = MixinHooks.getScale(self);
        if (Math.abs(currentScale - this.fiskheroes$lastScale) > 1.0e-4f) {
            this.fiskheroes$lastScale = currentScale;
            this.refreshDimensions();
        }
        // Width and eye height change with the ceiling and rappel poses
        float shape = MixinHooks.getEyeFactor(self) + MixinHooks.getWidthFactor(self) * 16.0f;
        if (Math.abs(shape - this.fiskheroes$lastShape) > 1.0e-4f) {
            this.fiskheroes$lastShape = shape;
            this.refreshDimensions();
        }
        float flat = MixinHooks.getFlatFactor(self);
        if (Math.abs(flat - this.fiskheroes$lastFlat) > 1.0e-4f) {
            this.fiskheroes$lastFlat = flat;
            float height = self.getBbHeight();
            this.refreshDimensions();
            // Original PlayerSize.apply: in the air the body keeps its centre while the hitbox changes height.
            // Only the side that moves the player does this (the client is authoritative for players).
            if (!self.onGround() && self.level().isClientSide() && self.isControlledByLocalInstance()) {
                double shift = (height - self.getBbHeight()) / 2.0;
                if (self.level().noCollision(self, self.getBoundingBox().move(0.0, shift, 0.0))) {
                    self.setPos(self.getX(), self.getY() + shift, self.getZ());
                }
            }
        }
    }

    @Inject(method = "getDimensions", at = @At("RETURN"), cancellable = true)
    private void fiskheroes$onGetDimensions(Pose pose, CallbackInfoReturnable<EntityDimensions> cir) {
        Entity self = (Entity) (Object) this;
        float scale = MixinHooks.getScale(self);
        if (Math.abs(scale - 1.0f) > 1.0e-4f) {
            cir.setReturnValue(cir.getReturnValue().scale(scale));
        }
    }
}
