package com.fiskmods.heroes.mixin.client;

import com.fiskmods.heroes.client.DisguiseSkins;
import com.fiskmods.heroes.common.hero.modifier.combat.ShapeShiftingModifier;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerMixin {
    @Inject(method = "getSkinTextureLocation", at = @At("HEAD"), cancellable = true)
    private void fiskheroes$disguiseSkin(CallbackInfoReturnable<ResourceLocation> cir) {
        String name = ShapeShiftingModifier.disguiseOf((AbstractClientPlayer) (Object) this);
        if (name != null) {
            cir.setReturnValue(DisguiseSkins.skin(name));
        }
    }

    @Inject(method = "getCloakTextureLocation", at = @At("HEAD"), cancellable = true)
    private void fiskheroes$disguiseCape(CallbackInfoReturnable<ResourceLocation> cir) {
        String name = ShapeShiftingModifier.disguiseOf((AbstractClientPlayer) (Object) this);
        if (name != null) {
            cir.setReturnValue(DisguiseSkins.cape(name));
        }
    }
}
