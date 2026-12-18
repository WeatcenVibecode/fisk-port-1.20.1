package com.fiskmods.heroes.mixin;

import com.fiskmods.heroes.common.hook.MixinHooks;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityWallCrawlMixin {

    @Shadow
    protected boolean jumping;

    @Inject(method = "onClimbable", at = @At("HEAD"), cancellable = true)
    private void fiskheroes$onClimbable(CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (MixinHooks.canWallClimb(self)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "handleOnClimbable", at = @At("RETURN"), cancellable = true)
    private void fiskheroes$onHandleOnClimbable(Vec3 motion, CallbackInfoReturnable<Vec3> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!MixinHooks.canWallClimb(self)) {
            return;
        }
        self.resetFallDistance();
        Vec3 current = cir.getReturnValue();
        if (self.isSuppressingSlidingDownLadder() && current.y < 0.0) {
            cir.setReturnValue(new Vec3(current.x, 0.0, current.z));
        } else if ((self.horizontalCollision || this.jumping) && current.y < 0.22) {
            cir.setReturnValue(new Vec3(current.x, 0.22, current.z));
        }
    }
}
