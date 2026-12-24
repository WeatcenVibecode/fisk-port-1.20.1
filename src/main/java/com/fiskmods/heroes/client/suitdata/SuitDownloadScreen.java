package com.fiskmods.heroes.client.suitdata;

import com.fiskmods.heroes.common.hero.Hero;
import com.fiskmods.heroes.common.hero.HeroRegistry;
import com.fiskmods.heroes.common.item.SuperheroArmorItem;
import com.fiskmods.heroes.common.network.ModNetwork;
import com.fiskmods.heroes.common.recipe.FabricatorNodeInfo;
import com.fiskmods.heroes.common.recipe.FabricatorRecipeRegistry;
import com.fiskmods.heroes.common.recipe.FabricatorUnlockManager;
import com.fiskmods.heroes.common.suitdata.SuitDownloadPacket;
import com.fiskmods.heroes.common.suitdata.SuitDriveItem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The original {@code GuiSuitDownload}: unlocked suits on the left, those on the drive (up to eight) on the right; a
 * click moves one over, closing writes the drive.
 */
public class SuitDownloadScreen extends Screen {
    private static final int W = 180, H = 164, GAP = 6, ROW = 20, LIMIT = 8;

    private final BlockPos pos;
    private final List<ResourceLocation> unlocked = new ArrayList<>();
    private final List<ResourceLocation> stored = new ArrayList<>();
    private final float[] scroll = new float[2];
    private EditBox search;
    private boolean loaded;
    private boolean dirty;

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
        if (!loaded) {
            loaded = true;
            stored.clear();
            stored.addAll(SuitDriveItem.get(minecraft.player.getMainHandItem()));
        }
        String typed = search == null ? "" : search.getValue();
        search = addRenderableWidget(new EditBox(font, width / 2 - W - GAP, (height + H) / 2 + GAP, W,
                font.lineHeight + 6, Component.translatable("gui.suit_database.tree.search")));
        search.setMaxLength(31);
        search.setValue(typed);
        search.setResponder(value -> list());
        list();
    }

    private String name(ResourceLocation id) {
        Hero hero = HeroRegistry.get(id);
        return hero == null ? id.toString() : Component.translatable(hero.getName()).getString();
    }

    private void list() {
        String wanted = search.getValue().toLowerCase(Locale.ROOT);
        Set<ResourceLocation> open = FabricatorUnlockManager.getUnlockedNodes(minecraft.player);
        unlocked.clear();
        FabricatorRecipeRegistry.getAllNodes().stream().filter(FabricatorNodeInfo::isSuitNode)
                .filter(node -> minecraft.player.isCreative() || open.contains(node.getId()))
                .map(FabricatorNodeInfo::getSuitId)
                .filter(id -> !stored.contains(id))
                .filter(id -> id.getPath().contains(wanted) || name(id).toLowerCase(Locale.ROOT).contains(wanted))
                .sorted(Comparator.comparing(this::name))
                .forEach(unlocked::add);
    }

    private int left(int list) {
        return list == 0 ? width / 2 - W - GAP : width / 2 + GAP;
    }

    private int top() {
        return (height - H) / 2;
    }

    private int hovered(int list, double mouseX, double mouseY) {
        if (mouseX < left(list) || mouseX >= left(list) + W || mouseY < top() || mouseY >= top() + H) {
            return -1;
        }
        int index = (int) Math.floor((mouseY - top() - 4 + scroll[list]) / ROW);
        return index >= 0 && index < (list == 0 ? unlocked : stored).size() ? index : -1;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        int y = top() - font.lineHeight - 4;
        graphics.drawCenteredString(font, Component.translatable("gui.suit_download.unlocked"), (width - W - GAP) / 2, y,
                0xFFFFFF);
        graphics.drawCenteredString(font, Component.translatable("gui.suit_download.stored"), (width + W + GAP) / 2, y,
                0xFFFFFF);
        for (int list = 0; list < 2; list++) {
            List<ResourceLocation> entries = list == 0 ? unlocked : stored;
            int x = left(list);
            graphics.fill(x, top(), x + W, top() + H, 0xC0101010);
            graphics.renderOutline(x - 1, top() - 1, W + 2, H + 2, 0xFF808080);
            scroll[list] = Mth.clamp(scroll[list], 0, Math.max(0, entries.size() * ROW + 8 - H));
            int hovered = hovered(list, mouseX, mouseY);
            graphics.enableScissor(x, top(), x + W, top() + H);
            for (int i = 0; i < entries.size(); i++) {
                int rowY = top() + 4 + i * ROW - (int) scroll[list];
                if (i == hovered) {
                    graphics.fill(x + 1, rowY - 2, x + W - 1, rowY + ROW - 3, 0x40FFFFFF);
                }
                Hero hero = HeroRegistry.get(entries.get(i));
                if (hero != null && !hero.getRequiredSlots().isEmpty()) {
                    EquipmentSlot slot = hero.getRequiredSlots().contains(EquipmentSlot.CHEST) ? EquipmentSlot.CHEST
                            : hero.getRequiredSlots().get(0);
                    ItemStack icon = SuperheroArmorItem.createSuitPiece(hero, slot);
                    graphics.renderItem(icon, x + W - 20, rowY);
                }
                String name = name(entries.get(i));
                String cut = font.plainSubstrByWidth(name, W - 26 - font.width("..."));
                graphics.drawString(font, cut.length() < name.length() ? cut + "..." : name, x + 5, rowY + 4, 0xBBBBBB);
            }
            graphics.disableScissor();
            if (hovered >= 0) {
                boolean full = list == 0 && stored.size() >= LIMIT;
                String mark = full ? "X" : list == 0 ? ">" : "<";
                int rowY = top() + 4 + hovered * ROW - (int) scroll[list];
                graphics.drawString(font, Component.literal(mark)
                                .withStyle(full ? ChatFormatting.RED : ChatFormatting.YELLOW, ChatFormatting.BOLD),
                        list == 0 ? x + W + 3 : x - 3 - font.width(mark), rowY + 4, 0xFFFFFF);
            }
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        for (int list = 0; list < 2 && button == 0; list++) {
            int index = hovered(list, mouseX, mouseY);
            if (index >= 0 && (list == 1 || stored.size() < LIMIT)) {
                if (list == 0) {
                    stored.add(unlocked.get(index));
                } else {
                    stored.remove(index);
                }
                dirty = true;
                list();
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        scroll[mouseX < width / 2.0 ? 0 : 1] -= (float) delta * ROW;
        return true;
    }

    @Override
    public void removed() {
        if (dirty) {
            dirty = false;
            ModNetwork.sendToServer(new SuitDownloadPacket(pos, new ArrayList<>(stored)));
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
