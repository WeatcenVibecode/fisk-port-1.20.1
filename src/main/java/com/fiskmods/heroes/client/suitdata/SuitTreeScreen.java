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
import com.fiskmods.heroes.common.recipe.FabricatorCriteria;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Button;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The suit database (original {@code GuiHeroTree}): all suits or all upgrades side by side; picking one shows just what
 * stands under it, what is still missing and what it costs.
 */
public class SuitTreeScreen extends Screen {
    private static final int SIZE = 24, CELL = 28, LEVEL = 40, PANEL = 150, TOP = 34;

    private final BlockPos pos;
    private final Map<ResourceLocation, FabricatorNodeInfo> nodes = new LinkedHashMap<>();
    /** Where the nodes on screen are, rebuilt each frame. */
    private final Map<FabricatorNodeInfo, int[]> places = new LinkedHashMap<>();
    private final List<FabricatorNodeInfo> history = new ArrayList<>();
    private FabricatorNodeInfo focused;
    private boolean suits = true;
    private double scroll;
    private EditBox search;
    private Button unlock;
    private Button back;

    private SuitTreeScreen(BlockPos pos) {
        super(Component.translatable("block.fiskheroes.suit_database"));
        this.pos = pos;
    }

    public static void open(BlockPos pos) {
        Minecraft.getInstance().setScreen(new SuitTreeScreen(pos));
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("gui.suit_database.tree." + key, args);
    }

    @Override
    protected void init() {
        FabricatorRecipeRegistry.ensureLoaded();
        nodes.clear();
        FabricatorRecipeRegistry.getAllNodes().stream().sorted(Comparator.comparing(node -> node.getId().getPath()))
                .forEach(node -> nodes.put(node.getId(), node));
        addRenderableWidget(Button.builder(text("suits"), b -> tab(true)).bounds(6, 8, 70, 18).build());
        addRenderableWidget(Button.builder(text("upgrades"), b -> tab(false)).bounds(78, 8, 70, 18).build());
        search = addRenderableWidget(new EditBox(font, 154, 9, 90, 16, text("search")));
        search.setResponder(value -> {
            scroll = 0;
            focused = null;
            history.clear();
        });
        back = addRenderableWidget(Button.builder(text("back"), b -> back()).bounds(6, height - 24, 60, 18).build());
        unlock = addRenderableWidget(Button.builder(text("unlock"), b -> {
            if (focused != null) {
                ModNetwork.sendToServer(new FabricatorActionPacket(FabricatorActionPacket.Action.UNLOCK_NODE, pos,
                        focused.getId()));
            }
        }).bounds(width - PANEL + 6, height - 26, PANEL - 12, 20).build());
    }

    private void tab(boolean showSuits) {
        suits = showSuits;
        focused = null;
        history.clear();
        scroll = 0;
    }

    private void focus(FabricatorNodeInfo node) {
        if (focused != null) {
            history.add(focused);
        }
        focused = node;
        scroll = 0;
    }

    private void back() {
        focused = history.isEmpty() ? null : history.remove(history.size() - 1);
        scroll = 0;
    }

    private Set<ResourceLocation> unlocked() {
        return FabricatorUnlockManager.getUnlockedNodes(minecraft.player);
    }

    private String name(FabricatorNodeInfo node) {
        return Component.translatable(node.getDisplayNameKey()).getString();
    }

