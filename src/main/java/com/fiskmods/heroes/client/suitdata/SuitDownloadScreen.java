package com.fiskmods.heroes.client.suitdata;

import com.fiskmods.heroes.common.network.ModNetwork;
import com.fiskmods.heroes.common.recipe.FabricatorNodeInfo;
import com.fiskmods.heroes.common.recipe.FabricatorRecipeRegistry;
import com.fiskmods.heroes.common.recipe.FabricatorUnlockManager;
import com.fiskmods.heroes.common.suitdata.SuitDownloadPacket;
import com.fiskmods.heroes.common.suitdata.SuitDriveItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** The unlocked suits, to be ticked for the drive in hand (original {@code GuiSuitDownload}). */
public class SuitDownloadScreen extends Screen {
    private static final int WIDTH = 200;
    private static final int ROWS = 10;
    private static final int ROW = 12;

    private final BlockPos pos;
    private final List<FabricatorNodeInfo> suits = new ArrayList<>();
    private final Set<ResourceLocation> chosen = new LinkedHashSet<>();
    private int scroll;

    private SuitDownloadScreen(BlockPos pos) {
        super(Component.translatable("block.fiskheroes.suit_database"));
        this.pos = pos;
    }

    public static void open(BlockPos pos) {
        Minecraft.getInstance().setScreen(new SuitDownloadScreen(pos));
    }

    @Override
    protected void init() {
        FabricatorRecipeRegistry.ensureLoaded();
        suits.clear();
        Set<ResourceLocation> unlocked = FabricatorUnlockManager.getUnlockedNodes(minecraft.player);
        for (FabricatorNodeInfo node : FabricatorRecipeRegistry.getSortedNodes()) {
            if (node.isSuitNode() && (minecraft.player.isCreative() || unlocked.contains(node.getSuitId()))) {
                suits.add(node);
            }
        }
        chosen.clear();
        chosen.addAll(SuitDriveItem.get(minecraft.player.getMainHandItem()));
        addRenderableWidget(Button.builder(Component.translatable("gui.suit_database.download"), button -> {
            ModNetwork.sendToServer(new SuitDownloadPacket(pos, new ArrayList<>(chosen)));
            onClose();
        }).bounds((width - WIDTH) / 2, top() + ROWS * ROW + 6, WIDTH, 20).build());
    }

    private int top() {
        return height / 2 - ROWS * ROW / 2 - 4;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        int left = (width - WIDTH) / 2;
        int top = top();
        graphics.fill(left - 4, top - 18, left + WIDTH + 4, top + ROWS * ROW + 30, 0xF0141820);
        graphics.renderOutline(left - 4, top - 18, WIDTH + 8, ROWS * ROW + 48, 0xFF38BDF8);
        graphics.drawCenteredString(font, title, width / 2, top - 13, 0xFFFFFF);
        if (suits.isEmpty()) {
            graphics.drawCenteredString(font, Component.translatable("gui.suit_database.none"), width / 2, top + 50, 0xAAAAAA);
        }
        for (int i = 0; i < ROWS && scroll + i < suits.size(); i++) {
            FabricatorNodeInfo node = suits.get(scroll + i);
            boolean on = chosen.contains(node.getSuitId());
            String name = Component.translatable(node.getDisplayNameKey()).getString();
            graphics.drawString(font, (on ? "[x] " : "[  ] ") + font.plainSubstrByWidth(name, WIDTH - 30), left + 2,
                    top + i * ROW + 2, on ? 0x4ADE80 : 0xCCCCCC);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int left = (width - WIDTH) / 2;
        int row = (int) Math.floor((mouseY - top()) / ROW);
        if (button == 0 && mouseX >= left && mouseX < left + WIDTH && row >= 0 && row < ROWS && scroll + row < suits.size()) {
            ResourceLocation id = suits.get(scroll + row).getSuitId();
            if (!chosen.remove(id)) {
                chosen.add(id);
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        scroll = Math.max(0, Math.min(Math.max(0, suits.size() - ROWS), scroll - (int) Math.signum(delta)));
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
