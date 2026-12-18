package com.fiskmods.heroes.mixin;

import com.fiskmods.heroes.common.hook.MixinHooks;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityIntangibilityMixin {

    @Inject(method = "isPushable", at = @At("HEAD"), cancellable = true)
    private void fiskheroes$onLivingIsPushable(CallbackInfoReturnable<Boolean> cir) {
        if (MixinHooks.isIntangible((LivingEntity) (Object) this)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "doPush", at = @At("HEAD"), cancellable = true)
    private void fiskheroes$onDoPush(Entity other, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (MixinHooks.isIntangible(self) || MixinHooks.isIntangible(other)) {
            ci.cancel();
        }
    }
}
