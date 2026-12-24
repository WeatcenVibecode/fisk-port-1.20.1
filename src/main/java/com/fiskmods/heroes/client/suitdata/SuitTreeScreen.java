package com.fiskmods.heroes.client.suitdata;

import com.fiskmods.heroes.common.container.FabricatorActionPacket;
import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroRegistry;
import com.fiskmods.heroes.common.item.SuperheroArmorItem;
import com.fiskmods.heroes.common.network.ModNetwork;
import com.fiskmods.heroes.common.recipe.FabricatorNodeInfo;
import com.fiskmods.heroes.common.recipe.FabricatorRecipeRegistry;
import com.fiskmods.heroes.common.recipe.FabricatorUnlockManager;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The tree of suits and upgrades at the suit database (original {@code GuiHeroTree}): each node stands to the right of
 * what it needs. Drag to look around, click a node to unlock it.
 */
public class SuitTreeScreen extends Screen {
    private static final int SIZE = 24, STEP_X = 46, STEP_Y = 30;

    private final BlockPos pos;
    private final Map<FabricatorNodeInfo, int[]> places = new LinkedHashMap<>();
    private double panX = 30, panY = 40;
    private double dragged;

    private SuitTreeScreen(BlockPos pos) {
        super(Component.translatable("block.fiskheroes.suit_database"));
        this.pos = pos;
    }

    public static void open(BlockPos pos) {
        Minecraft.getInstance().setScreen(new SuitTreeScreen(pos));
    }

    @Override
    protected void init() {
        FabricatorRecipeRegistry.ensureLoaded();
        places.clear();
        Map<net.minecraft.resources.ResourceLocation, FabricatorNodeInfo> byId = new HashMap<>();
        FabricatorRecipeRegistry.getAllNodes().forEach(node -> byId.put(node.getId(), node));
        Map<FabricatorNodeInfo, Integer> depths = new HashMap<>();
        List<FabricatorNodeInfo> ordered = new ArrayList<>(byId.values());
        ordered.forEach(node -> depth(node, byId, depths, 0));
        ordered.sort(Comparator.<FabricatorNodeInfo>comparingInt(depths::get)
                .thenComparing(node -> node.getId().getPath()));
        // Column by column, each node as near the height of what it needs as there is room
        Map<Integer, java.util.BitSet> taken = new HashMap<>();
        for (FabricatorNodeInfo node : ordered) {
            int column = depths.get(node);
            double wanted = node.getRequirements().stream().map(byId::get).filter(places::containsKey)
                    .mapToInt(parent -> places.get(parent)[1]).average().orElse(0);
            java.util.BitSet rows = taken.computeIfAbsent(column, k -> new java.util.BitSet());
            int row = (int) Math.round(wanted);
            for (int off = 0; ; off++) {
                if (!rows.get(row + off)) {
                    row += off;
                    break;
                }
                if (row - off >= 0 && !rows.get(row - off)) {
                    row -= off;
                    break;
                }
            }
            rows.set(row);
            places.put(node, new int[]{column, row});
        }
    }

    private static int depth(FabricatorNodeInfo node, Map<net.minecraft.resources.ResourceLocation, FabricatorNodeInfo> byId,
                             Map<FabricatorNodeInfo, Integer> depths, int guard) {
        Integer known = depths.get(node);
        if (known != null) {
            return known;
        }
        int depth = 0;
        for (var requirement : node.getRequirements()) {
            FabricatorNodeInfo parent = byId.get(requirement);
            if (parent != null && guard < 64) {
                depth = Math.max(depth, 1 + depth(parent, byId, depths, guard + 1));
            }
        }
        depths.put(node, depth);
        return depth;
    }

    private Set<net.minecraft.resources.ResourceLocation> unlocked() {
        return FabricatorUnlockManager.getUnlockedNodes(minecraft.player);
    }

    private boolean shown(FabricatorNodeInfo node, Set<net.minecraft.resources.ResourceLocation> unlocked) {
        return !node.isHideUntilAvailable() || unlocked.contains(node.getId())
                || FabricatorUnlockManager.arePrerequisitesMet(node, unlocked);
    }

    private int x(int[] place) {
        return (int) panX + place[0] * STEP_X;
    }

    private int y(int[] place) {
        return (int) panY + place[1] * STEP_Y;
    }

