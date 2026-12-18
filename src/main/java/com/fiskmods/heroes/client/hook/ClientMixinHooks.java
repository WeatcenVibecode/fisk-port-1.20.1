package com.fiskmods.heroes.client.hook;

import com.fiskmods.heroes.common.hook.MixinHooks;
import net.minecraft.client.Minecraft;

/**
 * Client-only bridge for {@link MixinHooks} used by timer and sound mixins.
 */
public final class ClientMixinHooks {
    private ClientMixinHooks() {}

    public static float getLocalPlayerSlowMotionFactor() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null) {
            return 1.0f;
        }
        return MixinHooks.getSlowMotionFactor(mc.player);
    }

    public static float getLocalPlayerSoundPitchScale() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null) {
            return 1.0f;
        }
        return MixinHooks.getSoundPitchScale(mc.player);
    }
}
