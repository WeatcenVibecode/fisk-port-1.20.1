package com.fiskmods.heroes.client.gui.fabricator;

import com.fiskmods.heroes.common.container.FabricatorActionPacket;
import com.fiskmods.heroes.common.container.SuitFabricatorMenu;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroRegistry;
import com.fiskmods.heroes.common.network.ModNetwork;
import com.fiskmods.heroes.common.recipe.FabricatorNodeInfo;
import com.fiskmods.heroes.common.recipe.FabricatorRecipeRegistry;
import com.fiskmods.heroes.common.recipe.FabricatorUnlockManager;
import com.fiskmods.heroes.common.recipe.SuitFabricatorRecipe;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import org.lwjgl.glfw.GLFW;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Client screen for the Suit Fabricator and Cosmic Suit Fabricator.
 * Displays all 102 fabricator nodes, unlock requirements/costs, suit recipes, and craft/unlock controls.
 */
public class SuitFabricatorScreen extends AbstractContainerScreen<SuitFabricatorMenu> {
    private static final int LIST_X = 6;
    private static final int LIST_Y = 50;
    private static final int LIST_W = 96;
    private static final int ROW_H = 13;
    private static final int VISIBLE_ROWS = 13;

    private enum FilterMode {
        ALL("All"),
        SUITS("Suits"),
        TECH("Tech"),
        COSMIC("Cosmic");

        final String label;
        FilterMode(String label) { this.label = label; }
        FilterMode next() {
            FilterMode[] vals = values();
            return vals[(ordinal() + 1) % vals.length];
        }
    }

    private EditBox searchBox;
    private Button filterButton;
    private Button unlockButton;
    private Button fabricateButton;
    private Button autoFillButton;

    private FilterMode filterMode = FilterMode.ALL;
    private final List<FabricatorNodeInfo> filteredNodes = new ArrayList<>();
    private int scrollOffset = 0;
    @Nullable
    private ResourceLocation selectedNodeId;

    public SuitFabricatorScreen(SuitFabricatorMenu menu, Inventory playerInv, Component title) {
        super(menu, playerInv, title);
        this.imageWidth = 278;
        this.imageHeight = 230;
        this.inventoryLabelX = 108;
        this.inventoryLabelY = 140;
    }

    @Override
    protected void init() {
        super.init();
        FabricatorRecipeRegistry.ensureLoaded();

        this.searchBox = new EditBox(this.font, leftPos + LIST_X, topPos + 18, LIST_W, 13, Component.literal("Search"));
        this.searchBox.setMaxLength(40);
        this.searchBox.setResponder(s -> rebuildFilteredList());
        addRenderableWidget(this.searchBox);

        this.filterButton = Button.builder(Component.literal("Filter: " + filterMode.label), btn -> {
            filterMode = filterMode.next();
            btn.setMessage(Component.literal("Filter: " + filterMode.label));
            rebuildFilteredList();
        }).bounds(leftPos + LIST_X, topPos + 33, LIST_W, 14).build();
        addRenderableWidget(this.filterButton);

        this.unlockButton = Button.builder(Component.translatable("gui.suit_database.unlock"), btn -> {
            if (selectedNodeId != null) {
                ModNetwork.sendToServer(new FabricatorActionPacket(
                        FabricatorActionPacket.Action.UNLOCK_NODE, menu.getBlockPos(), selectedNodeId));
            }
        }).bounds(leftPos + 108, topPos + 78, 52, 16).build();
        addRenderableWidget(this.unlockButton);

        this.fabricateButton = Button.builder(Component.translatable("gui.suit_fabricator.print"), btn -> {
            if (selectedNodeId != null) {
                FabricatorNodeInfo node = FabricatorRecipeRegistry.getNode(selectedNodeId);
                ResourceLocation target = (node != null && node.getSuitId() != null) ? node.getSuitId() : selectedNodeId;
                ModNetwork.sendToServer(new FabricatorActionPacket(
                        FabricatorActionPacket.Action.FABRICATE_SUIT, menu.getBlockPos(), target));
            }
        }).bounds(leftPos + 163, topPos + 78, 58, 16).build();
        addRenderableWidget(this.fabricateButton);

        this.autoFillButton = Button.builder(Component.literal("Fill"), btn -> {
            if (selectedNodeId != null) {
                ModNetwork.sendToServer(new FabricatorActionPacket(
                        FabricatorActionPacket.Action.AUTO_FILL, menu.getBlockPos(), selectedNodeId));
            }
        }).bounds(leftPos + 224, topPos + 78, 44, 16).build();
        addRenderableWidget(this.autoFillButton);

        rebuildFilteredList();
    }

