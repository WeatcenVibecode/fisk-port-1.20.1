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
