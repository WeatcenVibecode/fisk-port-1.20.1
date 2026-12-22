package com.fiskmods.heroes.mixin;

import com.fiskmods.heroes.common.hook.MixinHooks;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Player overrides {@code getDimensions} and {@code getStandingEyeHeight} without
 * delegating to {@code super}, so size scaling must apply here as well as {@link EntitySizeMixin}.
 */
@Mixin(Player.class)
public abstract class PlayerSizeMixin {

    @Inject(method = "getDimensions", at = @At("RETURN"), cancellable = true)
    private void fiskheroes$onPlayerGetDimensions(Pose pose, CallbackInfoReturnable<EntityDimensions> cir) {
        Player self = (Player) (Object) this;
        float scale = MixinHooks.getScale(self);
        float flat = MixinHooks.getFlatFactor(self);
        if (Math.abs(scale - 1.0f) > 1.0e-4f || flat < 1.0f) {
            cir.setReturnValue(cir.getReturnValue().scale(scale, scale * flat));
        }
    }

    @Inject(method = "getStandingEyeHeight", at = @At("RETURN"), cancellable = true)
    private void fiskheroes$onPlayerGetStandingEyeHeight(
            Pose pose,
            EntityDimensions dimensions,
            CallbackInfoReturnable<Float> cir
    ) {
        Player self = (Player) (Object) this;
        float scale = MixinHooks.getScale(self) * MixinHooks.getFlatFactor(self);
        if (Math.abs(scale - 1.0f) > 1.0e-4f) {
            cir.setReturnValue(cir.getReturnValue() * scale);
        }
    }
}
