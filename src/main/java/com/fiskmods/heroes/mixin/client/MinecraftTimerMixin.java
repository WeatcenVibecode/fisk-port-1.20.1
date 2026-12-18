package com.fiskmods.heroes.mixin.client;

import com.fiskmods.heroes.client.hook.ClientMixinHooks;
import net.minecraft.client.Timer;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Timer.class)
public abstract class MinecraftTimerMixin {

    @Shadow
    public float tickDelta;

    @Inject(
            method = "advanceTime",
            at = @At(
                    value = "FIELD",
                    target = "Lnet/minecraft/client/Timer;lastMs:J",
                    opcode = Opcodes.PUTFIELD
            )
    )
    private void fiskheroes$applySlowMotionTickDelta(long timeMs, CallbackInfoReturnable<Integer> cir) {
        float factor = ClientMixinHooks.getLocalPlayerSlowMotionFactor();
        if (Math.abs(factor - 1.0f) > 1.0e-4f) {
            this.tickDelta *= factor;
        }
    }
}