    private void layout() {
        places.clear();
        var unlocked = unlocked();
        if (focused == null) {
            String wanted = search.getValue().toLowerCase(java.util.Locale.ROOT);
            int columns = Math.max(1, (width - 12) / CELL);
            int i = 0;
            for (FabricatorNodeInfo node : nodes.values()) {
                if (node.isSuitNode() != suits || node.isHideUntilAvailable() && !unlocked.contains(node.getId())
                        && !FabricatorUnlockManager.arePrerequisitesMet(node, unlocked)
                        || !name(node).toLowerCase(java.util.Locale.ROOT).contains(wanted)) {
                    continue;
                }
                places.put(node, new int[]{8 + i % columns * CELL, TOP + i / columns * CELL - (int) scroll});
                i++;
            }
            return;
        }
        // The picked node on top, what it needs below it, level by level
        Map<FabricatorNodeInfo, Integer> levels = new LinkedHashMap<>();
        ArrayDeque<FabricatorNodeInfo> queue = new ArrayDeque<>();
        levels.put(focused, 0);
        queue.add(focused);
        int guard = 0;
        while (!queue.isEmpty() && guard++ < 2000) {
            FabricatorNodeInfo node = queue.poll();
            for (ResourceLocation id : node.getRequirements()) {
                FabricatorNodeInfo parent = nodes.get(id);
                if (parent != null && levels.getOrDefault(parent, -1) < levels.get(node) + 1) {
                    levels.put(parent, levels.get(node) + 1);
                    queue.add(parent);
                }
            }
        }
        Map<Integer, List<FabricatorNodeInfo>> rows = new HashMap<>();
        levels.forEach((node, level) -> rows.computeIfAbsent(level, l -> new ArrayList<>()).add(node));
        int room = width - PANEL;
        rows.forEach((level, row) -> {
            int step = Math.min(44, (room - 16) / row.size());
            for (int i = 0; i < row.size(); i++) {
                places.put(row.get(i), new int[]{room / 2 - step * row.size() / 2 + i * step + (step - SIZE) / 2,
                        TOP + 8 + level * LEVEL - (int) scroll});
            }
        });
    }

    /** Whether {@code parent} is needed anyway through another requirement, so its line says nothing new. */
    private boolean implied(FabricatorNodeInfo node, ResourceLocation parent) {
        for (ResourceLocation other : node.getRequirements()) {
            if (!other.equals(parent) && nodes.containsKey(other) && below(nodes.get(other)).contains(nodes.get(parent))) {
                return true;
            }
        }
        return false;
    }

    /** Everything {@code node} needs, directly or not, the nearest first. */
    private Set<FabricatorNodeInfo> below(FabricatorNodeInfo node) {
        Set<FabricatorNodeInfo> found = new java.util.LinkedHashSet<>();
        ArrayDeque<FabricatorNodeInfo> queue = new ArrayDeque<>();
        queue.add(node);
        while (!queue.isEmpty()) {
            for (ResourceLocation id : queue.poll().getRequirements()) {
                FabricatorNodeInfo parent = nodes.get(id);
                if (parent != null && found.add(parent)) {
                    queue.add(parent);
                }
            }
        }
        return found;
    }

    private FabricatorNodeInfo at(double mouseX, double mouseY) {
        if (mouseY < TOP - 2 || mouseY >= height - 28 || focused != null && mouseX >= width - PANEL) {
            return null;
        }
        for (var entry : places.entrySet()) {
            int x = entry.getValue()[0], y = entry.getValue()[1];
            if (mouseX >= x && mouseX < x + SIZE && mouseY >= y && mouseY < y + SIZE) {
                return entry.getKey();
            }
        }
        return null;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        layout();
        var unlocked = unlocked();
        back.visible = focused != null;
        unlock.visible = focused != null && !unlocked.contains(focused.getId());
        unlock.active = focused != null && FabricatorUnlockManager.arePrerequisitesMet(focused, unlocked);
        graphics.enableScissor(0, TOP - 2, width, height - 28);
        if (focused != null) {
            places.forEach((node, place) -> {
                for (ResourceLocation id : node.getRequirements()) {
                    int[] parent = places.get(nodes.get(id));
                    if (parent == null || implied(node, id)) {
                        continue;
                    }
                    int colour = unlocked.contains(id) ? 0xFF33CCFF : 0xFFFF6655;
                    int x1 = place[0] + SIZE / 2, x2 = parent[0] + SIZE / 2;
                    int mid = parent[1] - (LEVEL - SIZE) / 2;
                    graphics.vLine(x1, place[1] + SIZE - 1, mid, colour);
                    graphics.hLine(Math.min(x1, x2), Math.max(x1, x2), mid, colour);
                    graphics.vLine(x2, mid, parent[1], colour);
                }
            });
        }
        places.forEach((node, place) -> {
            int x = place[0], y = place[1];
            boolean open = unlocked.contains(node.getId());
            boolean available = FabricatorUnlockManager.arePrerequisitesMet(node, unlocked);
            graphics.fill(x, y, x + SIZE, y + SIZE, open ? 0xFF33CCFF : available ? 0xFFFFD700 : 0xFF555555);
            graphics.fill(x + 1, y + 1, x + SIZE - 1, y + SIZE - 1, open ? 0xFF1E3A55 : 0xFF202028);
            icon(graphics, node, x + 4, y + 4);
        });
        graphics.disableScissor();
        if (focused != null) {
            panel(graphics, unlocked);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
        FabricatorNodeInfo hovered = at(mouseX, mouseY);
        if (hovered != null) {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable(hovered.getDisplayNameKey()));
            if (focused == null) {
                lines.add(text("hint").copy().withStyle(ChatFormatting.GRAY));
            }
            graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
        }
    }

