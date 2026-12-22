package com.fiskmods.heroes.mixin.client;

import com.fiskmods.heroes.client.HeroCamera;
import com.fiskmods.heroes.client.WebClient;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** The mouse in boosted flight, and upside down on a ceiling or a rappel line, where it turns the other way round. */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
    private static final String TURN = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V";

    @ModifyArg(method = "turnPlayer", at = @At(value = "INVOKE", target = TURN), index = 0)
    private double fiskheroes$invertYaw(double yaw) {
        double turned = HeroCamera.mouseYaw(yaw) * com.fiskmods.fisktag.client.weapon.WeaponClientEvents.scopeMouseFactor();
        return WebClient.isViewInverted() ? -turned : turned;
    }

    @ModifyArg(method = "turnPlayer", at = @At(value = "INVOKE", target = TURN), index = 1)
    private double fiskheroes$invertPitch(double pitch) {
        double turned = HeroCamera.mousePitch(pitch) * com.fiskmods.fisktag.client.weapon.WeaponClientEvents.scopeMouseFactor();
        return WebClient.isViewInverted() ? -turned : turned;
    }
}
