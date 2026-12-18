package com.fiskmods.heroes.mixin.client;

import com.fiskmods.heroes.client.hook.ClientMixinHooks;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SoundEngine.class)
public abstract class SoundEngineMixin {

    @Inject(method = "calculatePitch", at = @At("RETURN"), cancellable = true)
    private void fiskheroes$applySlowMotionPitch(SoundInstance sound, CallbackInfoReturnable<Float> cir) {
        float scale = ClientMixinHooks.getLocalPlayerSoundPitchScale();
        if (Math.abs(scale - 1.0f) > 1.0e-4f) {
            cir.setReturnValue(Mth.clamp(cir.getReturnValue() * scale, 0.25f, 2.0f));
        }
    }
}
