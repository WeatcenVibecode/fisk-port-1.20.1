package com.fiskmods.heroes.mixin;

import com.fiskmods.heroes.common.hook.MixinHooks;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityIntangibilityMixin {

    @Inject(method = "canCollideWith", at = @At("HEAD"), cancellable = true)
    private void fiskheroes$onCanCollideWith(Entity other, CallbackInfoReturnable<Boolean> cir) {
        Entity self = (Entity) (Object) this;
        if (MixinHooks.isIntangible(self) || MixinHooks.isIntangible(other)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "canBeCollidedWith", at = @At("HEAD"), cancellable = true)
    private void fiskheroes$onCanBeCollidedWith(CallbackInfoReturnable<Boolean> cir) {
        if (MixinHooks.isIntangible((Entity) (Object) this)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "canBeHitByProjectile", at = @At("HEAD"), cancellable = true)
    private void fiskheroes$onCanBeHitByProjectile(CallbackInfoReturnable<Boolean> cir) {
        if (MixinHooks.isIntangible((Entity) (Object) this)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "isPushable", at = @At("HEAD"), cancellable = true)
    private void fiskheroes$onIsPushable(CallbackInfoReturnable<Boolean> cir) {
        if (MixinHooks.isIntangible((Entity) (Object) this)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "push(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true)
    private void fiskheroes$onPush(Entity other, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (MixinHooks.isIntangible(self) || MixinHooks.isIntangible(other)) {
            ci.cancel();
        }
    }

    @Inject(method = "isInWall", at = @At("HEAD"), cancellable = true)
    private void fiskheroes$onIsInWall(CallbackInfoReturnable<Boolean> cir) {
        if (MixinHooks.isIntangible((Entity) (Object) this)) {
            cir.setReturnValue(false);
        }
    }
}
