package com.fiskmods.heroes.mixin;

import com.fiskmods.heroes.common.hook.MixinHooks;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Original {@code ModifierFireResistance}: how long a suit keeps its wearer from catching fire. */
@Mixin(Player.class)
public abstract class PlayerFireMixin {
    @Inject(method = "getFireImmuneTicks", at = @At("RETURN"), cancellable = true)
    private void fiskheroes$fireResistance(CallbackInfoReturnable<Integer> cir) {
        int ticks = MixinHooks.fireResistanceTicks((Player) (Object) this);
        if (ticks > cir.getReturnValue()) {
            cir.setReturnValue(ticks);
        }
    }
}