    /** The right side: the chain under the picked node, done or not, and what is left to pay for all of it. */
    private void panel(GuiGraphics graphics, Set<ResourceLocation> unlocked) {
        int left = width - PANEL, y = TOP;
        graphics.fill(left, TOP - 6, width - 2, height - 2, 0xE0101418);
        y = wrapped(graphics, Component.translatable(focused.getDisplayNameKey()).withStyle(ChatFormatting.AQUA), left, y);
        if (unlocked.contains(focused.getId())) {
            y = wrapped(graphics, Component.translatable("gui.suit_database.unlocked").withStyle(ChatFormatting.GREEN),
                    left, y);
        }
        List<FabricatorNodeInfo> chain = new ArrayList<>(below(focused));
        // Deepest first: the order to unlock them in
        java.util.Collections.reverse(chain);
        int tutridium = 0, gold = 0, xp = 0;
        List<Component> deeds = new ArrayList<>();
        List<FabricatorNodeInfo> all = new ArrayList<>(chain);
        all.add(focused);
        for (FabricatorNodeInfo node : all) {
            if (!unlocked.contains(node.getId())) {
                tutridium += node.getTutridiumCost();
                gold += node.getIridGoldCost();
                xp += node.getXpLevelsCost();
                FabricatorCriteria.deeds(node.getId()).forEach(key -> deeds.add(Component.translatable(key)));
            }
        }
        // The price first: it must not be pushed off a small screen by a long list
        if (tutridium + gold + xp > 0) {
            y = wrapped(graphics, text("total"), left, y + 4);
            y = price(graphics, "item.fiskheroes.tutridium_gem", FabricatorUnlockManager.ITEM_TUTRIDIUM_GEM, tutridium,
                    left, y);
            y = price(graphics, "item.fiskheroes.iridescent_gold", FabricatorUnlockManager.ITEM_IRIDESCENT_GOLD, gold,
                    left, y);
            if (xp > 0) {
                y = wrapped(graphics, text("cost_xp", xp).copy().withStyle(
                        minecraft.player.experienceLevel >= xp ? ChatFormatting.GREEN : ChatFormatting.YELLOW), left, y);
            }
        }
        y = wrapped(graphics, text(chain.isEmpty() ? "nothing" : "requires"), left, y + 4);
        for (FabricatorNodeInfo node : chain) {
            boolean open = unlocked.contains(node.getId());
            if (y < height - 40) {
                y = wrapped(graphics, Component.literal(open ? "\u2714 " : "\u2718 ")
                        .append(Component.translatable(node.getDisplayNameKey()))
                        .withStyle(open ? ChatFormatting.GREEN : ChatFormatting.RED), left, y);
            }
        }
        if (!deeds.isEmpty() && y < height - 50) {
            y = wrapped(graphics, text("deed").copy().withStyle(ChatFormatting.GOLD), left, y + 4);
            for (Component deed : deeds) {
                y = wrapped(graphics, deed.copy().withStyle(ChatFormatting.GRAY), left, y);
            }
        }
    }

    private int price(GuiGraphics graphics, String key, ResourceLocation item, int need, int left, int y) {
        if (need <= 0) {
            return y;
        }
        int have = minecraft.player.getInventory().countItem(BuiltInRegistries.ITEM.get(item));
        return wrapped(graphics, Component.translatable(key).append(" ").append(text("have", have, need))
                .withStyle(have >= need ? ChatFormatting.GREEN : ChatFormatting.YELLOW), left, y);
    }

    private int wrapped(GuiGraphics graphics, Component line, int left, int y) {
        for (var part : font.split(line, PANEL - 14)) {
            graphics.drawString(font, part, left + 6, y, 0xFFFFFF);
            y += 10;
        }
        return y;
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

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        scroll = Math.max(0, scroll - delta * CELL);
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        FabricatorNodeInfo node = at(mouseX, mouseY);
        if (button == 0 && node != null) {
            if (node != focused) {
                focus(node);
            }
            return true;
        }
        if (button == 1 && focused != null) {
            back();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
