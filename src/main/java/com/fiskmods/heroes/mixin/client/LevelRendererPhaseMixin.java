package com.fiskmods.heroes.mixin.client;

import com.fiskmods.heroes.common.hook.MixinHooks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Inside a wall an intangible body still sees the world: chunks are not culled from within blocks. */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererPhaseMixin {
    @ModifyVariable(method = "setupRender", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private boolean fiskheroes$seeThroughWalls(boolean spectator) {
        return spectator || Minecraft.getInstance().player != null && MixinHooks.isIntangible(Minecraft.getInstance().player);
    }
}
