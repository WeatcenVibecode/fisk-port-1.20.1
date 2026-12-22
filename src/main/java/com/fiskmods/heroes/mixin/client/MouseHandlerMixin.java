package com.fiskmods.heroes.mixin.client;

import com.fiskmods.heroes.client.WebClient;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Upside down on a ceiling or a rappel line, the mouse turns the other way round. */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
    private static final String TURN = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V";

    @ModifyArg(method = "turnPlayer", at = @At(value = "INVOKE", target = TURN), index = 0)
    private double fiskheroes$invertYaw(double yaw) {
        return WebClient.isViewInverted() ? -yaw : yaw;
    }

    @ModifyArg(method = "turnPlayer", at = @At(value = "INVOKE", target = TURN), index = 1)
    private double fiskheroes$invertPitch(double pitch) {
        return WebClient.isViewInverted() ? -pitch : pitch;
    }
}
