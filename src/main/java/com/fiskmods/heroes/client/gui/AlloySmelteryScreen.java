package com.fiskmods.heroes.client.gui;

import com.fiskmods.heroes.common.block.alloy.AlloySmelteryBlockEntity;
import com.fiskmods.heroes.common.block.alloy.AlloySmelteryMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/** Original {@code GuiAlloySmeltery}. */
public class AlloySmelteryScreen extends AbstractContainerScreen<AlloySmelteryMenu> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation("fiskheroes", "textures/gui/container/alloy_smeltery.png");

    public AlloySmelteryScreen(AlloySmelteryMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 161;
        inventoryLabelY = imageHeight - 94;
    }

    @Override
    protected void init() {
        super.init();
        titleLabelX = (imageWidth - font.width(title)) / 2;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        int burn = menu.burn();
        if (burn > 0 && burn < AlloySmelteryBlockEntity.MAX_BURN) {
            int flame = burn * 13 / AlloySmelteryBlockEntity.MAX_BURN;
            graphics.blit(TEXTURE, leftPos + 85, topPos + 46 + 12 - flame, 176, 12 - flame, 14, flame + 1);
        }
        if (menu.fuel() > 0) {
            int bar = menu.fuel() * 17 / AlloySmelteryBlockEntity.MAX_FUEL;
            graphics.blit(TEXTURE, leftPos + 83, topPos + 63, 176, 14, bar + 1, 6);
        }
    }
}