    private FabricatorNodeInfo at(double mouseX, double mouseY) {
        var unlocked = unlocked();
        for (var entry : places.entrySet()) {
            int x = x(entry.getValue()), y = y(entry.getValue());
            if (shown(entry.getKey(), unlocked) && mouseX >= x && mouseX < x + SIZE && mouseY >= y && mouseY < y + SIZE) {
                return entry.getKey();
            }
        }
        return null;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        var unlocked = unlocked();
        Map<net.minecraft.resources.ResourceLocation, int[]> byId = new HashMap<>();
        places.forEach((node, place) -> {
            if (shown(node, unlocked)) {
                byId.put(node.getId(), place);
            }
        });
        places.forEach((node, place) -> {
            if (!byId.containsKey(node.getId())) {
                return;
            }
            int colour = unlocked.contains(node.getId()) ? 0xFF33CCFF : 0xFF555555;
            for (var requirement : node.getRequirements()) {
                int[] parent = byId.get(requirement);
                if (parent != null) {
                    int from = y(parent) + SIZE / 2, to = y(place) + SIZE / 2;
                    int turn = x(place) - (STEP_X - SIZE) / 2;
                    graphics.hLine(x(parent) + SIZE, turn, from, colour);
                    graphics.vLine(turn, Math.min(from, to), Math.max(from, to), colour);
                    graphics.hLine(turn, x(place), to, colour);
                }
            }
        });
        places.forEach((node, place) -> {
            if (!byId.containsKey(node.getId())) {
                return;
            }
            int x = x(place), y = y(place);
            boolean open = unlocked.contains(node.getId());
            boolean available = FabricatorUnlockManager.arePrerequisitesMet(node, unlocked);
            graphics.fill(x, y, x + SIZE, y + SIZE, open ? 0xFF33CCFF : available ? 0xFFFFD700 : 0xFF555555);
            graphics.fill(x + 1, y + 1, x + SIZE - 1, y + SIZE - 1, open ? 0xFF1E3A55 : 0xFF202028);
            icon(graphics, node, x + 4, y + 4);
        });
        graphics.drawCenteredString(font, title, width / 2, 10, 0xFFFFFF);
        FabricatorNodeInfo hovered = at(mouseX, mouseY);
        if (hovered != null) {
            graphics.renderComponentTooltip(font, describe(hovered, unlocked), mouseX, mouseY);
        }
    }

    private void icon(GuiGraphics graphics, FabricatorNodeInfo node, int x, int y) {
        if (node.getIconTexture() != null) {
            var texture = net.minecraft.resources.ResourceLocation.tryParse(node.getIconTexture());
            if (texture != null) {
                String path = texture.getPath();
                path = path.startsWith("textures/") ? path : "textures/gui/nodes/" + path;
                path = path.endsWith(".png") ? path : path + ".png";
                graphics.blit(new net.minecraft.resources.ResourceLocation(texture.getNamespace(), path), x, y, 0, 0,
                        16, 16, 16, 16);
                return;
            }
        }
        graphics.renderFakeItem(stack(node), x, y);
    }

    private static ItemStack stack(FabricatorNodeInfo node) {
        if (node.getSuitId() != null) {
            Hero hero = HeroRegistry.get(node.getSuitId());
            if (hero != null && !hero.getRequiredSlots().isEmpty()) {
                EquipmentSlot slot = hero.getRequiredSlots().contains(EquipmentSlot.HEAD) ? EquipmentSlot.HEAD
                        : hero.getRequiredSlots().get(0);
                return SuperheroArmorItem.createSuitPiece(hero, slot);
            }
        }
        return new ItemStack(node.getIconItem() != null ? BuiltInRegistries.ITEM.get(node.getIconItem()) : Items.PAPER);
    }

    private static List<Component> describe(FabricatorNodeInfo node,
                                            Set<net.minecraft.resources.ResourceLocation> unlocked) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(node.getDisplayNameKey()));
        if (node.getDescriptionKey() != null) {
            lines.add(Component.translatable(node.getDescriptionKey()).withStyle(ChatFormatting.GRAY));
        }
        if (unlocked.contains(node.getId())) {
            lines.add(Component.translatable("gui.suit_database.unlocked").withStyle(ChatFormatting.AQUA));
            return lines;
        }
        if (node.getTutridiumCost() > 0) {
            lines.add(Component.literal(node.getTutridiumCost() + "x ")
                    .append(Component.translatable("item.fiskheroes.tutridium_gem")).withStyle(ChatFormatting.YELLOW));
        }
        if (node.getIridGoldCost() > 0) {
            lines.add(Component.literal(node.getIridGoldCost() + "x ")
                    .append(Component.translatable("item.fiskheroes.iridescent_gold")).withStyle(ChatFormatting.YELLOW));
        }
        if (node.getXpLevelsCost() > 0) {
            lines.add(Component.translatable("container.enchant.level.requirement", node.getXpLevelsCost())
                    .withStyle(ChatFormatting.GREEN));
        }
        return lines;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        panX += dx;
        panY += dy;
        dragged += Math.abs(dx) + Math.abs(dy);
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        dragged = 0;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        panY += delta * STEP_Y;
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        FabricatorNodeInfo node = at(mouseX, mouseY);
        if (button == 0 && dragged < 4 && node != null && !unlocked().contains(node.getId())) {
            ModNetwork.sendToServer(new FabricatorActionPacket(FabricatorActionPacket.Action.UNLOCK_NODE, pos,
                    node.getId()));
        }
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
