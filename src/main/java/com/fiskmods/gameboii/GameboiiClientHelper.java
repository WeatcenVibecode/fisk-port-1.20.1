package com.fiskmods.gameboii;

import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Client-only bridge opening {@link GameboiiScreen} without touching Screen classes on dedicated servers.
 */
@OnlyIn(Dist.CLIENT)
public final class GameboiiClientHelper {
    private GameboiiClientHelper() {}

    public static void openConsole(ItemStack consoleStack, String cartridgeId) {
        Minecraft.getInstance().setScreen(new GameboiiScreen(consoleStack, cartridgeId));
    }
}
