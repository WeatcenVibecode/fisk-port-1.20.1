package com.fiskmods.heroes.mixin.client;

import com.fiskmods.heroes.common.hook.MixinHooks;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Camera.class)
public abstract class CameraScaleMixin {

    @Shadow
    private Entity entity;

    @ModifyVariable(method = "getMaxZoom", at = @At("HEAD"), argsOnly = true)
    private double fiskheroes$scaleThirdPersonDistance(double startingDistance) {
        if (this.entity == null) {
            return startingDistance;
        }
        float scale = MixinHooks.getScale(this.entity);
        if (Math.abs(scale - 1.0f) > 1.0e-4f) {
            return startingDistance * scale;
        }
        return startingDistance;
    }
}
