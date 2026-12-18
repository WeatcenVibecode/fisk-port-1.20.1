package com.fiskmods.heroes.client.gui.fabricator;

import com.fiskmods.heroes.FiskHeroesMod;
import com.fiskmods.heroes.common.container.DisplayStandMenu;
import com.fiskmods.heroes.common.container.FabricatorActionPacket;
import com.fiskmods.heroes.common.network.ModNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/**
 * Client screen for Suit Display Stand and Display Case blocks.
 */
public class DisplayStandScreen extends AbstractContainerScreen<DisplayStandMenu> {
    private static final ResourceLocation ZERO_TARGET = ResourceLocation.tryBuild(FiskHeroesMod.MOD_ID, "display");

    public DisplayStandScreen(DisplayStandMenu menu, Inventory playerInv, Component title) {
        super(menu, playerInv, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
    }

    @Override
    protected void init() {
        super.init();
        addRenderableWidget(Button.builder(Component.literal("Swap Suit"), btn ->
                ModNetwork.sendToServer(new FabricatorActionPacket(
                        FabricatorActionPacket.Action.DISPLAY_SWAP_SUIT, menu.getBlockPos(), ZERO_TARGET)))
                .bounds(leftPos + 114, topPos + 19, 54, 18).build());

        addRenderableWidget(Button.builder(Component.literal("Rotate"), btn ->
                ModNetwork.sendToServer(new FabricatorActionPacket(
                        FabricatorActionPacket.Action.DISPLAY_ROTATE, menu.getBlockPos(), ZERO_TARGET)))
                .bounds(leftPos + 114, topPos + 45, 54, 18).build());
    }

    @Override
    protected void renderBg(GuiGraphics gfx, float partialTick, int mouseX, int mouseY) {
        gfx.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xFF141820);
        gfx.renderOutline(leftPos, topPos, imageWidth, imageHeight, 0xFF38BDF8);

        for (Slot slot : menu.slots) {
            int sx = leftPos + slot.x - 1;
            int sy = topPos + slot.y - 1;
            gfx.fill(sx, sy, sx + 18, sy + 18, 0xFF1E293B);
            gfx.renderOutline(sx, sy, 18, 18, slot.index < 6 ? 0xFF38BDF8 : 0xFF475569);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics gfx, int mouseX, int mouseY) {
        gfx.drawString(this.font, this.title, 8, 6, 0xFFE2E8F0, false);
        gfx.drawString(this.font, "Armor", 8, 24, 0xFF94A3B8, false);
        gfx.drawString(this.font, "Gear", 8, 50, 0xFF94A3B8, false);
        gfx.drawString(this.font, this.playerInventoryTitle, 8, 72, 0xFF94A3B8, false);
    }

    @Override
    public void render(GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
        renderBackground(gfx);
        super.render(gfx, mouseX, mouseY, partialTick);
        renderTooltip(gfx, mouseX, mouseY);
    }
}