    private void rebuildFilteredList() {
        filteredNodes.clear();
        String query = searchBox != null ? searchBox.getValue().trim().toLowerCase(Locale.ROOT) : "";
        for (FabricatorNodeInfo node : FabricatorRecipeRegistry.getSortedNodes()) {
            boolean matchesFilter = switch (filterMode) {
                case ALL -> true;
                case SUITS -> node.isSuitNode();
                case TECH -> !node.isSuitNode();
                case COSMIC -> node.isCosmicRequired();
            };
            if (!matchesFilter) continue;

            if (!query.isEmpty()) {
                String label = Component.translatable(node.getDisplayNameKey()).getString().toLowerCase(Locale.ROOT);
                String idStr = node.getId().toString().toLowerCase(Locale.ROOT);
                if (!label.contains(query) && !idStr.contains(query)) {
                    continue;
                }
            }
            filteredNodes.add(node);
        }

        scrollOffset = Math.max(0, Math.min(scrollOffset, Math.max(0, filteredNodes.size() - VISIBLE_ROWS)));
        if (selectedNodeId == null && !filteredNodes.isEmpty()) {
            selectedNodeId = filteredNodes.get(0).getId();
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (searchBox != null) {
            searchBox.tick();
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (searchBox != null && searchBox.isFocused()) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                searchBox.setFocused(false);
                return true;
            }
            return searchBox.keyPressed(keyCode, scanCode, modifiers);
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (mouseX >= leftPos + LIST_X && mouseX <= leftPos + LIST_X + LIST_W
                && mouseY >= topPos + LIST_Y && mouseY <= topPos + LIST_Y + VISIBLE_ROWS * ROW_H) {
            int maxScroll = Math.max(0, filteredNodes.size() - VISIBLE_ROWS);
            scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset - (int) Math.signum(delta)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0
                && mouseX >= leftPos + LIST_X && mouseX <= leftPos + LIST_X + LIST_W
                && mouseY >= topPos + LIST_Y && mouseY <= topPos + LIST_Y + VISIBLE_ROWS * ROW_H) {
            int row = (int) ((mouseY - (topPos + LIST_Y)) / ROW_H);
            int idx = scrollOffset + row;
            if (idx >= 0 && idx < filteredNodes.size()) {
                selectedNodeId = filteredNodes.get(idx).getId();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void renderBg(GuiGraphics gfx, float partialTick, int mouseX, int mouseY) {
        boolean cosmic = menu.isCosmic();
        int border = cosmic ? 0xFFA855F7 : 0xFF38BDF8;
        int panelBg = 0xFF141820;
        int subBg = 0xFF0D1017;

        // Outer frame
        gfx.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, panelBg);
        gfx.renderOutline(leftPos, topPos, imageWidth, imageHeight, border);

        // Node list background
        gfx.fill(leftPos + LIST_X, topPos + LIST_Y, leftPos + LIST_X + LIST_W, topPos + LIST_Y + VISIBLE_ROWS * ROW_H, subBg);
        gfx.renderOutline(leftPos + LIST_X, topPos + LIST_Y, LIST_W, VISIBLE_ROWS * ROW_H, 0xFF334155);

        // Details box background
        gfx.fill(leftPos + 108, topPos + 18, leftPos + 270, topPos + 75, subBg);
        gfx.renderOutline(leftPos + 108, topPos + 18, 162, 57, 0xFF334155);

        // Slot frames
        for (Slot slot : menu.slots) {
            int sx = leftPos + slot.x - 1;
            int sy = topPos + slot.y - 1;
            gfx.fill(sx, sy, sx + 18, sy + 18, 0xFF1E293B);
            gfx.renderOutline(sx, sy, 18, 18, slot.index < SuitFabricatorMenu.MACHINE_SLOTS ? border : 0xFF475569);
        }

        // Render visible nodes
        Set<ResourceLocation> unlocked = minecraft != null && minecraft.player != null
                ? FabricatorUnlockManager.getUnlockedNodes(minecraft.player)
                : Set.of();

        for (int row = 0; row < VISIBLE_ROWS; row++) {
            int idx = scrollOffset + row;
            if (idx >= filteredNodes.size()) break;
            FabricatorNodeInfo node = filteredNodes.get(idx);
            int ry = topPos + LIST_Y + row * ROW_H;
            boolean selected = node.getId().equals(selectedNodeId);
            boolean isUnlocked = unlocked.contains(node.getId());
            boolean reqsMet = FabricatorUnlockManager.arePrerequisitesMet(node, unlocked);

            if (selected) {
                gfx.fill(leftPos + LIST_X + 1, ry, leftPos + LIST_X + LIST_W - 1, ry + ROW_H, 0xFF1E3A5F);
            }

            int color = isUnlocked ? 0xFF4ADE80 : (reqsMet ? 0xFFFACC15 : 0xFF94A3B8);
            String prefix = isUnlocked ? "+ " : (node.isCosmicRequired() ? "* " : "- ");
            String name = prefix + Component.translatable(node.getDisplayNameKey()).getString();
            String clipped = this.font.plainSubstrByWidth(name, LIST_W - 6);
            gfx.drawString(this.font, clipped, leftPos + LIST_X + 3, ry + 3, color, false);
        }

        // Selected node details
        renderSelectedDetails(gfx, unlocked, cosmic);
    }

    private void renderSelectedDetails(GuiGraphics gfx, Set<ResourceLocation> unlocked, boolean cosmicMachine) {
        FabricatorNodeInfo node = selectedNodeId != null ? FabricatorRecipeRegistry.getNode(selectedNodeId) : null;
        if (node == null) {
            gfx.drawString(this.font, "Select a node", leftPos + 112, topPos + 23, 0xFF94A3B8, false);
            unlockButton.active = false;
            fabricateButton.active = false;
            autoFillButton.active = false;
            return;
        }

        boolean isUnlocked = unlocked.contains(node.getId());
        boolean reqsMet = FabricatorUnlockManager.arePrerequisitesMet(node, unlocked);
        unlockButton.active = !isUnlocked && (reqsMet || (minecraft != null && minecraft.player != null && minecraft.player.isCreative()));

        SuitFabricatorRecipe recipe = node.getSuitId() != null ? FabricatorRecipeRegistry.getRecipeForSuit(node.getSuitId()) : null;
        fabricateButton.active = recipe != null && (isUnlocked || (minecraft != null && minecraft.player != null && minecraft.player.isCreative()));
        autoFillButton.active = recipe != null || node.getTutridiumCost() > 0 || node.getIridGoldCost() > 0;

        int x = leftPos + 112;
        int y = topPos + 21;
        String titleStr = Component.translatable(node.getDisplayNameKey()).getString();
        gfx.drawString(this.font, this.font.plainSubstrByWidth(titleStr, 154), x, y, 0xFFFFFFFF, false);
        y += 10;

        Hero hero = node.getSuitId() != null ? HeroRegistry.get(node.getSuitId()) : null;
        String status = isUnlocked ? "Unlocked" : (reqsMet ? "Ready to Unlock" : "Locked (" + node.getRequirements().size() + " reqs)");
        if (hero != null) {
            status = "Tier " + hero.getTier() + " | " + status;
        }
        gfx.drawString(this.font, this.font.plainSubstrByWidth(status, 154), x, y, isUnlocked ? 0xFF4ADE80 : 0xFFFACC15, false);
        y += 10;

        if (node.isCosmicRequired() && !cosmicMachine) {
            gfx.drawString(this.font, "Requires Cosmic Fabricator", x, y, 0xFFF87171, false);
            y += 10;
        }

        if (!isUnlocked && (node.getTutridiumCost() > 0 || node.getIridGoldCost() > 0 || node.getXpLevelsCost() > 0)) {
            String costLine = String.format("Unlock: %d Tutr, %d Irid, %d XP",
                    node.getTutridiumCost(), node.getIridGoldCost(), node.getXpLevelsCost());
            gfx.drawString(this.font, this.font.plainSubstrByWidth(costLine, 154), x, y, 0xFF93C5FD, false);
            y += 10;
        }

        if (recipe != null) {
            StringBuilder sb = new StringBuilder("Craft: ");
            boolean first = true;
            for (Map.Entry<ResourceLocation, Integer> e : recipe.getItemCosts().entrySet()) {
                if (!first) sb.append(", ");
                sb.append(e.getValue()).append("x ").append(e.getKey().getPath().replace('_', ' '));
                first = false;
            }
            gfx.drawString(this.font, this.font.plainSubstrByWidth(sb.toString(), 154), x, y, 0xFFCBD5E1, false);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics gfx, int mouseX, int mouseY) {
        gfx.drawString(this.font, this.title, 8, 6, 0xFFE2E8F0, false);
        gfx.drawString(this.font, "In", 108, 91, 0xFF94A3B8, false);
        gfx.drawString(this.font, "Out", 108, 115, 0xFF94A3B8, false);
        gfx.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0xFF94A3B8, false);
    }

    @Override
    public void render(GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
        renderBackground(gfx);
        super.render(gfx, mouseX, mouseY, partialTick);
        renderTooltip(gfx, mouseX, mouseY);
    }
}
