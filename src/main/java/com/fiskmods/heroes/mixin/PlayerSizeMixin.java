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
        float wide = MixinHooks.getWidthFactor(self);
        // Hanging from a ceiling the height stays the standing one (1.7.10 had no crouched hitbox to shrink into)
        boolean hanging = pose != Pose.SLEEPING && MixinHooks.isCeilingCrawling(self);
        if (hanging || Math.abs(scale - 1.0f) > 1.0e-4f || flat < 1.0f || wide != 1.0f) {
            EntityDimensions base = hanging ? Player.STANDING_DIMENSIONS : cir.getReturnValue();
            cir.setReturnValue(base.scale(scale * wide, scale * flat));
        }
    }

    @Inject(method = "getStandingEyeHeight", at = @At("RETURN"), cancellable = true)
    private void fiskheroes$onPlayerGetStandingEyeHeight(
            Pose pose,
            EntityDimensions dimensions,
            CallbackInfoReturnable<Float> cir
    ) {
        Player self = (Player) (Object) this;
        float scale = MixinHooks.getScale(self) * MixinHooks.getEyeFactor(self);
        if (pose != Pose.SLEEPING && MixinHooks.isCeilingCrawling(self)) {
            cir.setReturnValue(1.62f * scale);
        } else if (Math.abs(scale - 1.0f) > 1.0e-4f) {
            cir.setReturnValue(cir.getReturnValue() * scale);
        }
    }
}
