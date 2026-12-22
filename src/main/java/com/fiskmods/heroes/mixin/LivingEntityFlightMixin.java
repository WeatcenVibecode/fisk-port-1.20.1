package com.fiskmods.heroes.mixin;

import com.fiskmods.heroes.common.flight.ControlledFlight;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Original {@code ASMHooks.moveEntityWithHeading} hook: lets {@code controlled_flight} replace {@code LivingEntity.travel}. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityFlightMixin {

    @Inject(method = "travel", at = @At("HEAD"), cancellable = true)
    private void fiskheroes$travel(Vec3 input, CallbackInfo ci) {
        // Original order in ASMHooks.moveEntityWithHeading: gliding, controlled flight, wall crawling
        if (com.fiskmods.heroes.common.flight.Gliding.travel((LivingEntity) (Object) this)
                || ControlledFlight.travel((LivingEntity) (Object) this, input)
                || com.fiskmods.heroes.common.flight.CeilingCrawl.travel((LivingEntity) (Object) this)) {
            ci.cancel();
        }
    }
}
