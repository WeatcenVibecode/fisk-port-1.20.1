package com.fiskmods.fisktag;

import com.fiskmods.heroes.FiskHeroesMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Client HUD overlay displaying FiskTag team scores, timer, weapon ammo/reload bar, and tag feed.
 */
@Mod.EventBusSubscriber(modid = FiskHeroesMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class FiskTagHudOverlay {
    private FiskTagHudOverlay() {}

    @SubscribeEvent
    public static void onRegisterGuiOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("fisktag_hud", (gui, guiGraphics, partialTick, screenWidth, screenHeight) ->
                render(guiGraphics, screenWidth, screenHeight));
    }

    private static void render(GuiGraphics graphics, int screenWidth, int screenHeight) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;

        ItemStack held = mc.player.getMainHandItem();
        boolean holdingWeapon = held.getItem() instanceof FiskTagWeaponItem;
        boolean matchActive = FiskTagClientState.isActive();
        if (!matchActive && !holdingWeapon) {
            return;
        }

        // Top-center match scoreboard & timer
        if (matchActive) {
            int cx = screenWidth / 2;
            int totalSeconds = Math.max(0, FiskTagClientState.getRemainingTicks() / 20);
            String timeText = String.format("%d:%02d", totalSeconds / 60, totalSeconds % 60);

            graphics.fill(cx - 88, 6, cx + 88, 28, 0x88000000);
            graphics.fill(cx - 86, 8, cx - 26, 26, 0x66FF3333);
            graphics.fill(cx + 26, 8, cx + 86, 26, 0x663355FF);

            graphics.drawCenteredString(mc.font, String.valueOf(FiskTagClientState.getRedScore()), cx - 56, 13, 0xFFFF6666);
            graphics.drawCenteredString(mc.font, timeText, cx, 13, 0xFFFFFFFF);
            graphics.drawCenteredString(mc.font, String.valueOf(FiskTagClientState.getBlueScore()), cx + 56, 13, 0xFF6688FF);

            String statsLine = String.format("K:%d D:%d PTS:%d",
                    FiskTagClientState.getKills(), FiskTagClientState.getDeaths(), FiskTagClientState.getPoints());
            graphics.drawCenteredString(mc.font, statsLine, cx, 31, FiskTagClientState.getTeam().getUiColor());

            if (!FiskTagClientState.getFeedMessage().isBlank()) {
                graphics.drawCenteredString(mc.font, FiskTagClientState.getFeedMessage(), cx, 42, 0xFFE5C158);
            }
        }

        // Bottom-right weapon ammo / reload indicator
        // Melee weapons have nothing to count
        if (holdingWeapon && !((FiskTagWeaponItem) held.getItem()).getDefinition(held).projectiles().isEmpty()) {
            FiskTagWeaponItem weaponItem = (FiskTagWeaponItem) held.getItem();
            FiskTagWeaponDef def = weaponItem.getDefinition(held);
            int ammo = FiskTagWeaponItem.getAmmo(held, def);
            int maxAmmo = Math.max(1, def.ammoCapacity());
            int reload = FiskTagWeaponItem.getReloadTicks(held);

            int boxX = screenWidth - 118;
            int boxY = screenHeight - 36;
            graphics.fill(boxX, boxY, boxX + 110, boxY + 28, 0x88000000);
            graphics.drawString(mc.font, weaponItem.getName(held).getString(), boxX + 6, boxY + 4, 0xFFFFFF, false);

            if (reload > 0) {
                graphics.drawString(mc.font, "Reloading...", boxX + 6, boxY + 15, 0xFFFFAA33, false);
            } else if (def.ammoCapacity() > 0) {
                int ammoColor = FiskTagClientState.getTeam().getAmmoColor();
                graphics.drawString(mc.font, "Ammo: " + ammo + "/" + maxAmmo, boxX + 6, boxY + 15, ammoColor, false);
            } else {
                graphics.drawString(mc.font, "Energy: INF", boxX + 6, boxY + 15, 0xFF65DAF2, false);
            }
        }
    }
}
